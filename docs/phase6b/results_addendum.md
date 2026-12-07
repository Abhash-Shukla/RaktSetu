# LifeLine / RaktSetu — Protocol Addendum 1 Results (Phase 6b)

Pre-registered extensions under `docs/PROTOCOL_ADDENDUM_1.md` (tag `protocol-v1.1`), reporting seeds 1–30 across response models M1–M3.
Decision rule (verbatim): *an improvement is claimed only if Holm-adjusted $p < 0.05$ and the effect is non-negligible; otherwise it is reported as no meaningful difference. Losses and ties appear in the main text.*

## 1. S5B — Request-Conditional Learned Ranker

### Validation Metrics (80/20 Chronological Split on 200,000-Event Outreach Log)

| Response Model | Seeds | Train Events | Val Events | Mean Val AUC | Mean Val Log Loss |
|---|---|---|---|---|---|
| M1 | 30 | 160,000 | 40,000 | 0.7992 | 0.1443 |
| M2 | 30 | 160,000 | 40,000 | 0.7966 | 0.1276 |
| M3 | 30 | 160,000 | 40,000 | 0.8053 | 0.3217 |

### Primary Comparisons: S6 and S7 vs S5B

- **S5B Primary Metrics Decision Counts** (total=12): **2** IMPROVEMENT, **0** NO_MEANINGFUL_DIFFERENCE, **10** DEGRADATION.
- **S5B All Metrics & Baselines Decision Counts** (total=216): **111** IMPROVEMENT, **28** NO_MEANINGFUL_DIFFERENCE, **77** DEGRADATION.

| Model | Candidate | Baseline | Metric | Candidate Mean [95% CI] | Baseline Mean [95% CI] | HL Shift | Holm p | W/L/T | Decision |
|---|---|---|---|---|---|---|---|---|---|
| M1 | S6 | S5B | contacts_per_fulfilled_request | 13.9 [13.6, 14.2] | 8.1 [7.9, 8.2] | +5.8 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| M1 | S7 | S5B | contacts_per_fulfilled_request | 8.2 [8.1, 8.4] | 8.1 [7.9, 8.2] | +0.2 | 0.0012 | 7/23/0 | **DEGRADATION** |
| M1 | S6 | S5B | fulfillment_within_deadline | 0.514 [0.507, 0.521] | 0.706 [0.699, 0.713] | -0.192 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| M1 | S7 | S5B | fulfillment_within_deadline | 0.694 [0.687, 0.699] | 0.706 [0.699, 0.713] | -0.013 | 0.0003 | 5/24/1 | **DEGRADATION** |
| M2 | S6 | S5B | contacts_per_fulfilled_request | 22.2 [21.7, 22.8] | 14.9 [14.5, 15.3] | +7.4 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| M2 | S7 | S5B | contacts_per_fulfilled_request | 13.0 [12.7, 13.3] | 14.9 [14.5, 15.3] | -2.1 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| M2 | S6 | S5B | fulfillment_within_deadline | 0.358 [0.351, 0.365] | 0.488 [0.478, 0.498] | -0.128 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| M2 | S7 | S5B | fulfillment_within_deadline | 0.534 [0.524, 0.543] | 0.488 [0.478, 0.498] | +0.051 | < 0.0001 | 25/4/1 | **IMPROVEMENT** |
| M3 | S6 | S5B | contacts_per_fulfilled_request | 13.4 [13.1, 13.6] | 7.7 [7.6, 7.8] | +5.6 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| M3 | S7 | S5B | contacts_per_fulfilled_request | 8.1 [8.0, 8.2] | 7.7 [7.6, 7.8] | +0.3 | < 0.0001 | 6/24/0 | **DEGRADATION** |
| M3 | S6 | S5B | fulfillment_within_deadline | 0.528 [0.521, 0.536] | 0.743 [0.736, 0.749] | -0.212 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| M3 | S7 | S5B | fulfillment_within_deadline | 0.707 [0.701, 0.712] | 0.743 [0.736, 0.749] | -0.037 | < 0.0001 | 1/29/0 | **DEGRADATION** |

## 2. E5B — Sequential Fallback vs Top-B Parallel Outreach

