package lifeline.eval.study.cal;

import lifeline.core.compatibility.CompatibilityTable;
import lifeline.core.domain.BloodGroup;
import lifeline.core.domain.BloodRequest;
import lifeline.core.domain.DonorSnapshot;
import lifeline.core.domain.Sex;
import lifeline.core.domain.ZoneMap;
import lifeline.eval.baseline.S4ResponseHistoryMatcher;
import lifeline.eval.baseline.S5BLearnedRankerMatcher;
import lifeline.eval.metric.TidyMetricRow;
import lifeline.eval.runner.ExperimentConfig;
import lifeline.eval.runner.ExperimentRunner;
import lifeline.eval.stats.BootstrapConfidenceInterval;
import lifeline.eval.stats.ConfidenceInterval;
import lifeline.eval.stats.EvaluationDatasetType;
import lifeline.eval.stats.StatisticalAnalyzer;
import lifeline.eval.study.StudyArtifactWriter;
import lifeline.eval.study.s5b.S5BStudy;
import lifeline.sim.model.LatentDonor;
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
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Calibration lift study (CAL in docs/PROTOCOL_ADDENDUM_1.md).
 * <p>
 * For each response model (M1, M2, M3) and seed over the evaluation requests:
 * computes the mean true acceptance probability (via Oracle, for measurement only)
 * of the top-1 donor chosen by S4 and by S5B, divided by the mean over the eligible pool.
 * Reports means and 95% bootstrap confidence intervals across seeds without tuning any parameter.
 */
public final class CalReportStudy {

    private static final Logger log = LoggerFactory.getLogger(CalReportStudy.class);

    public record SummaryRow(
        String responseModel,
        String system,
        int seedsCount,
        double top1MeanProb,
        double top1ProbCiLower,
        double top1ProbCiUpper,
        double poolMeanProb,
        double poolProbCiLower,
        double poolProbCiUpper,
        double liftOverPool,
        double liftCiLower,
        double liftCiUpper
    ) {}

    public record Result(
        Path resultsCsvPath,
        Path summaryCsvPath,
        Path manifestPath,
        List<SummaryRow> summaryRows
    ) {}

    private final ExperimentConfig config;
    private final Path configPath;
    private final int trainingEventCount;
    private final SimulationParameters simParams;
    private final Map<BloodGroup, Double> populationFrequencies;

    public CalReportStudy(ExperimentConfig config, Path configPath, int trainingEventCount) {
        this.config = Objects.requireNonNull(config, "config cannot be null");
        this.configPath = configPath;
        this.trainingEventCount = trainingEventCount > 0 ? trainingEventCount : TrainingLogGenerator.DEFAULT_EVENT_COUNT;
        this.simParams = SimulationParameters.loadDefault();
        this.populationFrequencies = ExperimentRunner.loadPopulationFrequencies();
    }

    public CalReportStudy(ExperimentConfig config, Path configPath) {
        this(config, configPath, TrainingLogGenerator.DEFAULT_EVENT_COUNT);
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

                List<Callable<List<TidyMetricRow>>> tasks = new ArrayList<>();
                for (String modelName : config.responseModels()) {
                    tasks.add(() -> evaluateSeedModel(seed, modelName, world, requests, logGen));
                }
                for (Future<List<TidyMetricRow>> f : executor.invokeAll(tasks)) {
                    allRows.addAll(f.get());
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("CAL calibration lift study failed", e);
        } finally {
            executor.shutdown();
        }

        List<TidyMetricRow> sortedRows = new ArrayList<>(allRows);
        StudyArtifactWriter.sortTidyRows(sortedRows);

        List<SummaryRow> summaries = buildSummaries(sortedRows, config.responseModels());

        Instant endTime = Instant.now();
        double durationSeconds = java.time.Duration.between(startTime, endTime).toMillis() / 1000.0;

        Path outDir = Path.of(config.outputDir());
        try {
            Files.createDirectories(outDir);
            Path csvPath = outDir.resolve("cal_results.csv");
            StudyArtifactWriter.writeTidyCsv(sortedRows, csvPath);

            Path summaryCsvPath = outDir.resolve("cal_summary.csv");
            try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(summaryCsvPath, StandardCharsets.UTF_8))) {
                w.println("response_model,system,seeds,top1_mean_prob,top1_ci_lower,top1_ci_upper,pool_mean_prob,pool_ci_lower,pool_ci_upper,lift,lift_ci_lower,lift_ci_upper");
                for (SummaryRow sr : summaries) {
                    w.printf(Locale.ROOT,
                        "%s,%s,%d,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f%n",
                        sr.responseModel(), sr.system(), sr.seedsCount(),
                        sr.top1MeanProb(), sr.top1ProbCiLower(), sr.top1ProbCiUpper(),
                        sr.poolMeanProb(), sr.poolProbCiLower(), sr.poolProbCiUpper(),
                        sr.liftOverPool(), sr.liftCiLower(), sr.liftCiUpper()
                    );
                }
            }

