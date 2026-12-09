package lifeline.eval.study.e11;

import lifeline.core.config.TieBreakStrategy;
import lifeline.core.config.UrgencyProfile;
import lifeline.core.domain.BloodGroup;
import lifeline.core.domain.BloodRequest;
import lifeline.core.domain.PopulationFrequencyTable;
import lifeline.core.factor.RarityMode;
import lifeline.eval.baseline.S2NearestDonorMatcher;
import lifeline.eval.baseline.S4ResponseHistoryMatcher;
import lifeline.eval.baseline.S6LifeLineLockedMatcher;
import lifeline.eval.baseline.S7LifeLineExtensionMatcher;
import lifeline.eval.metric.EvaluationMetrics;
import lifeline.eval.metric.MetricCalculator;
import lifeline.eval.metric.TidyMetricRow;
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
import lifeline.sim.world.World;
import lifeline.sim.world.WorldGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Experiment E11 (docs/PROTOCOL_ADDENDUM_1.md):
 * Evaluates S6 and S7 across engine proximity half-distance values {5, 10, 20, 40} km
 * while keeping the simulator's true travel tolerance unchanged (10 km in M1/M2).
 * Reuses E1 baselines S2 and S4 for the same seeds when available.
 */
public final class E11Study {

    private static final Logger log = LoggerFactory.getLogger(E11Study.class);

    public record Config(
        List<Double> halfDistancesKm,
        List<String> responseModels,
        List<Long> seeds,
        String outputDir,
        int parallelism,
        Path e1ResultsCsvPath,
        Path configPath
    ) {}

    public record Result(
        Path csvPath,
        Path manifestPath,
        Path statCsvPath,
        Path statReportPath,
        int totalRows,
        boolean reproducedE1At10Km
    ) {}

    private final Config config;
    private final SimulationParameters simParams;
    private final Map<BloodGroup, Double> populationFrequencies;

