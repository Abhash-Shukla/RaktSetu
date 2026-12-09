package lifeline.core.rank;

import lifeline.core.config.TieBreakStrategy;
import lifeline.core.domain.BloodRequest;
import lifeline.core.domain.DonorSnapshot;
import lifeline.core.explain.Explanation;
import lifeline.core.explain.ExplanationGenerator;
import lifeline.core.factor.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.*;

/**
 * Greedy Top-N donor ranker implementing traceable, explainable multi-factor scoring.
 * <p>
 * Under AGENTS.md Section 1:
 * <ul>
 *   <li>Greedy Top-N selection with deterministic tie-breaking by donor ID.</li>
 *   <li>Score is the exact sum of individual factor contributions.</li>
 *   <li>Every match includes a per-factor breakdown and deterministic explanation.</li>
 * </ul>
 */
public final class Ranker {

    private static final Logger log = LoggerFactory.getLogger(Ranker.class);

    private final List<ScoreFactor> factors;

    /**
     * Constructs a Ranker with custom scoring factors (e.g. for ablation experiments).
     *
     * @param factors list of scoring factors to apply
     */
    public Ranker(List<ScoreFactor> factors) {
        Objects.requireNonNull(factors, "factors cannot be null");
        this.factors = List.copyOf(factors);
    }

    /**
     * Constructs a Ranker with standard default factors (Proximity, Rarity, Responsiveness).
     */
    public Ranker() {
        this(List.of(
            new ProximityFactor(),
            new RarityFactor(),
            new ResponsivenessFactor()
        ));
    }

    /**
     * Ranks eligible candidate donors and returns the top N matches.
     *
     * @param eligibleDonors candidates who have passed the CandidateFilter
     * @param request        active blood requirement
     * @param ctx            scoring context (topology, freshness, weights, active factors)
     * @param topN           maximum number of matches to return (&gt;= 1)
     * @return sorted list of top-N ranked matches
     */
    public List<RankedMatch> rank(
        Collection<DonorSnapshot> eligibleDonors,
        BloodRequest request,
        Context ctx,
        int topN
    ) {
        Objects.requireNonNull(eligibleDonors, "eligibleDonors cannot be null");
        Objects.requireNonNull(request, "request cannot be null");
        Objects.requireNonNull(ctx, "ctx cannot be null");
        if (topN <= 0) {
            throw new IllegalArgumentException("topN must be greater than 0, got " + topN);
        }

        log.debug("[request={}] Scoring {} candidate donors (topN={})", request.id(), eligibleDonors.size(), topN);

        record ScoredDonor(RankedMatch match, Instant lastContactAt) {}
        List<ScoredDonor> scoredMatches = new ArrayList<>();

        for (DonorSnapshot donor : eligibleDonors) {
            List<FactorContribution> contributions = new ArrayList<>();
            double totalScore = 0.0;

            for (ScoreFactor factor : factors) {
                // If factor is disabled in active factors set (ablation), skip its contribution
                if (!ctx.isFactorActive(factor.name())) {
                    continue;
                }

                FactorContribution fc = factor.score(donor, request, ctx);
                contributions.add(fc);
                totalScore += fc.contribution();
            }

            Explanation explanation = ExplanationGenerator.generate(donor, request, contributions);
            RankedMatch rankedMatch = new RankedMatch(donor.id(), totalScore, contributions, explanation);
            scoredMatches.add(new ScoredDonor(rankedMatch, donor.historyStats().lastContactAt()));
        }

        // Sort descending by score, breaking ties deterministically per configured TieBreakStrategy
        TieBreakStrategy tieBreak = ctx.tieBreakStrategy();
        Comparator<ScoredDonor> comparator = (s1, s2) -> {
            int cmp = Double.compare(s2.match().score(), s1.match().score());
            if (cmp != 0) {
                return cmp;
            }
            if (tieBreak == TieBreakStrategy.LEAST_RECENTLY_CONTACTED) {
                Instant t1 = s1.lastContactAt();
                Instant t2 = s2.lastContactAt();
                if (t1 == null && t2 != null) {
                    return -1;
                }
                if (t1 != null && t2 == null) {
                    return 1;
                }
                if (t1 != null) {
                    int timeCmp = t1.compareTo(t2);
                    if (timeCmp != 0) {
                        return timeCmp;
                    }
                }
            }
            return s1.match().donorId().compareTo(s2.match().donorId());
        };

        scoredMatches.sort(comparator);

        List<RankedMatch> topMatches = scoredMatches.stream()
            .limit(topN)
            .map(ScoredDonor::match)
            .toList();

        log.debug("[request={}] Ranking complete: produced {} top matches", request.id(), topMatches.size());

        return topMatches;
    }
}