            int totalRuns = config.seeds().size() * config.responseModels().size();
            Path manifestPath = outDir.resolve("run_manifest.json");
            StudyArtifactWriter.writeManifest(
                manifestPath,
                "CAL",
                configPath,
                datasetType,
                List.of("S4", "S5B"),
                config.responseModels(),
                config.seeds(),
                startTime,
                endTime,
                durationSeconds,
                totalRuns,
                worldGenerations.get(),
                "cal_results.csv",
                "cal_summary.csv",
                Map.of("training_log_events_per_world", String.valueOf(trainingEventCount))
            );

            log.info("CAL study complete in {}s", String.format(Locale.ROOT, "%.2f", durationSeconds));
            return new Result(csvPath, summaryCsvPath, manifestPath, summaries);
        } catch (Exception e) {
            throw new RuntimeException("Failed to write CAL study artifacts", e);
        }
    }

    private List<TidyMetricRow> evaluateSeedModel(
        long seed,
        String modelName,
        World world,
        List<BloodRequest> requests,
        TrainingLogGenerator logGen
    ) {
        ResponseModel rm = ExperimentRunner.createResponseModel(modelName, simParams);
        Oracle oracle = new SimulatedOracle(world.latentDonors(), rm);

        long logSeed = seed + 5000L + S5BStudy.modelOffset(modelName);
        List<TrainingLogEvent> logEvents = logGen.generate(world, rm, trainingEventCount, logSeed);
        S5BLearnedRankerMatcher s5b = S5BLearnedRankerMatcher.train(logEvents, world.zoneMap(), seed);
        S4ResponseHistoryMatcher s4 = new S4ResponseHistoryMatcher();

        ZoneMap zoneMap = world.zoneMap();
        Collection<LatentDonor> allDonors = world.latentDonors().values();

        double sumPoolMean = 0.0;
        double sumS4Top1 = 0.0;
        double sumS5BTop1 = 0.0;
        int evaluated = 0;

        for (BloodRequest req : requests) {
            LocalDate currentDate = req.createdAt().atZone(ZoneOffset.UTC).toLocalDate();
            double timeOfDayHour = req.createdAt().atZone(ZoneOffset.UTC).getHour()
                + req.createdAt().atZone(ZoneOffset.UTC).getMinute() / 60.0;

            List<DonorSnapshot> eligiblePool = new ArrayList<>();
            Map<String, Double> trueProbByDonor = new HashMap<>();
            double poolProbSum = 0.0;

            for (LatentDonor ld : allDonors) {
                DonorSnapshot snap = ld.snapshot();
                if (!CompatibilityTable.isCompatible(snap.bloodGroup(), req.bloodGroup())) {
                    continue;
                }
                if (!snap.availability() || snap.paused()) {
                    continue;
                }
                long daysSince = ChronoUnit.DAYS.between(snap.lastDonationDate(), currentDate);
                int cooldown = snap.sex() == Sex.MALE ? simParams.cooldownDaysMale() : simParams.cooldownDaysFemale();
                if (daysSince < cooldown) {
                    continue;
                }

                double distKm = zoneMap.distanceKm(snap.homeZone(), req.zone());
                double p = oracle.trueAcceptanceProbability(ld.id(), req, distKm, 0, timeOfDayHour);
                eligiblePool.add(snap);
                trueProbByDonor.put(ld.id(), p);
                poolProbSum += p;
            }

            if (eligiblePool.isEmpty()) {
                continue;
            }

            String s4TopId = s4.selectNextCandidate(req, eligiblePool, Set.of(), req.createdAt()).orElse(null);
            String s5bTopId = s5b.selectNextCandidate(req, eligiblePool, Set.of(), req.createdAt()).orElse(null);
            if (s4TopId == null || s5bTopId == null) {
                continue;
            }

            sumPoolMean += poolProbSum / eligiblePool.size();
            sumS4Top1 += trueProbByDonor.getOrDefault(s4TopId, 0.0);
            sumS5BTop1 += trueProbByDonor.getOrDefault(s5bTopId, 0.0);
            evaluated++;
        }

        if (evaluated == 0) {
            return List.of();
        }

        double poolMean = sumPoolMean / evaluated;
        double s4Mean = sumS4Top1 / evaluated;
        double s5bMean = sumS5BTop1 / evaluated;
        double s4Lift = poolMean > 0.0 ? s4Mean / poolMean : 0.0;
        double s5bLift = poolMean > 0.0 ? s5bMean / poolMean : 0.0;

        List<TidyMetricRow> rows = new ArrayList<>();
        rows.add(new TidyMetricRow("CAL", "S4", modelName, seed, "cal_pool_mean_prob", poolMean));
        rows.add(new TidyMetricRow("CAL", "S4", modelName, seed, "cal_top1_mean_prob", s4Mean));
        rows.add(new TidyMetricRow("CAL", "S4", modelName, seed, "cal_lift_over_pool", s4Lift));

        rows.add(new TidyMetricRow("CAL", "S5B", modelName, seed, "cal_pool_mean_prob", poolMean));
        rows.add(new TidyMetricRow("CAL", "S5B", modelName, seed, "cal_top1_mean_prob", s5bMean));
        rows.add(new TidyMetricRow("CAL", "S5B", modelName, seed, "cal_lift_over_pool", s5bLift));
        return rows;
    }

    private List<SummaryRow> buildSummaries(List<TidyMetricRow> rows, List<String> models) {
        List<SummaryRow> list = new ArrayList<>();
        for (String model : models) {
            for (String sys : List.of("S4", "S5B")) {
                double[] top1Arr = extractSeries(rows, model, sys, "cal_top1_mean_prob");
                double[] poolArr = extractSeries(rows, model, sys, "cal_pool_mean_prob");
                double[] liftArr = extractSeries(rows, model, sys, "cal_lift_over_pool");
                if (liftArr.length == 0) {
                    continue;
                }
                ConfidenceInterval topCi = ciOrMean(top1Arr, 101L);
                ConfidenceInterval poolCi = ciOrMean(poolArr, 102L);
                ConfidenceInterval liftCi = ciOrMean(liftArr, 103L);
                list.add(new SummaryRow(
                    model,
                    sys,
                    liftArr.length,
                    topCi.estimate(), topCi.lower(), topCi.upper(),
                    poolCi.estimate(), poolCi.lower(), poolCi.upper(),
                    liftCi.estimate(), liftCi.lower(), liftCi.upper()
                ));
            }
        }
        return list;
    }

    private static ConfidenceInterval ciOrMean(double[] values, long seed) {
        if (values.length < 2) {
            double m = values.length == 0 ? 0.0 : values[0];
            return new ConfidenceInterval(m, m, m, 0.95);
        }
        return BootstrapConfidenceInterval.bootstrapMean(values, seed);
    }

    private static double[] extractSeries(List<TidyMetricRow> rows, String model, String sys, String metric) {
        return rows.stream()
            .filter(r -> r.responseModel().equals(model) && r.system().equals(sys) && r.metric().equals(metric))
            .sorted(Comparator.comparingLong(TidyMetricRow::seed))
            .mapToDouble(TidyMetricRow::value)
            .toArray();
    }
}
