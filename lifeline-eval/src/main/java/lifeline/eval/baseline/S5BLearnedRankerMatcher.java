package lifeline.eval.baseline;

import lifeline.core.domain.BloodRequest;
import lifeline.core.domain.DonorSnapshot;
import lifeline.core.domain.Urgency;
import lifeline.core.domain.ZoneMap;
import lifeline.sim.engine.Matcher;
import lifeline.sim.training.TrainingLogEvent;

import java.time.Instant;
import java.util.*;

/**
 * System S5B: Request-conditional learned ranker (docs/PROTOCOL_ADDENDUM_1.md).
 * <p>
 * Trained per world and response model on a separate simulated historical outreach log
 * using L2-regularized logistic regression with a chronological 80/20 train/validation split.
 * <p>
 * Uses exclusively observable features:
 * <ul>
 *   <li>Bias</li>
 *   <li>Zone distance</li>
 *   <li>Request urgency (CRITICAL / URGENT / ROUTINE)</li>
 *   <li>Donor availability flag</li>
 *   <li>Exact blood-group match flag</li>
 *   <li>Donor history statistics at outreach time (smoothed accept rate and log contact count)</li>
 * </ul>
 * Never references {@code LatentDonor} or {@code TrueProbability}.
 */
public final class S5BLearnedRankerMatcher implements Matcher {

    public static final int NUM_FEATURES = 8;
    public static final double DEFAULT_L2_LAMBDA = 1.0e-3;

    private final ZoneMap zoneMap;
    private final double[] weights;
    private final double validationAuc;
    private final double validationLogLoss;
    private final int trainSize;
    private final int validationSize;
    private final Instant trainMaxTime;
    private final Instant validationMinTime;

    public S5BLearnedRankerMatcher(
        ZoneMap zoneMap,
        double[] weights,
        double validationAuc,
        double validationLogLoss,
        int trainSize,
        int validationSize,
        Instant trainMaxTime,
        Instant validationMinTime
    ) {
        this.zoneMap = Objects.requireNonNull(zoneMap, "zoneMap cannot be null");
        this.weights = Objects.requireNonNull(weights, "weights cannot be null").clone();
        if (this.weights.length != NUM_FEATURES) {
            throw new IllegalArgumentException("Expected " + NUM_FEATURES + " weights, got " + this.weights.length);
        }
        this.validationAuc = validationAuc;
        this.validationLogLoss = validationLogLoss;
        this.trainSize = trainSize;
        this.validationSize = validationSize;
        this.trainMaxTime = trainMaxTime;
        this.validationMinTime = validationMinTime;
    }

    @Override
    public String name() {
        return "S5B_LEARNED_RANKER";
    }

    public double[] weights() {
        return weights.clone();
    }

    public double validationAuc() {
        return validationAuc;
    }

    public double validationLogLoss() {
        return validationLogLoss;
    }

    public int trainSize() {
        return trainSize;
    }

    public int validationSize() {
        return validationSize;
    }

    public Instant trainMaxTime() {
        return trainMaxTime;
    }

    public Instant validationMinTime() {
        return validationMinTime;
    }

    @Override
    public Optional<String> selectNextCandidate(
        BloodRequest request,
        List<DonorSnapshot> eligiblePool,
        Set<String> alreadyContacted
    ) {
        return selectNextCandidate(request, eligiblePool, alreadyContacted, request.createdAt());
    }

    @Override
    public Optional<String> selectNextCandidate(
        BloodRequest request,
        List<DonorSnapshot> eligiblePool,
        Set<String> alreadyContacted,
        Instant currentTime
    ) {
        return eligiblePool.stream()
            .filter(d -> !alreadyContacted.contains(d.id()))
            .max(Comparator
                .comparingDouble((DonorSnapshot d) -> predictScore(d, request))
                .thenComparing(DonorSnapshot::id, Comparator.reverseOrder())
            )
            .map(DonorSnapshot::id);
    }

    /**
     * Predicts acceptance probability using trained L2 logistic regression weights.
     */
    public double predictScore(DonorSnapshot donor, BloodRequest request) {
        double[] x = extractFeatures(donor, request, zoneMap);
        return predictFromFeatures(x, weights);
    }

