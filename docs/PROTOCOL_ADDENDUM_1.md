# Protocol Addendum 1 (docs/PROTOCOL_ADDENDUM_1.md)

Status: human sign-off required. Commit and tag `protocol-v1.1` **before running any experiment below**. It extends `docs/EVALUATION_PROTOCOL.md` (tag `protocol-v1`); nothing already reported is changed or re-run.

## Why this addendum exists

Review of the E1-E8 results found four validity gaps. Each addition below closes one, and each is added because a limitation was identified, not because a result was seen first.

| ID | Gap it closes |
|---|---|
| S5B | The original S5 (call it S5A) trains on donor-level labels with a random request location, so it cannot learn the distance effect. A request-conditional learned baseline is needed. |
| CAL | The calibration check (learned-ranker lift over random) was never reported. |
| E5B | E5 varies the attempt budget but does not separate sequential fallback from contacting the same number of donors at once. |
| E11 | The engine's default distance half-point (10 km) equals the simulator's acceptance decay in M1/M2. The advantage under a wrong distance model is untested. |
| E12 (optional) | Zone-level proximity makes same-zone donors tie; ties are broken by donor id, concentrating contacts on a few donors. |
| E3B (optional) | The rarity penalty `1 - f` is nearly an exact-match preference; a rarity gradient has not been tested against alternatives. |

## Definitions

**S5B (request-conditional learned ranker).** Trained per world and response model on a separate simulated outreach log (default 200,000 past events). Each event is (donor, request, outcome) with the request zone, urgency and blood group sampled like the arrival process, and the outcome drawn from the evaluated response model. Features are **observable only**: zone distance, urgency, availability flag, exact-group match, and the donor's history statistics at that time. Model: L2 logistic regression; time-based split (first 80% train, last 20% validation; report validation AUC and log loss). At ranking time donors are ordered by predicted acceptance probability. S5B never reads latent fields or true probabilities. S5A stays in all outputs for continuity.

**CAL.** For each response model, over the evaluation requests: mean true acceptance probability (read through the oracle, for measurement only) of the top-1 donor chosen by S4 and by S5B, divided by the mean over the eligible pool. Report with 95% intervals. Compare with the 1.25x-2x relative hit-rate range reported by Wu et al. 2022 (a related but not identical measure). **No parameter is tuned to reach that range.** If the lifts fall outside it, report that.

**E5B.** Same attempt budget B in {5, 10}. Compare (a) S6 sequential fallback (existing), (b) S6_TOPB_PARALLEL: rank once and notify the top B donors at the same time, no sequential adaptation. Metrics: fulfillment within deadline, contacts per fulfilled request, median time to fulfill.

**E11.** Engine proximity half-distance in {5, 10, 20, 40} km, with the simulator unchanged (true tolerance stays at its configured value). Systems S6 and S7; reuse the E1 baselines (same seeds and worlds). The 10 km run must reproduce the E1 values exactly (regression check).

**E12 (optional, needs approval).** Tie-break option `LEAST_RECENTLY_CONTACTED` then donor id, as a config flag, default `DONOR_ID`. Compare fulfillment, per-donor contact Gini, max contacts per donor, and share of donors ever contacted.

**E3B (optional).** Rarity variants: S6_EXACT_MATCH_ONLY (constant penalty for any non-exact donor), S6 (current `1 - f`), S6_LOG_GRADIENT (penalty proportional to log(1/f), scaled to [0, 1]), and S6_NO_RARITY. Metrics: rare-type waste, rare-request fulfillment, common-request fulfillment.

## Seeds and statistics

Reporting seeds 1-30, all three response models, identical to E1. Paired Wilcoxon signed-rank, Holm correction **within each new family** (S5B comparisons; E5B; E11; E12; E3B), Hodges-Lehmann shift, win counts, 95% bootstrap CIs. Decision rule unchanged: an improvement is claimed only if the adjusted p < 0.05 and the effect is non-negligible.

## Primary comparisons (pre-specified)

1. S6 and S7 vs S5B on fulfillment within deadline and contacts per fulfilled request.
2. E11: S6 and S7 vs S2 and S4 at each half-distance.
3. E5B: sequential fallback vs top-B parallel on fulfillment and time to fulfill.

## Reporting rules

Losses and ties are reported in the main text. Any difference between what is run and this addendum is logged in `docs/DEVIATIONS.md`. New results go in new directories; existing results are not modified.
