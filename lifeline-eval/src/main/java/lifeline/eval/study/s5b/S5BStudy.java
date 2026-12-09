package lifeline.eval.study.s5b;

import lifeline.core.domain.BloodGroup;
import lifeline.core.domain.BloodRequest;
import lifeline.eval.baseline.BaselineMatcherFactory;
import lifeline.eval.baseline.S5BLearnedRankerMatcher;
import lifeline.eval.metric.EvaluationMetrics;
import lifeline.eval.metric.MetricCalculator;
import lifeline.eval.metric.TidyMetricRow;
import lifeline.eval.runner.ExperimentConfig;
import lifeline.eval.runner.ExperimentRunner;
import lifeline.eval.stats.EvaluationDatasetType;
import lifeline.eval.stats.StatisticalAnalyzer;
import lifeline.eval.stats.StatisticalComparison;
import lifeline.eval.study.StudyArtifactWriter;
import lifeline.sim.engine.Matcher;
import lifeline.sim.engine.SimulationResult;
import lifeline.sim.engine.SimulationRun;
import lifeline.sim.model.SimulationParameters;
import lifeline.sim.oracle.Oracle;
import lifeline.sim.oracle.SimulatedOracle;
import lifeline.sim.request.RequestGenerator;
import lifeline.sim.response.ResponseModel;
import lifeline.sim.training.TrainingLogEvent;
import lifeline.sim.training.TrainingLogGenerator;
import lifeline.sim.world.World;
import lifeline.sim.world.WorldGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Execution harness for Addendum S5B study (docs/PROTOCOL_ADDENDUM_1.md).
 * Evaluates S5A (legacy S5), S5B (request-conditional learned ranker on separate 200k log),
 * S6 (locked spec), and S7 (extension) across reporting seeds 1-30 and models M1-M3.
 */
public final class S5BStudy {

    private static final Logger log = LoggerFactory.getLogger(S5BStudy.class);

    public record ValidationRecord(
        String responseModel,
        long seed,
        int trainSize,
        int validationSize,
        double validationAuc,
        double validationLogLoss
    ) {}

    public record Result(
        Path csvPath,
        Path validationCsvPath,
        Path manifestPath,
        Path statCsvPath,
        Path statReportPath,
        int totalRows,
        List<ValidationRecord> validationRecords
    ) {}

    private final ExperimentConfig config;
    private final Path configPath;
    private final int trainingEventCount;
    private final SimulationParameters simParams;
    private final Map<BloodGroup, Double> populationFrequencies;

    public S5BStudy(ExperimentConfig config, Path configPath, int trainingEventCount) {
        this.config = Objects.requireNonNull(config, "config cannot be null");
        this.configPath = configPath;
        this.trainingEventCount = trainingEventCount > 0 ? trainingEventCount : TrainingLogGenerator.DEFAULT_EVENT_COUNT;
        this.simParams = SimulationParameters.loadDefault();
        this.populationFrequencies = ExperimentRunner.loadPopulationFrequencies();
    }

    public S5BStudy(ExperimentConfig config, Path configPath) {
        this(config, configPath, TrainingLogGenerator.DEFAULT_EVENT_COUNT);
    }