    /**
     * Extracts exclusively observable feature vector:
     * [bias, zoneDistanceKm/20, isCritical, isUrgent, availability, exactGroupMatch, smoothedAcceptRate, logContacts].
     */
    public static double[] extractFeatures(
        DonorSnapshot donor,
        BloodRequest request,
        ZoneMap zoneMap
    ) {
        double x0 = 1.0;
        double distKm = zoneMap.distanceKm(donor.homeZone(), request.zone());
        double x1 = distKm / 20.0;
        double x2 = request.urgency() == Urgency.CRITICAL ? 1.0 : 0.0;
        double x3 = request.urgency() == Urgency.URGENT ? 1.0 : 0.0;
        double x4 = donor.availability() ? 1.0 : 0.0;
        double x5 = donor.bloodGroup() == request.bloodGroup() ? 1.0 : 0.0;
        double x6 = (donor.historyStats().accepts() + 1.0) / (donor.historyStats().contacts() + 3.0);
        double x7 = Math.min(1.0, Math.log1p(donor.historyStats().contacts()) / Math.log(15.0));

        return new double[]{x0, x1, x2, x3, x4, x5, x6, x7};
    }

    /**
     * Trains S5B on a chronological 80/20 split of observable training log events.
     *
     * @param logEvents historical outreach events containing exclusively observable snapshots
     * @param zoneMap   zone distance map
     * @param seed      deterministic training seed (used only if tie-breaking/fallback needed)
     * @return trained S5B ranker with validation AUC and log loss
     */
    public static S5BLearnedRankerMatcher train(
        List<TrainingLogEvent> logEvents,
        ZoneMap zoneMap,
        long seed
    ) {
        Objects.requireNonNull(logEvents, "logEvents cannot be null");
        Objects.requireNonNull(zoneMap, "zoneMap cannot be null");

        if (logEvents.size() < 10) {
            throw new IllegalArgumentException("At least 10 training log events are required for 80/20 split");
        }

        List<TrainingLogEvent> sorted = new ArrayList<>(logEvents);
        sorted.sort(Comparator.comparing(TrainingLogEvent::eventTime));

        int splitIdx = (int) Math.floor(sorted.size() * 0.80);
        if (splitIdx <= 0 || splitIdx >= sorted.size()) {
            splitIdx = Math.max(1, sorted.size() - 1);
        }

        List<TrainingLogEvent> trainEvents = sorted.subList(0, splitIdx);
        List<TrainingLogEvent> valEvents = sorted.subList(splitIdx, sorted.size());

        Instant trainMax = trainEvents.get(trainEvents.size() - 1).eventTime();
        Instant valMin = valEvents.get(0).eventTime();
        if (trainMax.isAfter(valMin)) {
            throw new IllegalStateException("Time split violated: train max time exceeds validation min time");
        }

        int nTrain = trainEvents.size();
        double[][] xTrain = new double[nTrain][];
        double[] yTrain = new double[nTrain];
        for (int i = 0; i < nTrain; i++) {
            TrainingLogEvent ev = trainEvents.get(i);
            xTrain[i] = extractFeatures(ev.donorSnapshot(), ev.request(), zoneMap);
            yTrain[i] = ev.accepted() ? 1.0 : 0.0;
        }

        double[] w = fitL2LogisticRegressionIrls(xTrain, yTrain, DEFAULT_L2_LAMBDA);

        // Evaluate on held-out last 20% validation set
        int nVal = valEvents.size();
        double[] valPreds = new double[nVal];
        double[] valLabels = new double[nVal];
        double logLossSum = 0.0;

        for (int i = 0; i < nVal; i++) {
            TrainingLogEvent ev = valEvents.get(i);
            double[] xv = extractFeatures(ev.donorSnapshot(), ev.request(), zoneMap);
            double p = predictFromFeatures(xv, w);
            double y = ev.accepted() ? 1.0 : 0.0;
            valPreds[i] = p;
            valLabels[i] = y;

            double pc = Math.max(1e-12, Math.min(1.0 - 1e-12, p));
            logLossSum += -(y * Math.log(pc) + (1.0 - y) * Math.log(1.0 - pc));
        }

        double valLogLoss = logLossSum / nVal;
        double valAuc = computeRocAuc(valLabels, valPreds);

        return new S5BLearnedRankerMatcher(
            zoneMap,
            w,
            valAuc,
            valLogLoss,
            nTrain,
            nVal,
            trainMax,
            valMin
        );
    }

    private static double predictFromFeatures(double[] x, double[] w) {
        double logit = 0.0;
        for (int j = 0; j < w.length; j++) {
            logit += w[j] * x[j];
        }
        return 1.0 / (1.0 + Math.exp(-Math.max(-20.0, Math.min(20.0, logit))));
    }

