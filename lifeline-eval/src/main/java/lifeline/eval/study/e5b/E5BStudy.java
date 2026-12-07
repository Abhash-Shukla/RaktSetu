package lifeline.eval.study.e5b;

import lifeline.core.domain.BloodGroup;
import lifeline.core.domain.BloodRequest;
import lifeline.eval.baseline.S6LifeLineLockedMatcher;
import lifeline.eval.metric.EvaluationMetrics;
import lifeline.eval.metric.MetricCalculator;
import lifeline.eval.metric.TidyMetricRow;
import lifeline.eval.runner.ExperimentRunner;
import lifeline.eval.stats.EvaluationDatasetType;
import lifeline.eval.stats.StatisticalAnalyzer;
import lifeline.eval.stats.StatisticalComparison;
import lifeline.eval.study.StudyArtifactWriter;
import lifeline.sim.engine.SimulationResult;
import lifeline.sim.engine.SimulationRun;
import lifeline.sim.model.SimulationParameters;
import lifeline.sim.oracle.Oracle;
import lifeline.sim.oracle.SimulatedOracle;
import lifeline.sim.request.RequestGenerator;
import lifeline.sim.response.ResponseModel;
import lifeline.sim.world.World;
import lifeline.sim.world.WorldGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Experiment E5B (docs/PROTOCOL_ADDENDUM_1.md):
 * Compares S6 sequential fallback vs S6_TOPB_PARALLEL (rank once, notify top B at once)
 * under identical attempt budgets B in {5, 10}.
 */
public final class E5BStudy {

    private static final Logger log = LoggerFactory.getLogger(E5BStudy.class);

    public record Config(
        List<Integer> budgets,
        List<String> responseModels,
        List<Long> seeds,
        String outputDir,
        int parallelism,
        Path configPath
    ) {}

    public record Result(
        Path csvPath,
        Path manifestPath,
        Path statCsvPath,
        Path statReportPath,
        int totalRows
    ) {}

    private final Config config;
    private final SimulationParameters simParams;
    private final Map<BloodGroup, Double> populationFrequencies;

    public E5BStudy(Config config) {
        this.config = Objects.requireNonNull(config, "config cannot be null");
        this.simParams = SimulationParameters.loadDefault();
        this.populationFrequencies = ExperimentRunner.loadPopulationFrequencies();
    }

