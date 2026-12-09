package lifeline.eval.study.e3b;

import lifeline.core.domain.BloodGroup;
import lifeline.core.domain.BloodRequest;
import lifeline.eval.metric.TidyMetricRow;
import lifeline.eval.runner.ExperimentConfig;
import lifeline.eval.runner.ExperimentRunner;
import lifeline.eval.stats.EvaluationDatasetType;
import lifeline.eval.stats.StatisticalAnalyzer;
import lifeline.eval.stats.StatisticalComparison;
import lifeline.eval.study.StudyArtifactWriter;
import lifeline.eval.study.scarcity.ScarcityRequestMixScaler;
import lifeline.sim.model.SimulationParameters;
import lifeline.sim.request.RequestGenerator;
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
 * Experiment E3B (docs/PROTOCOL_ADDENDUM_1.md):
 * Compares rarity variants: S6_EXACT_MATCH_ONLY, S6 (1 - f), S6_LOG_GRADIENT, and S6_NO_RARITY
 * across scarcity multipliers {1.0, 1.5, 2.0, 3.0} and response models M1-M3.
 */
public final class E3BStudy {

    private static final Logger log = LoggerFactory.getLogger(E3BStudy.class);

    public record Config(
        List<Double> scarcityMultipliers,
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
    private final Map<BloodGroup, Double> basePopulationFrequencies;

    public E3BStudy(Config config) {
        this.config = Objects.requireNonNull(config, "config cannot be null");
        this.simParams = SimulationParameters.loadDefault();
        this.basePopulationFrequencies = ExperimentRunner.loadPopulationFrequencies();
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
            ExperimentRunner helperRunner = new ExperimentRunner(new ExperimentConfig(
                "E3B",
                config.systems(),
                config.responseModels(),
                config.seeds(),
                config.outputDir(),
                config.parallelism()
            ));

            for (long seed : config.seeds()) {
                World world = worldGen.generate(seed);
                worldGenerations.incrementAndGet();
                List<String> zones = new ArrayList<>(world.zoneMap().centroids().keySet());

                for (double alpha : config.scarcityMultipliers()) {
                    String sliceName = String.format(Locale.ROOT, "E3B_%.1fX", alpha);
                    Map<BloodGroup, Double> scaledFrequencies = ScarcityRequestMixScaler.scale(basePopulationFrequencies, alpha);
                    RequestGenerator reqGen = new RequestGenerator(simParams, scaledFrequencies);
                    long reqSeed = seed + 100L + (long) (alpha * 1000.0);
                    List<BloodRequest> requests = reqGen.generateRequests(
                        zones,
                        world.referenceTime(),
                        new SplittableRandom(reqSeed)
                    );

                    List<Callable<List<TidyMetricRow>>> tasks = new ArrayList<>();
                    for (String system : config.systems()) {
                        for (String model : config.responseModels()) {
                            tasks.add(() -> helperRunner.executeSingleSimulation(
                                sliceName, system, model, seed, world, requests
                            ));
                        }
                    }

                    List<TidyMetricRow> sliceList = rowsBySlice.computeIfAbsent(sliceName, k -> new ArrayList<>());
                    for (Future<List<TidyMetricRow>> f : executor.invokeAll(tasks)) {
                        List<TidyMetricRow> rows = f.get();
                        allRows.addAll(rows);
                        sliceList.addAll(rows);
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("E3B study execution failed", e);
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
            Path csvPath = outDir.resolve("e3b_results.csv");
            StudyArtifactWriter.writeTidyCsv(sortedRows, csvPath);

            Path statCsvPath = null;
            Path statReportPath = null;
            List<StatisticalComparison> allComparisons = new ArrayList<>();

            if (config.seeds().size() >= StatisticalAnalyzer.MIN_PAIRED_SEEDS_FOR_INFERENCE) {
                StringBuilder md = new StringBuilder("# LifeLine Evaluation :: Experiment E3B (Rarity Variants)\n\n");
                for (Map.Entry<String, List<TidyMetricRow>> entry : rowsBySlice.entrySet()) {
                    String slice = entry.getKey();
                    StatisticalAnalyzer analyzer = StatisticalAnalyzer.forExperiment(slice);
                    List<StatisticalComparison> comps = analyzer.analyze(entry.getValue());
                    allComparisons.addAll(comps);
                    md.append("## Slice ").append(slice).append("\n\n");
                    md.append(analyzer.generateMarkdownReport(comps)).append("\n\n");
                }
                if (!allComparisons.isEmpty()) {
                    statCsvPath = outDir.resolve("e3b_statistical_summary.csv");
                    StudyArtifactWriter.writeStatsCsv(allComparisons, statCsvPath);
                    statReportPath = outDir.resolve("e3b_statistical_report.md");
                    Files.writeString(statReportPath, md.toString());
                }
            }

            int totalRuns = config.scarcityMultipliers().size() * config.systems().size()
                * config.responseModels().size() * config.seeds().size();
            Path manifestPath = outDir.resolve("run_manifest.json");
            StudyArtifactWriter.writeManifest(
                manifestPath,
                "E3B",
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
                "e3b_results.csv",
                statCsvPath != null ? "e3b_statistical_summary.csv" : null,
                Map.of("scarcity_multipliers", config.scarcityMultipliers().toString())
            );

            log.info("E3B Study complete in {}s ({} rows)", String.format(Locale.ROOT, "%.2f", durationSeconds), sortedRows.size());
            return new Result(csvPath, manifestPath, statCsvPath, statReportPath, sortedRows.size());
        } catch (Exception e) {
            throw new RuntimeException("Failed to write E3B study artifacts", e);
        }
    }
}