    /**
     * Fits L2-regularized logistic regression via damped Newton-IRLS.
     * Bias term (index 0) is not regularized.
     */
    private static double[] fitL2LogisticRegressionIrls(double[][] x, double[] y, double lambda) {
        int n = x.length;
        int d = NUM_FEATURES;
        double[] w = new double[d];

        for (int iter = 0; iter < 25; iter++) {
            double[] grad = new double[d];
            double[][] hess = new double[d][d];

            for (int i = 0; i < n; i++) {
                double[] xi = x[i];
                double pi = predictFromFeatures(xi, w);
                double err = pi - y[i];
                double wt = Math.max(1e-6, pi * (1.0 - pi));

                for (int j = 0; j < d; j++) {
                    grad[j] += err * xi[j];
                    double wxi = wt * xi[j];
                    for (int k = j; k < d; k++) {
                        hess[j][k] += wxi * xi[k];
                    }
                }
            }

            for (int j = 0; j < d; j++) {
                grad[j] /= n;
                if (j > 0) {
                    grad[j] += lambda * w[j];
                }
                for (int k = j; k < d; k++) {
                    hess[j][k] /= n;
                    if (j == k) {
                        hess[j][k] += (j > 0 ? lambda : 1e-8);
                    } else {
                        hess[k][j] = hess[j][k];
                    }
                }
            }

            double[] step = solveLinearSystem(hess, grad);
            if (step == null) {
                break;
            }

            // Cap maximum step magnitude for numerical stability
            double maxStep = 0.0;
            for (double s : step) {
                maxStep = Math.max(maxStep, Math.abs(s));
            }
            double scale = maxStep > 2.0 ? 2.0 / maxStep : 1.0;

            for (int j = 0; j < d; j++) {
                w[j] -= scale * step[j];
            }

            if (maxStep * scale < 1e-7) {
                break;
            }
        }

        return w;
    }

    private static double[] solveLinearSystem(double[][] aIn, double[] bIn) {
        int n = bIn.length;
        double[][] a = new double[n][n];
        double[] b = new double[n];
        for (int i = 0; i < n; i++) {
            System.arraycopy(aIn[i], 0, a[i], 0, n);
            b[i] = bIn[i];
        }

        for (int p = 0; p < n; p++) {
            int maxRow = p;
            for (int i = p + 1; i < n; i++) {
                if (Math.abs(a[i][p]) > Math.abs(a[maxRow][p])) {
                    maxRow = i;
                }
            }
            double[] tmpRow = a[p];
            a[p] = a[maxRow];
            a[maxRow] = tmpRow;
            double tmpB = b[p];
            b[p] = b[maxRow];
            b[maxRow] = tmpB;

            if (Math.abs(a[p][p]) < 1e-12) {
                return null;
            }

            for (int i = p + 1; i < n; i++) {
                double factor = a[i][p] / a[p][p];
                b[i] -= factor * b[p];
                for (int j = p; j < n; j++) {
                    a[i][j] -= factor * a[p][j];
                }
            }
        }

        double[] x = new double[n];
        for (int i = n - 1; i >= 0; i--) {
            double sum = b[i];
            for (int j = i + 1; j < n; j++) {
                sum -= a[i][j] * x[j];
            }
            x[i] = sum / a[i][i];
        }
        return x;
    }

    /**
     * Exact ROC AUC via Mann-Whitney rank-sum with average rank handling for ties.
     */
    public static double computeRocAuc(double[] labels, double[] scores) {
        int n = labels.length;
        Integer[] idx = new Integer[n];
        long nPos = 0;
        long nNeg = 0;
        for (int i = 0; i < n; i++) {
            idx[i] = i;
            if (labels[i] >= 0.5) {
                nPos++;
            } else {
                nNeg++;
            }
        }
        if (nPos == 0 || nNeg == 0) {
            return 0.5;
        }

        Arrays.sort(idx, Comparator.comparingDouble(i -> scores[i]));

        double rankSumPos = 0.0;
        int i = 0;
        while (i < n) {
            int j = i + 1;
            while (j < n && Double.compare(scores[idx[j]], scores[idx[i]]) == 0) {
                j++;
            }
            // Ranks are 1-based: (i+1) .. j; average rank = (i + 1 + j) / 2.0
            double avgRank = (i + 1 + j) / 2.0;
            for (int k = i; k < j; k++) {
                if (labels[idx[k]] >= 0.5) {
                    rankSumPos += avgRank;
                }
            }
            i = j;
        }

        return (rankSumPos - (nPos * (nPos + 1) / 2.0)) / ((double) nPos * nNeg);
    }
}