    public E11Study(Config config) {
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

        // Load E1 baseline rows (S2, S4, and reference S6/S7 for 10 km regression verification)
        List<TidyMetricRow> e1Rows = loadExistingE1Rows();
        Set<Long> seedSet = new HashSet<>(config.seeds());
        Set<String> modelSet = new HashSet<>(config.responseModels());

        Map<String, Double> e1RefS6S7 = new HashMap<>();
        List<TidyMetricRow> e1BaselinesS2S4 = new ArrayList<>();
        for (TidyMetricRow r : e1Rows) {
            if (!seedSet.contains(r.seed()) || !modelSet.contains(r.responseModel())) {
                continue;
            }
            if (r.system().equals("S2") || r.system().equals("S4")) {
                e1BaselinesS2S4.add(r);
            } else if (r.system().equals("S6") || r.system().equals("S7")) {
                e1RefS6S7.put(r.system() + "|" + r.responseModel() + "|" + r.seed() + "|" + r.metric(), r.value());
            }
        }

        boolean needLocalBaselines = e1BaselinesS2S4.size() < config.seeds().size() * config.responseModels().size() * 2 * 18;
        Map<String, List<TidyMetricRow>> localBaselinesBySeedModel = new HashMap<>();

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

                if (needLocalBaselines) {
                    for (String modelName : config.responseModels()) {
                        for (String baseSys : List.of("S2", "S4")) {
                            List<TidyMetricRow> baseRows = runSystem(
                                "E11_BASE", baseSys, modelName, seed, world, requests, 10.0
                            );
                            localBaselinesBySeedModel.put(baseSys + "|" + modelName + "|" + seed, baseRows);
                        }
                    }
                }

                for (double halfDist : config.halfDistancesKm()) {
                    String sliceName = sliceName(halfDist);
                    List<Callable<List<TidyMetricRow>>> tasks = new ArrayList<>();
                    for (String modelName : config.responseModels()) {
                        for (String sys : List.of("S6", "S7")) {
                            tasks.add(() -> runSystem(sliceName, sys, modelName, seed, world, requests, halfDist));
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
            throw new RuntimeException("E11 study execution failed", e);
        } finally {
            executor.shutdown();
        }

        // Verify 10 km exact reproduction if E1 reference rows exist
        boolean reproducedE1 = true;
        String tenKmSlice = sliceName(10.0);
        if (!e1RefS6S7.isEmpty() && rowsBySlice.containsKey(tenKmSlice)) {
            for (TidyMetricRow r : rowsBySlice.get(tenKmSlice)) {
                String key = r.system() + "|" + r.responseModel() + "|" + r.seed() + "|" + r.metric();
                Double ref = e1RefS6S7.get(key);
                if (ref != null && Math.abs(ref - r.value()) > 1e-6) {
                    reproducedE1 = false;
                    log.error("E11 10km mismatch for {}: E1={} vs E11={}", key, ref, r.value());
                }
            }
            if (!reproducedE1) {
                throw new IllegalStateException("E11 10 km run failed to reproduce E1 results for S6/S7!");
            }
        }

        // Attach S2 and S4 baseline rows into each slice for paired statistical comparisons (without altering E1 files)
        for (Map.Entry<String, List<TidyMetricRow>> entry : rowsBySlice.entrySet()) {
            String sliceName = entry.getKey();
            List<TidyMetricRow> sliceRows = entry.getValue();
            if (!needLocalBaselines) {
                for (TidyMetricRow base : e1BaselinesS2S4) {
                    TidyMetricRow r = new TidyMetricRow(sliceName, base.system(), base.responseModel(), base.seed(), base.metric(), base.value());
                    sliceRows.add(r);
                    allRows.add(r);
                }
            } else {
                for (List<TidyMetricRow> list : localBaselinesBySeedModel.values()) {
                    for (TidyMetricRow base : list) {
                        TidyMetricRow r = new TidyMetricRow(sliceName, base.system(), base.responseModel(), base.seed(), base.metric(), base.value());
                        sliceRows.add(r);
                        allRows.add(r);
                    }
                }
            }
        }

        List<TidyMetricRow> sortedRows = new ArrayList<>(allRows);
        StudyArtifactWriter.sortTidyRows(sortedRows);

        Instant endTime = Instant.now();
        double durationSeconds = java.time.Duration.between(startTime, endTime).toMillis() / 1000.0;

        Path outDir = Path.of(config.outputDir());
        try {
            Files.createDirectories(outDir);
            Path csvPath = outDir.resolve("e11_results.csv");
            StudyArtifactWriter.writeTidyCsv(sortedRows, csvPath);

            Path statCsvPath = null;
            Path statReportPath = null;
            List<StatisticalComparison> allComparisons = new ArrayList<>();

            if (config.seeds().size() >= StatisticalAnalyzer.MIN_PAIRED_SEEDS_FOR_INFERENCE) {
                StringBuilder md = new StringBuilder("# LifeLine Evaluation :: Experiment E11 (Proximity Half-Distance Sensitivity)\n\n");
                for (Map.Entry<String, List<TidyMetricRow>> entry : rowsBySlice.entrySet()) {
                    String slice = entry.getKey();
                    StatisticalAnalyzer analyzer = StatisticalAnalyzer.forExperiment(slice);
                    List<StatisticalComparison> comps = analyzer.analyze(entry.getValue());
                    allComparisons.addAll(comps);
                    md.append("## Slice ").append(slice).append("\n\n");
                    md.append(analyzer.generateMarkdownReport(comps)).append("\n\n");
                }
                if (!allComparisons.isEmpty()) {
                    statCsvPath = outDir.resolve("e11_statistical_summary.csv");
                    StudyArtifactWriter.writeStatsCsv(allComparisons, statCsvPath);
                    statReportPath = outDir.resolve("e11_statistical_report.md");
                    Files.writeString(statReportPath, md.toString());
                }
            }

            int totalRuns = config.halfDistancesKm().size() * 2 * config.responseModels().size() * config.seeds().size();
            Path manifestPath = outDir.resolve("run_manifest.json");
            StudyArtifactWriter.writeManifest(
                manifestPath,
                "E11",
                config.configPath(),
                datasetType,
                List.of("S6", "S7", "S2", "S4"),
                config.responseModels(),
                config.seeds(),
                startTime,
                endTime,
                durationSeconds,
                totalRuns,
                worldGenerations.get(),
                "e11_results.csv",
                statCsvPath != null ? "e11_statistical_summary.csv" : null,
                Map.of(
                    "half_distances_km", config.halfDistancesKm().toString(),
                    "reproduced_e1_at_10km", String.valueOf(reproducedE1)
                )
            );

            log.info("E11 Study complete in {}s ({} rows, reproducedE1At10Km={})",
                String.format(Locale.ROOT, "%.2f", durationSeconds), sortedRows.size(), reproducedE1);
            return new Result(csvPath, manifestPath, statCsvPath, statReportPath, sortedRows.size(), reproducedE1);
        } catch (Exception e) {
            throw new RuntimeException("Failed to write E11 study artifacts", e);
        }
    }

    private List<TidyMetricRow> runSystem(
        String sliceName,
        String system,
        String modelName,
        long seed,
        World world,
        List<BloodRequest> requests,
        double halfDistanceKm
    ) {
        ResponseModel rm = ExperimentRunner.createResponseModel(modelName, simParams);
        Oracle oracle = new SimulatedOracle(world.latentDonors(), rm);
        Matcher matcher = switch (system) {
            case "S2" -> new S2NearestDonorMatcher(world.zoneMap());
            case "S4" -> new S4ResponseHistoryMatcher();
            case "S6" -> new S6LifeLineLockedMatcher(
                world.zoneMap(),
                UrgencyProfile.lockedSpec(),
                Duration.ofHours(24),
                PopulationFrequencyTable.defaultIndianPopulation(),
                halfDistanceKm,
                TieBreakStrategy.DONOR_ID,
                RarityMode.LINEAR_COMPLEMENT
            );
            case "S7" -> new S7LifeLineExtensionMatcher(
                world.zoneMap(),
                UrgencyProfile.extensionSpec(),
                Duration.ofHours(24),
                PopulationFrequencyTable.defaultIndianPopulation(),
                halfDistanceKm
            );
            default -> throw new IllegalArgumentException("Unsupported E11 system: " + system);
        };

        SimulationRun simRun = new SimulationRun();
        SimulationResult simRes = simRun.run(world, matcher, rm, requests, seed);
        EvaluationMetrics metrics = MetricCalculator.calculate(simRes, requests, world, oracle);
        return metrics.toTidyRows(sliceName, system, modelName, seed);
    }

    private List<TidyMetricRow> loadExistingE1Rows() {
        Path p = config.e1ResultsCsvPath();
        if (p == null || !Files.exists(p)) {
            return List.of();
        }
        try {
            return StatisticalAnalyzer.loadTidyCsv(p);
        } catch (Exception e) {
            log.warn("Failed to load existing E1 results from {}: {}", p, e.getMessage());
            return List.of();
        }
    }

    public static String sliceName(double halfDistKm) {
        if (Math.abs(halfDistKm - Math.rint(halfDistKm)) < 1e-9) {
            return String.format(Locale.ROOT, "E11_%dKM", Math.round(halfDistKm));
        }
        return String.format(Locale.ROOT, "E11_%.1fKM", halfDistKm);
    }
}