    public Result run() {
        EvaluationDatasetType datasetType = StatisticalAnalyzer.classifyAndValidateSeeds(new HashSet<>(config.seeds()));
        Instant startTime = Instant.now();
        AtomicInteger worldGenerations = new AtomicInteger(0);

        List<TidyMetricRow> allRows = Collections.synchronizedList(new ArrayList<>());
        Map<String, List<TidyMetricRow>> rowsBySlice = new LinkedHashMap<>();

        ExecutorService executor = Executors.newFixedThreadPool(config.parallelism());
        try {
            WorldGenerator worldGen = new WorldGenerator(simParams);
            RequestGenerator reqGen = new RequestGenerator(simParams, populationFrequencies);

            for (long seed : config.seeds()) {
                World world = worldGen.generate(seed);
                worldGenerations.incrementAndGet();

                List<String> zones = new ArrayList<>(world.zoneMap().centroids().keySet());
                List<BloodRequest> requests = reqGen.generateRequests(
                    zones,
                    world.referenceTime(),
                    new SplittableRandom(seed + 100L)
                );

                for (int budget : config.budgets()) {
                    String sliceName = "E5B_B" + budget;
                    World worldWithBudget = new World(
                        world.zoneMap(),
                        world.latentDonors(),
                        world.bankInventories(),
                        world.parameters().withAttemptBudget(budget),
                        world.referenceTime()
                    );

                    List<Callable<List<TidyMetricRow>>> tasks = new ArrayList<>();
                    for (String modelName : config.responseModels()) {
                        // (a) Sequential fallback S6
                        tasks.add(() -> runCondition(sliceName, "S6", modelName, seed, worldWithBudget, requests, false, budget));
                        // (b) Parallel top-B S6_TOPB_PARALLEL
                        tasks.add(() -> runCondition(sliceName, "S6_TOPB_PARALLEL", modelName, seed, worldWithBudget, requests, true, budget));
                    }

                    List<Future<List<TidyMetricRow>>> futures = executor.invokeAll(tasks);
                    List<TidyMetricRow> sliceList = rowsBySlice.computeIfAbsent(sliceName, k -> new ArrayList<>());
                    for (Future<List<TidyMetricRow>> f : futures) {
                        List<TidyMetricRow> rows = f.get();
                        allRows.addAll(rows);
                        sliceList.addAll(rows);
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("E5B study execution failed", e);
        } finally {
            executor.shutdown();
        }

        List<TidyMetricRow> sortedRows = new ArrayList<>(allRows);
        StudyArtifactWriter.sortTidyRows(sortedRows);

        Instant endTime = Instant.now();
        double durationSeconds = java.time.Duration.between(startTime, endTime).toMillis() / 1000.0;

        Path outDir = Path.of(config.outputDir());
        try {
            Files.createDirectories(outDir);
            Path csvPath = outDir.resolve("e5b_results.csv");
            StudyArtifactWriter.writeTidyCsv(sortedRows, csvPath);

            Path statCsvPath = null;
            Path statReportPath = null;
            List<StatisticalComparison> allComparisons = new ArrayList<>();

            if (config.seeds().size() >= StatisticalAnalyzer.MIN_PAIRED_SEEDS_FOR_INFERENCE) {
                StringBuilder md = new StringBuilder("# LifeLine Evaluation :: Experiment E5B (Sequential vs Top-B Parallel)\n\n");
                for (Map.Entry<String, List<TidyMetricRow>> entry : rowsBySlice.entrySet()) {
                    String slice = entry.getKey();
                    StatisticalAnalyzer analyzer = StatisticalAnalyzer.forExperiment(slice);
                    List<StatisticalComparison> comps = analyzer.analyze(entry.getValue());
                    allComparisons.addAll(comps);
                    md.append("## Slice ").append(slice).append("\n\n");
                    md.append(analyzer.generateMarkdownReport(comps)).append("\n\n");
                }
                if (!allComparisons.isEmpty()) {
                    statCsvPath = outDir.resolve("e5b_statistical_summary.csv");
                    StudyArtifactWriter.writeStatsCsv(allComparisons, statCsvPath);
                    statReportPath = outDir.resolve("e5b_statistical_report.md");
                    Files.writeString(statReportPath, md.toString());
                }
            }

            int totalRuns = config.budgets().size() * 2 * config.responseModels().size() * config.seeds().size();
            Path manifestPath = outDir.resolve("run_manifest.json");
            StudyArtifactWriter.writeManifest(
                manifestPath,
                "E5B",
                config.configPath(),
                datasetType,
                List.of("S6", "S6_TOPB_PARALLEL"),
                config.responseModels(),
                config.seeds(),
                startTime,
                endTime,
                durationSeconds,
                totalRuns,
                worldGenerations.get(),
                "e5b_results.csv",
                statCsvPath != null ? "e5b_statistical_summary.csv" : null,
                Map.of("budgets", config.budgets().toString())
            );

            log.info("E5B Study complete in {}s ({} rows)", String.format(Locale.ROOT, "%.2f", durationSeconds), sortedRows.size());
            return new Result(csvPath, manifestPath, statCsvPath, statReportPath, sortedRows.size());
        } catch (Exception e) {
            throw new RuntimeException("Failed to write E5B study artifacts", e);
        }
    }

    private List<TidyMetricRow> runCondition(
        String sliceName,
        String system,
        String modelName,
        long seed,
        World world,
        List<BloodRequest> requests,
        boolean parallelTopB,
        int budget
    ) {
        ResponseModel rm = ExperimentRunner.createResponseModel(modelName, simParams);
        Oracle oracle = new SimulatedOracle(world.latentDonors(), rm);
        S6LifeLineLockedMatcher matcher = new S6LifeLineLockedMatcher(world.zoneMap());
        SimulationRun simRun = new SimulationRun();
        SimulationResult simRes = parallelTopB
            ? simRun.runTopBParallel(world, matcher, rm, requests, seed, budget)
            : simRun.run(world, matcher, rm, requests, seed);
        EvaluationMetrics metrics = MetricCalculator.calculate(simRes, requests, world, oracle);
        return metrics.toTidyRows(sliceName, system, modelName, seed);
    }
}
