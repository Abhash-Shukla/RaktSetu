package lifeline.eval.study.e12;

import lifeline.core.domain.BloodGroup;
import lifeline.core.domain.BloodRequest;
import lifeline.eval.baseline.BaselineMatcherFactory;
import lifeline.eval.metric.EvaluationMetrics;
import lifeline.eval.metric.MetricCalculator;
import lifeline.eval.metric.TidyMetricRow;
import lifeline.eval.runner.ExperimentRunner;
import lifeline.eval.stats.EvaluationDatasetType;
import lifeline.eval.stats.StatisticalAnalyzer;
import lifeline.eval.stats.StatisticalComparison;
import lifeline.eval.study.StudyArtifactWriter;
import lifeline.sim.engine.Matcher;
import lifeline.sim.engine.SimulationEvent;
import lifeline.sim.engine.SimulationEventType;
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
 * Experiment E12 (docs/PROTOCOL_ADDENDUM_1.md):
 * Evaluates tie-breaking strategy DONOR_ID (default) vs LEAST_RECENTLY_CONTACTED (then donor id).
 * Reports fulfillment, per-donor contact Gini, max contacts per donor, and share of donors ever contacted.
 */
public final class E12Study {

    private static final Logger log = LoggerFactory.getLogger(E12Study.class);

    public record Config(
        List<String> systems,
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

    public E12Study(Config config) {
        this.config = Objects.requireNonNull(config, "config cannot be null");
        this.simParams = SimulationParameters.loadDefault();
        this.populationFrequencies = ExperimentRunner.loadPopulationFrequencies();
    }

    public Result run() {
        EvaluationDatasetType datasetType = StatisticalAnalyzer.classifyAndValidateSeeds(new HashSet<>(config.seeds()));
        Instant startTime = Instant.now();
        AtomicInteger worldGenerations = new AtomicInteger(0);

        List<TidyMetricRow> allRows = Collections.synchronizedList(new ArrayList<>());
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

                List<Callable<List<TidyMetricRow>>> tasks = new ArrayList<>();
                for (String system : config.systems()) {
                    for (String modelName : config.responseModels()) {
                        tasks.add(() -> executeRun(system, modelName, seed, world, requests));
                    }
                }
                for (Future<List<TidyMetricRow>> f : executor.invokeAll(tasks)) {
                    allRows.addAll(f.get());
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("E12 study execution failed", e);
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
            Path csvPath = outDir.resolve("e12_results.csv");
            StudyArtifactWriter.writeTidyCsv(sortedRows, csvPath);

            Path statCsvPath = null;
            Path statReportPath = null;
            if (config.seeds().size() >= StatisticalAnalyzer.MIN_PAIRED_SEEDS_FOR_INFERENCE) {
                StatisticalAnalyzer analyzer = StatisticalAnalyzer.forExperiment("E12");
                List<StatisticalComparison> comps = analyzer.analyze(sortedRows);
                if (!comps.isEmpty()) {
                    statCsvPath = outDir.resolve("e12_statistical_summary.csv");
                    StudyArtifactWriter.writeStatsCsv(comps, statCsvPath);
                    statReportPath = outDir.resolve("e12_statistical_report.md");
                    Files.writeString(statReportPath, analyzer.generateMarkdownReport(comps));
                }
            }

            int totalRuns = config.systems().size() * config.responseModels().size() * config.seeds().size();
            Path manifestPath = outDir.resolve("run_manifest.json");
            StudyArtifactWriter.writeManifest(
                manifestPath,
                "E12",
                config.configPath(),
                datasetType,
                config.systems(),
                config.responseModels(),
                config.seeds(),
                startTime,
                endTime,
                durationSeconds,
                totalRuns,
                worldGenerations.get(),
                "e12_results.csv",
                statCsvPath != null ? "e12_statistical_summary.csv" : null,
                null
            );

            log.info("E12 Study complete in {}s ({} rows)", String.format(Locale.ROOT, "%.2f", durationSeconds), sortedRows.size());
            return new Result(csvPath, manifestPath, statCsvPath, statReportPath, sortedRows.size());
        } catch (Exception e) {
            throw new RuntimeException("Failed to write E12 study artifacts", e);
        }
    }

    private List<TidyMetricRow> executeRun(
        String system,
        String modelName,
        long seed,
        World world,
        List<BloodRequest> requests
    ) {
        ResponseModel rm = ExperimentRunner.createResponseModel(modelName, simParams);
        Oracle oracle = new SimulatedOracle(world.latentDonors(), rm);
        Matcher matcher = BaselineMatcherFactory.create(system, world, oracle, rm, new SplittableRandom(seed + 200L), seed);

        SimulationRun simRun = new SimulationRun();
        boolean trackLastContact = system.toUpperCase().contains("LEAST_RECENTLY_CONTACTED");
        SimulationResult simRes = trackLastContact
            ? simRun.runWithDynamicLastContact(world, matcher, rm, requests, seed)
            : simRun.run(world, matcher, rm, requests, seed);

        EvaluationMetrics metrics = MetricCalculator.calculate(simRes, requests, world, oracle);
        List<TidyMetricRow> rows = new ArrayList<>(metrics.toTidyRows("E12", system, modelName, seed));

        // Additional E12 metric: share of donors ever contacted
        Set<String> contactedDonors = new HashSet<>();
        for (SimulationEvent ev : simRes.eventLog()) {
            if (ev.type() == SimulationEventType.DONOR_NOTIFIED && ev.donorId() != null) {
                contactedDonors.add(ev.donorId());
            }
        }
        int totalDonors = world.latentDonors().size();
        double everContactedShare = totalDonors == 0 ? 0.0 : (double) contactedDonors.size() / totalDonors;
        rows.add(new TidyMetricRow("E12", system, modelName, seed, "donors_ever_contacted_share", everContactedShare));
        return rows;
    }
}