- **E5B Primary Metrics Decision Counts** (total=18): **6** IMPROVEMENT, **4** NO_MEANINGFUL_DIFFERENCE, **8** DEGRADATION.
- **E5B All Metrics Decision Counts** (total=108): **12** IMPROVEMENT, **62** NO_MEANINGFUL_DIFFERENCE, **34** DEGRADATION.

| Slice | Model | Candidate | Baseline | Metric | Candidate Mean [95% CI] | Baseline Mean [95% CI] | HL Shift | Holm p | W/L/T | Decision |
|---|---|---|---|---|---|---|---|---|---|---|
| E5B_B5 | M1 | S6 | S6_TOPB_PARALLEL | contacts_per_fulfilled_request | 15.4 [14.9, 15.8] | 17.2 [16.8, 17.7] | -1.7 | < 0.0001 | 28/2/0 | **IMPROVEMENT** |
| E5B_B5 | M1 | S6 | S6_TOPB_PARALLEL | fulfillment_within_deadline | 0.290 [0.282, 0.298] | 0.292 [0.285, 0.298] | -0.003 | 0.5372 | 11/19/0 | **NO_MEANINGFUL_DIFFERENCE** |
| E5B_B5 | M1 | S6 | S6_TOPB_PARALLEL | time_to_fulfill_median_minutes | 84.5 [81.9, 87.1] | 20.9 [20.2, 21.6] | +63.3 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E5B_B5 | M2 | S6 | S6_TOPB_PARALLEL | contacts_per_fulfilled_request | 24.9 [24.1, 25.8] | 26.8 [26.0, 27.7] | -1.9 | 0.0003 | 24/6/0 | **IMPROVEMENT** |
| E5B_B5 | M2 | S6 | S6_TOPB_PARALLEL | fulfillment_within_deadline | 0.188 [0.182, 0.194] | 0.188 [0.182, 0.194] | -0.000 | 0.8855 | 15/15/0 | **NO_MEANINGFUL_DIFFERENCE** |
| E5B_B5 | M2 | S6 | S6_TOPB_PARALLEL | time_to_fulfill_median_minutes | 87.5 [85.2, 89.8] | 20.9 [20.1, 21.7] | +66.6 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E5B_B5 | M3 | S6 | S6_TOPB_PARALLEL | contacts_per_fulfilled_request | 14.8 [14.4, 15.2] | 16.9 [16.4, 17.3] | -2.1 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| E5B_B5 | M3 | S6 | S6_TOPB_PARALLEL | fulfillment_within_deadline | 0.300 [0.293, 0.307] | 0.298 [0.290, 0.305] | +0.003 | 0.4492 | 16/13/1 | **NO_MEANINGFUL_DIFFERENCE** |
| E5B_B5 | M3 | S6 | S6_TOPB_PARALLEL | time_to_fulfill_median_minutes | 86.6 [83.8, 89.5] | 20.4 [19.8, 21.0] | +65.9 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E5B_B10 | M1 | S6 | S6_TOPB_PARALLEL | contacts_per_fulfilled_request | 13.9 [13.6, 14.2] | 18.7 [18.5, 18.9] | -4.9 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E5B_B10 | M1 | S6 | S6_TOPB_PARALLEL | fulfillment_within_deadline | 0.514 [0.507, 0.521] | 0.534 [0.529, 0.541] | -0.020 | 0.0002 | 5/25/0 | **DEGRADATION** |
| E5B_B10 | M1 | S6 | S6_TOPB_PARALLEL | time_to_fulfill_median_minutes | 157.7 [154.2, 161.4] | 19.0 [18.6, 19.3] | +138.8 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E5B_B10 | M2 | S6 | S6_TOPB_PARALLEL | contacts_per_fulfilled_request | 22.2 [21.7, 22.8] | 28.8 [28.2, 29.4] | -6.5 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E5B_B10 | M2 | S6 | S6_TOPB_PARALLEL | fulfillment_within_deadline | 0.358 [0.351, 0.365] | 0.349 [0.342, 0.356] | +0.009 | 0.0661 | 19/10/1 | **NO_MEANINGFUL_DIFFERENCE** |
| E5B_B10 | M2 | S6 | S6_TOPB_PARALLEL | time_to_fulfill_median_minutes | 171.2 [165.7, 176.5] | 19.5 [19.1, 19.9] | +151.3 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E5B_B10 | M3 | S6 | S6_TOPB_PARALLEL | contacts_per_fulfilled_request | 13.4 [13.1, 13.6] | 18.2 [18.0, 18.4] | -4.8 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E5B_B10 | M3 | S6 | S6_TOPB_PARALLEL | fulfillment_within_deadline | 0.528 [0.521, 0.536] | 0.550 [0.544, 0.556] | -0.023 | 0.0002 | 7/23/0 | **DEGRADATION** |
| E5B_B10 | M3 | S6 | S6_TOPB_PARALLEL | time_to_fulfill_median_minutes | 157.6 [153.0, 162.2] | 18.5 [18.2, 18.9] | +138.5 | < 0.0001 | 0/30/0 | **DEGRADATION** |