    public Result run() {
        EvaluationDatasetType datasetType = StatisticalAnalyzer.classifyAndValidateSeeds(new HashSet<>(config.seeds()));
        Instant startTime = Instant.now();
        AtomicInteger worldGenerations = new AtomicInteger(0);

        List<TidyMetricRow> allRows = Collections.synchronizedList(new ArrayList<>());
        List<ValidationRecord> validationRecords = Collections.synchronizedList(new ArrayList<>());

        ExecutorService executor = Executors.newFixedThreadPool(config.parallelism());
        try {
            WorldGenerator worldGen = new WorldGenerator(simParams);
            RequestGenerator reqGen = new RequestGenerator(simParams, populationFrequencies);
            TrainingLogGenerator logGen = new TrainingLogGenerator(simParams, populationFrequencies);

            for (long seed : config.seeds()) {
                World world = worldGen.generate(seed);
                worldGenerations.incrementAndGet();

                List<String> zones = new ArrayList<>(world.zoneMap().centroids().keySet());
                List<BloodRequest> requests = reqGen.generateRequests(
                    zones,
                    world.referenceTime(),
                    new SplittableRandom(seed + 100L)
                );

                // Pre-train S5B once per (world, responseModel) in parallel, then run all systems
                Map<String, S5BLearnedRankerMatcher> s5bByModel = new ConcurrentHashMap<>();
                if (config.systems().stream().anyMatch(s -> s.equalsIgnoreCase("S5B"))) {
                    List<Callable<Void>> trainTasks = new ArrayList<>();
                    for (String modelName : config.responseModels()) {
                        trainTasks.add(() -> {
                            ResponseModel rm = ExperimentRunner.createResponseModel(modelName, simParams);
                            long logSeed = seed + 5000L + modelOffset(modelName);
                            List<TrainingLogEvent> logEvents = logGen.generate(world, rm, trainingEventCount, logSeed);
                            S5BLearnedRankerMatcher trained = S5BLearnedRankerMatcher.train(logEvents, world.zoneMap(), seed);
                            s5bByModel.put(modelName, trained);
                            validationRecords.add(new ValidationRecord(
                                modelName,
                                seed,
                                trained.trainSize(),
                                trained.validationSize(),
                                trained.validationAuc(),
                                trained.validationLogLoss()
                            ));
                            allRows.add(new TidyMetricRow("S5B", "S5B", modelName, seed, "s5b_validation_auc", trained.validationAuc()));
                            allRows.add(new TidyMetricRow("S5B", "S5B", modelName, seed, "s5b_validation_log_loss", trained.validationLogLoss()));
                            return null;
                        });
                    }
                    for (Future<Void> f : executor.invokeAll(trainTasks)) {
                        f.get();
                    }
                }

                List<Callable<List<TidyMetricRow>>> tasks = new ArrayList<>();
                for (String system : config.systems()) {
                    for (String modelName : config.responseModels()) {
                        tasks.add(() -> {
                            ResponseModel rm = ExperimentRunner.createResponseModel(modelName, simParams);
                            Oracle oracle = new SimulatedOracle(world.latentDonors(), rm);
                            Matcher matcher = system.equalsIgnoreCase("S5B")
                                ? s5bByModel.get(modelName)
                                : BaselineMatcherFactory.create(system, world, oracle, rm, new SplittableRandom(seed + 200L), seed);

                            SimulationRun simRun = new SimulationRun();
                            SimulationResult simRes = simRun.run(world, matcher, rm, requests, seed);
                            EvaluationMetrics metrics = MetricCalculator.calculate(simRes, requests, world, oracle);
                            return metrics.toTidyRows("S5B", system, modelName, seed);
                        });
                    }
                }
                for (Future<List<TidyMetricRow>> f : executor.invokeAll(tasks)) {
                    allRows.addAll(f.get());
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("S5B study execution failed", e);
        } finally {
            executor.shutdown();
        }

        List<TidyMetricRow> sortedRows = new ArrayList<>(allRows);
        StudyArtifactWriter.sortTidyRows(sortedRows);

        List<ValidationRecord> sortedVals = new ArrayList<>(validationRecords);
        sortedVals.sort(Comparator.comparing(ValidationRecord::responseModel).thenComparingLong(ValidationRecord::seed));

        Instant endTime = Instant.now();
        double durationSeconds = java.time.Duration.between(startTime, endTime).toMillis() / 1000.0;

        Path outDir = Path.of(config.outputDir());
        try {
            Files.createDirectories(outDir);
            Path csvPath = outDir.resolve("s5b_results.csv");
            StudyArtifactWriter.writeTidyCsv(sortedRows, csvPath);

            Path valCsvPath = outDir.resolve("s5b_validation_metrics.csv");
            try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(valCsvPath, StandardCharsets.UTF_8))) {
                w.println("response_model,seed,train_size,validation_size,validation_auc,validation_log_loss");
                for (ValidationRecord vr : sortedVals) {
                    w.printf(Locale.ROOT, "%s,%d,%d,%d,%.6f,%.6f%n",
                        vr.responseModel(), vr.seed(), vr.trainSize(), vr.validationSize(),
                        vr.validationAuc(), vr.validationLogLoss());
                }
            }

            Path statCsvPath = null;
            Path statReportPath = null;
            if (config.seeds().size() >= StatisticalAnalyzer.MIN_PAIRED_SEEDS_FOR_INFERENCE) {
                StatisticalAnalyzer analyzer = StatisticalAnalyzer.forExperiment("S5B");
                List<StatisticalComparison> comparisons = analyzer.analyze(sortedRows);
                if (!comparisons.isEmpty()) {
                    statCsvPath = outDir.resolve("s5b_statistical_summary.csv");
                    StudyArtifactWriter.writeStatsCsv(comparisons, statCsvPath);
                    statReportPath = outDir.resolve("s5b_statistical_report.md");
                    Files.writeString(statReportPath, analyzer.generateMarkdownReport(comparisons), StandardCharsets.UTF_8);
                }
            }

            int totalRuns = config.seeds().size() * config.systems().size() * config.responseModels().size();
            Path manifestPath = outDir.resolve("run_manifest.json");
            StudyArtifactWriter.writeManifest(
                manifestPath,
                "S5B",
                configPath,
                datasetType,
                config.systems(),
                config.responseModels(),
                config.seeds(),
                startTime,
                endTime,
                durationSeconds,
                totalRuns,
                worldGenerations.get(),
                "s5b_results.csv",
                statCsvPath != null ? "s5b_statistical_summary.csv" : null,
                Map.of("training_log_events_per_world", String.valueOf(trainingEventCount))
            );

            log.info("S5B Study complete in {}s ({} rows)", String.format(Locale.ROOT, "%.2f", durationSeconds), sortedRows.size());
            return new Result(csvPath, valCsvPath, manifestPath, statCsvPath, statReportPath, sortedRows.size(), sortedVals);
        } catch (Exception e) {
            throw new RuntimeException("Failed to write S5B study artifacts", e);
        }
    }

    public static long modelOffset(String modelName) {
        return switch (modelName.toUpperCase()) {
            case "M1" -> 1000L;
            case "M2" -> 2000L;
            case "M3" -> 3000L;
            default -> 9000L;
        };
    }
}
