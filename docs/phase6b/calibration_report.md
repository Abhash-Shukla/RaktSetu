# LifeLine / RaktSetu — Calibration Lift Report (CAL)

Evaluated per `docs/PROTOCOL_ADDENDUM_1.md` across reporting seeds 1–30 and response models M1–M3.
Measures mean true acceptance probability (via simulation Oracle, for measurement only) of the top-1 donor chosen by **S4** and **S5B**, divided by the mean over the eligible candidate pool.
No simulator or engine parameter was tuned toward the Wu et al. (2022) 1.25x–2.00x reference range.

| Response Model | System | Seeds | Top-1 Mean Prob [95% CI] | Eligible Pool Mean [95% CI] | Calibration Lift [95% CI] | vs Wu et al. 2022 (1.25x–2.00x) |
|---|---|---|---|---|---|---|
| M1 | S4 | 30 | 0.1886 [0.1715, 0.2078] | 0.0805 [0.0800, 0.0811] | 2.341x [2.127x, 2.576x] | Above 2.00x range |
| M1 | S5B | 30 | 0.5553 [0.5482, 0.5625] | 0.0805 [0.0800, 0.0811] | 6.901x [6.797x, 7.003x] | Above 2.00x range |
| M2 | S4 | 30 | 0.1882 [0.1715, 0.2076] | 0.0804 [0.0799, 0.0810] | 2.340x [2.127x, 2.576x] | Above 2.00x range |
| M2 | S5B | 30 | 0.5230 [0.5149, 0.5314] | 0.0804 [0.0799, 0.0810] | 6.507x [6.407x, 6.607x] | Above 2.00x range |
| M3 | S4 | 30 | 0.6557 [0.6189, 0.6955] | 0.2754 [0.2745, 0.2764] | 2.380x [2.247x, 2.519x] | Above 2.00x range |
| M3 | S5B | 30 | 0.6709 [0.6383, 0.7043] | 0.2754 [0.2745, 0.2764] | 2.436x [2.319x, 2.551x] | Above 2.00x range |

## Observations
- **M1**: S4 = 2.341x [2.127x, 2.576x]; S5B = 6.901x [6.797x, 7.003x].
- **M2**: S4 = 2.340x [2.127x, 2.576x]; S5B = 6.507x [6.407x, 6.607x].
- **M3**: S4 = 2.380x [2.247x, 2.519x]; S5B = 2.436x [2.319x, 2.551x].

> **Note**: All parameters remain strictly fixed to `docs/PARAMETERS.md`. Any lift falling outside the 1.25x–2.00x reference band is reported directly without post-hoc parameter tuning.