## 3. E11 — Proximity Half-Distance Override Sensitivity

- **E11 Primary Metrics Decision Counts** (total=96): **81** IMPROVEMENT, **2** NO_MEANINGFUL_DIFFERENCE, **13** DEGRADATION.
- **E11 All Metrics Decision Counts** (total=864): **657** IMPROVEMENT, **105** NO_MEANINGFUL_DIFFERENCE, **102** DEGRADATION.

| Slice | Model | Candidate | Baseline | Metric | Candidate Mean [95% CI] | Baseline Mean [95% CI] | HL Shift | Holm p | W/L/T | Decision |
|---|---|---|---|---|---|---|---|---|---|---|
| E11_5KM | M1 | S6 | S2 | contacts_per_fulfilled_request | 13.9 [13.5, 14.2] | 15.1 [14.8, 15.5] | -1.1 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M1 | S6 | S4 | contacts_per_fulfilled_request | 13.9 [13.5, 14.2] | 28.3 [27.6, 29.1] | -14.3 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M1 | S7 | S2 | contacts_per_fulfilled_request | 8.3 [8.2, 8.4] | 15.1 [14.8, 15.5] | -6.8 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M1 | S7 | S4 | contacts_per_fulfilled_request | 8.3 [8.2, 8.4] | 28.3 [27.6, 29.1] | -20.1 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M1 | S6 | S2 | fulfillment_within_deadline | 0.514 [0.506, 0.522] | 0.484 [0.477, 0.491] | +0.027 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M1 | S6 | S4 | fulfillment_within_deadline | 0.514 [0.506, 0.522] | 0.294 [0.288, 0.301] | +0.218 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M1 | S7 | S2 | fulfillment_within_deadline | 0.692 [0.685, 0.699] | 0.484 [0.477, 0.491] | +0.207 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M1 | S7 | S4 | fulfillment_within_deadline | 0.692 [0.685, 0.699] | 0.294 [0.288, 0.301] | +0.398 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M2 | S6 | S2 | contacts_per_fulfilled_request | 22.3 [21.7, 22.9] | 29.7 [28.9, 30.5] | -7.3 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M2 | S6 | S4 | contacts_per_fulfilled_request | 22.3 [21.7, 22.9] | 681.0 [590.4, 790.5] | -616.0 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M2 | S7 | S2 | contacts_per_fulfilled_request | 13.0 [12.8, 13.2] | 29.7 [28.9, 30.5] | -16.6 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M2 | S7 | S4 | contacts_per_fulfilled_request | 13.0 [12.8, 13.2] | 681.0 [590.4, 790.5] | -626.0 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M2 | S6 | S2 | fulfillment_within_deadline | 0.358 [0.350, 0.367] | 0.283 [0.276, 0.289] | +0.074 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M2 | S6 | S4 | fulfillment_within_deadline | 0.358 [0.350, 0.367] | 0.016 [0.014, 0.019] | +0.341 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M2 | S7 | S2 | fulfillment_within_deadline | 0.531 [0.524, 0.538] | 0.283 [0.276, 0.289] | +0.248 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M2 | S7 | S4 | fulfillment_within_deadline | 0.531 [0.524, 0.538] | 0.016 [0.014, 0.019] | +0.513 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M3 | S6 | S2 | contacts_per_fulfilled_request | 13.6 [13.3, 13.8] | 14.8 [14.5, 15.1] | -1.2 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| E11_5KM | M3 | S6 | S4 | contacts_per_fulfilled_request | 13.6 [13.3, 13.8] | 7.7 [7.6, 7.9] | +5.8 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E11_5KM | M3 | S7 | S2 | contacts_per_fulfilled_request | 8.2 [8.0, 8.3] | 14.8 [14.5, 15.1] | -6.6 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M3 | S7 | S4 | contacts_per_fulfilled_request | 8.2 [8.0, 8.3] | 7.7 [7.6, 7.9] | +0.4 | < 0.0001 | 2/28/0 | **DEGRADATION** |
| E11_5KM | M3 | S6 | S2 | fulfillment_within_deadline | 0.522 [0.516, 0.527] | 0.493 [0.486, 0.500] | +0.028 | < 0.0001 | 28/1/1 | **IMPROVEMENT** |
| E11_5KM | M3 | S6 | S4 | fulfillment_within_deadline | 0.522 [0.516, 0.527] | 0.748 [0.741, 0.755] | -0.226 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E11_5KM | M3 | S7 | S2 | fulfillment_within_deadline | 0.701 [0.695, 0.707] | 0.493 [0.486, 0.500] | +0.210 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_5KM | M3 | S7 | S4 | fulfillment_within_deadline | 0.701 [0.695, 0.707] | 0.748 [0.741, 0.755] | -0.047 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E11_10KM | M1 | S6 | S2 | contacts_per_fulfilled_request | 13.9 [13.6, 14.2] | 15.1 [14.8, 15.5] | -1.3 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| E11_10KM | M1 | S6 | S4 | contacts_per_fulfilled_request | 13.9 [13.6, 14.2] | 28.3 [27.6, 29.1] | -14.5 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M1 | S7 | S2 | contacts_per_fulfilled_request | 8.2 [8.1, 8.4] | 15.1 [14.8, 15.5] | -6.9 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M1 | S7 | S4 | contacts_per_fulfilled_request | 8.2 [8.1, 8.4] | 28.3 [27.6, 29.1] | -20.0 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M1 | S6 | S2 | fulfillment_within_deadline | 0.514 [0.507, 0.521] | 0.484 [0.477, 0.491] | +0.029 | < 0.0001 | 28/2/0 | **IMPROVEMENT** |
| E11_10KM | M1 | S6 | S4 | fulfillment_within_deadline | 0.514 [0.507, 0.521] | 0.294 [0.288, 0.301] | +0.223 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M1 | S7 | S2 | fulfillment_within_deadline | 0.694 [0.687, 0.699] | 0.484 [0.477, 0.491] | +0.209 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M1 | S7 | S4 | fulfillment_within_deadline | 0.694 [0.687, 0.699] | 0.294 [0.288, 0.301] | +0.402 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M2 | S6 | S2 | contacts_per_fulfilled_request | 22.2 [21.7, 22.8] | 29.7 [28.9, 30.5] | -7.4 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M2 | S6 | S4 | contacts_per_fulfilled_request | 22.2 [21.7, 22.8] | 681.0 [590.4, 790.5] | -616.5 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M2 | S7 | S2 | contacts_per_fulfilled_request | 13.0 [12.7, 13.3] | 29.7 [28.9, 30.5] | -16.7 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M2 | S7 | S4 | contacts_per_fulfilled_request | 13.0 [12.7, 13.3] | 681.0 [590.4, 790.5] | -625.9 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M2 | S6 | S2 | fulfillment_within_deadline | 0.358 [0.351, 0.365] | 0.283 [0.276, 0.289] | +0.075 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M2 | S6 | S4 | fulfillment_within_deadline | 0.358 [0.351, 0.365] | 0.016 [0.014, 0.019] | +0.342 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M2 | S7 | S2 | fulfillment_within_deadline | 0.534 [0.524, 0.543] | 0.283 [0.276, 0.289] | +0.251 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M2 | S7 | S4 | fulfillment_within_deadline | 0.534 [0.524, 0.543] | 0.016 [0.014, 0.019] | +0.517 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M3 | S6 | S2 | contacts_per_fulfilled_request | 13.4 [13.1, 13.6] | 14.8 [14.5, 15.1] | -1.5 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| E11_10KM | M3 | S6 | S4 | contacts_per_fulfilled_request | 13.4 [13.1, 13.6] | 7.7 [7.6, 7.9] | +5.5 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E11_10KM | M3 | S7 | S2 | contacts_per_fulfilled_request | 8.1 [8.0, 8.2] | 14.8 [14.5, 15.1] | -6.7 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M3 | S7 | S4 | contacts_per_fulfilled_request | 8.1 [8.0, 8.2] | 7.7 [7.6, 7.9] | +0.3 | 0.0007 | 6/24/0 | **DEGRADATION** |
| E11_10KM | M3 | S6 | S2 | fulfillment_within_deadline | 0.528 [0.521, 0.536] | 0.493 [0.486, 0.500] | +0.036 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| E11_10KM | M3 | S6 | S4 | fulfillment_within_deadline | 0.528 [0.521, 0.536] | 0.748 [0.741, 0.755] | -0.217 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E11_10KM | M3 | S7 | S2 | fulfillment_within_deadline | 0.707 [0.701, 0.712] | 0.493 [0.486, 0.500] | +0.214 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_10KM | M3 | S7 | S4 | fulfillment_within_deadline | 0.707 [0.701, 0.712] | 0.748 [0.741, 0.755] | -0.041 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E11_20KM | M1 | S6 | S2 | contacts_per_fulfilled_request | 13.8 [13.6, 14.1] | 15.1 [14.8, 15.5] | -1.3 | < 0.0001 | 27/3/0 | **IMPROVEMENT** |
| E11_20KM | M1 | S6 | S4 | contacts_per_fulfilled_request | 13.8 [13.6, 14.1] | 28.3 [27.6, 29.1] | -14.4 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M1 | S7 | S2 | contacts_per_fulfilled_request | 8.2 [8.1, 8.3] | 15.1 [14.8, 15.5] | -6.9 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M1 | S7 | S4 | contacts_per_fulfilled_request | 8.2 [8.1, 8.3] | 28.3 [27.6, 29.1] | -20.1 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M1 | S6 | S2 | fulfillment_within_deadline | 0.514 [0.507, 0.521] | 0.484 [0.477, 0.491] | +0.030 | < 0.0001 | 26/4/0 | **IMPROVEMENT** |
| E11_20KM | M1 | S6 | S4 | fulfillment_within_deadline | 0.514 [0.507, 0.521] | 0.294 [0.288, 0.301] | +0.219 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M1 | S7 | S2 | fulfillment_within_deadline | 0.702 [0.695, 0.709] | 0.484 [0.477, 0.491] | +0.218 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M1 | S7 | S4 | fulfillment_within_deadline | 0.702 [0.695, 0.709] | 0.294 [0.288, 0.301] | +0.407 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M2 | S6 | S2 | contacts_per_fulfilled_request | 22.5 [21.9, 23.1] | 29.7 [28.9, 30.5] | -7.1 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M2 | S6 | S4 | contacts_per_fulfilled_request | 22.5 [21.9, 23.1] | 681.0 [590.4, 790.5] | -616.1 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M2 | S7 | S2 | contacts_per_fulfilled_request | 13.8 [13.5, 14.2] | 29.7 [28.9, 30.5] | -15.8 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M2 | S7 | S4 | contacts_per_fulfilled_request | 13.8 [13.5, 14.2] | 681.0 [590.4, 790.5] | -625.0 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M2 | S6 | S2 | fulfillment_within_deadline | 0.355 [0.347, 0.362] | 0.283 [0.276, 0.289] | +0.072 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M2 | S6 | S4 | fulfillment_within_deadline | 0.355 [0.347, 0.362] | 0.016 [0.014, 0.019] | +0.339 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M2 | S7 | S2 | fulfillment_within_deadline | 0.511 [0.503, 0.520] | 0.283 [0.276, 0.289] | +0.231 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M2 | S7 | S4 | fulfillment_within_deadline | 0.511 [0.503, 0.520] | 0.016 [0.014, 0.019] | +0.496 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M3 | S6 | S2 | contacts_per_fulfilled_request | 13.3 [13.0, 13.6] | 14.8 [14.5, 15.1] | -1.5 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| E11_20KM | M3 | S6 | S4 | contacts_per_fulfilled_request | 13.3 [13.0, 13.6] | 7.7 [7.6, 7.9] | +5.5 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E11_20KM | M3 | S7 | S2 | contacts_per_fulfilled_request | 7.6 [7.5, 7.7] | 14.8 [14.5, 15.1] | -7.2 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M3 | S7 | S4 | contacts_per_fulfilled_request | 7.6 [7.5, 7.7] | 7.7 [7.6, 7.9] | -0.1 | 0.0999 | 19/11/0 | **NO_MEANINGFUL_DIFFERENCE** |
| E11_20KM | M3 | S6 | S2 | fulfillment_within_deadline | 0.530 [0.523, 0.537] | 0.493 [0.486, 0.500] | +0.037 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| E11_20KM | M3 | S6 | S4 | fulfillment_within_deadline | 0.530 [0.523, 0.537] | 0.748 [0.741, 0.755] | -0.216 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E11_20KM | M3 | S7 | S2 | fulfillment_within_deadline | 0.730 [0.725, 0.735] | 0.493 [0.486, 0.500] | +0.237 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_20KM | M3 | S7 | S4 | fulfillment_within_deadline | 0.730 [0.725, 0.735] | 0.748 [0.741, 0.755] | -0.019 | 0.0002 | 5/25/0 | **DEGRADATION** |
| E11_40KM | M1 | S6 | S2 | contacts_per_fulfilled_request | 13.9 [13.7, 14.1] | 15.1 [14.8, 15.5] | -1.2 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| E11_40KM | M1 | S6 | S4 | contacts_per_fulfilled_request | 13.9 [13.7, 14.1] | 28.3 [27.6, 29.1] | -14.4 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M1 | S7 | S2 | contacts_per_fulfilled_request | 8.8 [8.6, 8.9] | 15.1 [14.8, 15.5] | -6.4 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M1 | S7 | S4 | contacts_per_fulfilled_request | 8.8 [8.6, 8.9] | 28.3 [27.6, 29.1] | -19.5 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M1 | S6 | S2 | fulfillment_within_deadline | 0.513 [0.507, 0.518] | 0.484 [0.477, 0.491] | +0.027 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| E11_40KM | M1 | S6 | S4 | fulfillment_within_deadline | 0.513 [0.507, 0.518] | 0.294 [0.288, 0.301] | +0.217 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M1 | S7 | S2 | fulfillment_within_deadline | 0.678 [0.672, 0.683] | 0.484 [0.477, 0.491] | +0.193 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M1 | S7 | S4 | fulfillment_within_deadline | 0.678 [0.672, 0.683] | 0.294 [0.288, 0.301] | +0.384 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M2 | S6 | S2 | contacts_per_fulfilled_request | 22.5 [21.9, 23.0] | 29.7 [28.9, 30.5] | -7.1 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M2 | S6 | S4 | contacts_per_fulfilled_request | 22.5 [21.9, 23.0] | 681.0 [590.4, 790.5] | -615.2 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M2 | S7 | S2 | contacts_per_fulfilled_request | 18.8 [18.4, 19.2] | 29.7 [28.9, 30.5] | -10.9 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M2 | S7 | S4 | contacts_per_fulfilled_request | 18.8 [18.4, 19.2] | 681.0 [590.4, 790.5] | -620.5 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M2 | S6 | S2 | fulfillment_within_deadline | 0.355 [0.349, 0.362] | 0.283 [0.276, 0.289] | +0.071 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M2 | S6 | S4 | fulfillment_within_deadline | 0.355 [0.349, 0.362] | 0.016 [0.014, 0.019] | +0.338 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M2 | S7 | S2 | fulfillment_within_deadline | 0.411 [0.404, 0.418] | 0.283 [0.276, 0.289] | +0.128 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M2 | S7 | S4 | fulfillment_within_deadline | 0.411 [0.404, 0.418] | 0.016 [0.014, 0.019] | +0.394 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M3 | S6 | S2 | contacts_per_fulfilled_request | 13.3 [13.1, 13.5] | 14.8 [14.5, 15.1] | -1.5 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| E11_40KM | M3 | S6 | S4 | contacts_per_fulfilled_request | 13.3 [13.1, 13.5] | 7.7 [7.6, 7.9] | +5.5 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E11_40KM | M3 | S7 | S2 | contacts_per_fulfilled_request | 7.4 [7.2, 7.5] | 14.8 [14.5, 15.1] | -7.5 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M3 | S7 | S4 | contacts_per_fulfilled_request | 7.4 [7.2, 7.5] | 7.7 [7.6, 7.9] | -0.4 | < 0.0001 | 26/4/0 | **IMPROVEMENT** |
| E11_40KM | M3 | S6 | S2 | fulfillment_within_deadline | 0.530 [0.524, 0.536] | 0.493 [0.486, 0.500] | +0.037 | < 0.0001 | 28/2/0 | **IMPROVEMENT** |
| E11_40KM | M3 | S6 | S4 | fulfillment_within_deadline | 0.530 [0.524, 0.536] | 0.748 [0.741, 0.755] | -0.219 | < 0.0001 | 0/30/0 | **DEGRADATION** |
| E11_40KM | M3 | S7 | S2 | fulfillment_within_deadline | 0.749 [0.744, 0.755] | 0.493 [0.486, 0.500] | +0.256 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E11_40KM | M3 | S7 | S4 | fulfillment_within_deadline | 0.749 [0.744, 0.755] | 0.748 [0.741, 0.755] | +0.001 | 0.8210 | 14/16/0 | **NO_MEANINGFUL_DIFFERENCE** |

