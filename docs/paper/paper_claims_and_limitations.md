# LifeLine (RaktSetu) — Phase 7 Revised Claims and Replaced Limitations

Every number below is computed deterministically from verified outputs in `results/`. Losses and ties are reported candidly alongside improvements under the pre-registered decision rule (Holm-adjusted $p < 0.05$ and non-negligible Cliff's $\delta$).

## 1. Revised Claims Matrix (C1–C7 and E12)

| Claim | Phase 6 Status | Phase 7 Revised Verdict | Quantitative Basis |
|---|---|---|---|
| **C1** (Tier-0 Inventory) | Supported | **Supported** | At 100% inventory capacity (`E4`), Tier 0 resolves 93.8% of requests and avoids 3,987.0 donor contacts under M1 (4,462.1 M2; 3,944.3 M3). |
| **C2** (Weighted Ranking) | Supported (with M3 caveat) | **Qualified (Degrades vs S5B across M1–M3 and vs S4 under M3)** | Locked `S6` beats `S0–S5A` under M1 (0.514 vs 0.479 vs S5) and M2, and beats `S2`/`S4` across `5–40 km` (`E11`). However, `S6` loses to request-conditional `S5B` across M1–M3 (0.514 vs 0.706 M1; 0.358 vs 0.488 M2; 0.528 vs 0.743 M3) and loses to `S4` on M3 across `5–40 km`. Optional `S7` beats `S5B` on M2 (0.534 vs 0.488) while trailing on M1 (0.694 vs 0.706) and M3 (0.707 vs 0.743). |
| **C3** (Rarity Conservation) | Supported | **Supported** | Soft rarity weighting cuts rare-type waste from 48.1% to 0.30% (M1 1.0X) and 18.0% to 0.00% (M1 3.0X). `E3B` confirms `S6` (`1-f`), `S6_EXACT_MATCH_ONLY`, and `S6_LOG_GRADIENT` achieve indistinguishable waste/fulfillment across all 24 `(multiplier, model)` pairs (`NO_MEANINGFUL_DIFFERENCE`), while beating `S6_NO_RARITY` in 24/24 waste and fulfillment tests. |
| **C4** (Fallback Re-ranking) | Supported (budget-coupled) | **Partially Revised (Contact Savings vs Latency & B=10 Fulfillment Trade-off)** | In `E5`, increasing budget `B=1` to `B=10` and `B=20` raises M1 fulfillment (5.5% to 51.4% and 64.6%). At matched budgets (`E5B`), sequential fallback saves contacts (`B=10` M1: 13.9 vs 18.7) and ties `B=5` fulfillment (0.290 vs 0.292 M1), but triples–octuples median time-to-fulfill (157.7 vs 19.0 min M1 `B=10`) and trails parallel top-B fulfillment at `B=10` on M1 (0.514 vs 0.534) and M3 (0.528 vs 0.550). |
| **C5** (Explainability) | Supported | **Supported** | Additivity max error `1.11e-16` across 105,393,280 evaluations; 100.0% counterfactual rank flips; 7/7 reason codes covered. |
| **C6** (NLP Intake) | Excluded (Phase 8) | **Blocked / Deferred (`TODO(human)`)** | Schema, adapter, and evaluation script (`scripts/evaluate_e9.py`) exist, but `data/e9/labeled_messages.json` awaits 200 human-collected messages (`0` recorded). |
| **C7** (Scalability) | Supported | **Supported** | `E8` p95 latency spans 2.47–1137.04 ms up to 50,000 donors at 100 concurrent requests; peak throughput 4,367.0 req/s. |
| **E12** (`MATCH-4` Tie-Break) | Not tested in Phase 6 | **Supported (Configurable Opt-In)** | Enabling `LEAST_RECENTLY_CONTACTED` raises M1–M3 contacted-donor share (0.095→0.183 M1; 0.094→0.195 M2; 0.095→0.183 M3), reduces M1 max donor load (11.1→6.1), and improves deadline fulfillment (M1 0.514→0.551; M2 0.358→0.449). `DONOR_ID` remains the locked config default. |

## 2. Limitations Replaced vs Remaining Open

| Pre-Addendum Limitation | Phase 7 Resolution Status | Evidence / Remaining Constraint |
|---|---|---|
| Original `S5` (`S5A`) lacked request-conditional distance learning | **Replaced with Empirical Comparison (`S5B`)** | `S5B` trained on 200,000 request-conditional events achieves val AUC 0.7992 (M1), 0.7966 (M2), 0.8053 (M3) and outperforms `S6` across M1–M3. |
| Calibration lift vs Wu et al. (2022) unmeasured | **Replaced with Un-Tuned `CAL` Measurements** | Un-tuned lifts are `S4`: 2.341x–2.380x and `S5B`: 2.436x–6.901x across M1–M3 — all exceed Wu et al.'s 1.25x–2.00x range and remain reported without post-hoc parameter tuning. |
| `E5` confounded sequential fallback with budget `B` | **Replaced with Matched-Budget `E5B` Trade-off** | `B in {5, 10}` proves sequential fallback cuts wasted contacts, whereas parallel top-B delivers much faster median fulfillment (19.0 vs 157.7 min M1 `B=10`) and higher fulfillment at `B=10` (M1, M3). |
| `10 km` engine/simulator distance match untested (`E11`) | **Replaced with `(5, 10, 20, 40)` km Sweep** | `reproduced_e1_at_10km = true`. Across 96 primary comparisons: 81 improvements, 2 ties, 13 degradations (concentrated vs `S4` under M3). |
| Donor-ID tie-break concentration (`E12`) | **Replaced with Configurable Flag & `E12` Results** | `SRS.md` MATCH-4 updated; `LEAST_RECENTLY_CONTACTED` improves fairness and fulfillment across all 12 protocol tests. |
| Rarity formula gradient vs exact-match (`E3B`) | **Replaced with 4-Variant Scarcity Sweep** | Across 72 waste & fulfillment tests for `S6`, 24 improvements occur vs `S6_NO_RARITY` while 48 comparisons vs `S6_EXACT_MATCH_ONLY` and `S6_LOG_GRADIENT` yield `NO_MEANINGFUL_DIFFERENCE`. |
| Prior Phase 6 documentation mismatches (E4 Tier-0 summary and E5 parameter citation) | **Closed & Guarded** | Fixed in `scripts/analyze_results.py` (93.8% / 3,987 contacts avoided, `P-14`) and enforced by `scripts/check_alignment.py` on every build. |
| Synthetic-only donor world & ABO/Rh independence | **Retained (Fundamental Scope Bound)** | No real donor or hospital data exists in the platform; real-world prospective clinical trial remains future scope. |
| Free-text NLP extraction accuracy (`E9`) | **Retained (`TODO(human)`)** | `data/e9/labeled_messages.json` still lacks >= 200 human-written informal messages. |
| Live PostgreSQL Testcontainers verification | **Retained (`BLOCKED` without Docker)** | `PostgreSqlTestcontainersIntegrationTest` aborts cleanly as `BLOCKED` when no Docker daemon is active (`//./pipe/dockerDesktopLinuxEngine`). |