## 4. E12 — Tie-Break Strategy (DONOR_ID vs LEAST_RECENTLY_CONTACTED)

- **E12 Protocol Metrics Decision Counts** (total=12): **12** IMPROVEMENT, **0** NO_MEANINGFUL_DIFFERENCE, **0** DEGRADATION.
- **E12 All Metrics Decision Counts** (total=57): **38** IMPROVEMENT, **19** NO_MEANINGFUL_DIFFERENCE, **0** DEGRADATION.

| Model | Candidate | Baseline | Metric | Candidate Mean [95% CI] | Baseline Mean [95% CI] | HL Shift | Holm p | W/L/T | Decision |
|---|---|---|---|---|---|---|---|---|---|
| M1 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | donors_ever_contacted_share | 0.183 [0.180, 0.186] | 0.095 [0.094, 0.096] | +0.088 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| M1 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | fulfillment_within_deadline | 0.551 [0.545, 0.558] | 0.514 [0.507, 0.521] | +0.038 | < 0.0001 | 28/1/1 | **IMPROVEMENT** |
| M1 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | per_donor_contact_gini | 0.8 [0.8, 0.8] | 0.9 [0.9, 0.9] | -0.1 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| M1 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | per_donor_contact_max | 6.1 [5.4, 6.9] | 11.1 [10.7, 11.5] | -5.0 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| M2 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | donors_ever_contacted_share | 0.195 [0.191, 0.198] | 0.094 [0.093, 0.095] | +0.101 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| M2 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | fulfillment_within_deadline | 0.449 [0.442, 0.456] | 0.358 [0.351, 0.365] | +0.090 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| M2 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | per_donor_contact_gini | 0.8 [0.8, 0.8] | 0.9 [0.9, 0.9] | -0.1 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| M2 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | per_donor_contact_max | 6.5 [5.9, 7.3] | 11.7 [11.2, 12.4] | -5.5 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| M3 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | donors_ever_contacted_share | 0.183 [0.179, 0.186] | 0.095 [0.094, 0.096] | +0.088 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| M3 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | fulfillment_within_deadline | 0.561 [0.553, 0.568] | 0.528 [0.520, 0.535] | +0.033 | < 0.0001 | 29/1/0 | **IMPROVEMENT** |
| M3 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | per_donor_contact_gini | 0.8 [0.8, 0.8] | 0.9 [0.9, 0.9] | -0.1 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| M3 | S6_LEAST_RECENTLY_CONTACTED | S6_DONOR_ID | per_donor_contact_max | 6.2 [5.5, 7.0] | 11.2 [10.7, 11.9] | -5.0 | < 0.0001 | 29/0/1 | **IMPROVEMENT** |

## 5. E3B — Rarity Penalty Variants Across Scarcity Multipliers

- **E3B S6 vs Variants (Protocol Metrics) Decision Counts** (total=36): **12** IMPROVEMENT, **24** NO_MEANINGFUL_DIFFERENCE, **0** DEGRADATION.
- **E3B All Metrics Decision Counts** (total=1080): **315** IMPROVEMENT, **746** NO_MEANINGFUL_DIFFERENCE, **19** DEGRADATION.

| Slice | Model | Candidate | Baseline | Metric | Candidate Mean [95% CI] | Baseline Mean [95% CI] | HL Shift | Holm p | W/L/T | Decision |
|---|---|---|---|---|---|---|---|---|---|---|
| E3B_1.0X | M1 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.003 [0.000, 0.006] | 0.002 [0.000, 0.004] | +0.000 | 1.0000 | 1/2/27 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.0X | M1 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.003 [0.000, 0.006] | 0.003 [0.000, 0.007] | +0.000 | 1.0000 | 2/3/25 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.0X | M1 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.003 [0.000, 0.006] | 0.481 [0.457, 0.507] | -0.477 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E3B_1.0X | M2 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.000 [0.000, 0.000] | +0.000 | 1.0000 | 0/0/30 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.0X | M2 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.000 [0.000, 0.000] | +0.000 | 1.0000 | 0/0/30 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.0X | M2 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.418 [0.389, 0.446] | -0.422 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E3B_1.0X | M3 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.002 [0.000, 0.004] | 0.002 [0.000, 0.004] | +0.000 | 1.0000 | 2/1/27 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.0X | M3 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.002 [0.000, 0.004] | 0.002 [0.000, 0.004] | +0.000 | 1.0000 | 2/2/26 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.0X | M3 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.002 [0.000, 0.004] | 0.434 [0.406, 0.466] | -0.430 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E3B_1.5X | M1 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.000 [0.000, 0.000] | +0.000 | 1.0000 | 0/0/30 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.5X | M1 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.001 [0.000, 0.003] | +0.000 | 1.0000 | 1/0/29 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.5X | M1 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.352 [0.330, 0.372] | -0.355 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E3B_1.5X | M2 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.001 [0.000, 0.002] | +0.000 | 1.0000 | 1/0/29 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.5X | M2 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.000 [0.000, 0.000] | +0.000 | 1.0000 | 0/0/30 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.5X | M2 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.293 [0.277, 0.307] | -0.295 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E3B_1.5X | M3 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.001 [0.000, 0.002] | +0.000 | 0.5000 | 2/0/28 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.5X | M3 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.002 [0.000, 0.004] | +0.000 | 0.5000 | 3/0/27 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_1.5X | M3 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.328 [0.307, 0.347] | -0.326 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E3B_2.0X | M1 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.001 [0.000, 0.003] | +0.000 | 1.0000 | 2/0/28 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_2.0X | M1 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.001 [0.000, 0.003] | +0.000 | 1.0000 | 2/0/28 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_2.0X | M1 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.277 [0.258, 0.296] | -0.276 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E3B_2.0X | M2 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.001 [0.000, 0.002] | +0.000 | 1.0000 | 1/0/29 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_2.0X | M2 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.000 [0.000, 0.000] | +0.000 | 1.0000 | 0/0/30 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_2.0X | M2 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.217 [0.202, 0.232] | -0.217 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E3B_2.0X | M3 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.001 [0.000, 0.002] | 0.001 [0.000, 0.003] | +0.000 | 0.7500 | 3/1/26 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_2.0X | M3 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.001 [0.000, 0.002] | 0.000 [0.000, 0.001] | +0.000 | 0.7500 | 0/2/28 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_2.0X | M3 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.001 [0.000, 0.002] | 0.246 [0.228, 0.264] | -0.241 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E3B_3.0X | M1 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.000 [0.000, 0.000] | +0.000 | 1.0000 | 0/0/30 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_3.0X | M1 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.000 [0.000, 0.000] | +0.000 | 1.0000 | 0/0/30 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_3.0X | M1 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.180 [0.167, 0.193] | -0.180 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E3B_3.0X | M2 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.000 [0.000, 0.001] | +0.000 | 1.0000 | 1/0/29 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_3.0X | M2 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.000 [0.000, 0.001] | +0.000 | 1.0000 | 1/0/29 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_3.0X | M2 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.000 [0.000, 0.000] | 0.174 [0.163, 0.186] | -0.175 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |
| E3B_3.0X | M3 | S6 | S6_EXACT_MATCH_ONLY | rare_type_waste_rate | 0.000 [0.000, 0.001] | 0.001 [0.000, 0.001] | +0.000 | 1.0000 | 2/1/27 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_3.0X | M3 | S6 | S6_LOG_GRADIENT | rare_type_waste_rate | 0.000 [0.000, 0.001] | 0.000 [0.000, 0.001] | +0.000 | 1.0000 | 1/1/28 | **NO_MEANINGFUL_DIFFERENCE** |
| E3B_3.0X | M3 | S6 | S6_NO_RARITY | rare_type_waste_rate | 0.000 [0.000, 0.001] | 0.166 [0.154, 0.178] | -0.165 | < 0.0001 | 30/0/0 | **IMPROVEMENT** |

