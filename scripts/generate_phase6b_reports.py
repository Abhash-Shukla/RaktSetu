#!/usr/bin/env python3
"""
Generates docs/phase6b/calibration_report.md and docs/phase6b/results_addendum.md
strictly from Phase 6b raw CSV outputs in results/.
"""

import os
import json
import pandas as pd

os.makedirs("docs/phase6b", exist_ok=True)


def load_csv(path):
    if os.path.exists(path):
        return pd.read_csv(path)
    return None


def fmt_p(p):
    return "< 0.0001" if p < 0.0001 else f"{p:.4f}"


def generate_calibration_report():
    cal_sum = load_csv("results/cal-final/cal_summary.csv")
    if cal_sum is None:
        print("Skipping calibration_report.md (results/cal-final/cal_summary.csv not found)")
        return

    lines = []
    lines.append("# LifeLine / RaktSetu — Calibration Lift Report (CAL)")
    lines.append("")
    lines.append("Evaluated per `docs/PROTOCOL_ADDENDUM_1.md` across reporting seeds 1–30 and response models M1–M3.")
    lines.append("Measures mean true acceptance probability (via simulation Oracle, for measurement only) of the top-1 donor chosen by **S4** and **S5B**, divided by the mean over the eligible candidate pool.")
    lines.append("No simulator or engine parameter was tuned toward the Wu et al. (2022) 1.25x–2.00x reference range.")
    lines.append("")
    lines.append("| Response Model | System | Seeds | Top-1 Mean Prob [95% CI] | Eligible Pool Mean [95% CI] | Calibration Lift [95% CI] | vs Wu et al. 2022 (1.25x–2.00x) |")
    lines.append("|---|---|---|---|---|---|---|")

    for _, r in cal_sum.iterrows():
        lift = r["lift"]
        if lift < 1.25:
            status = "Below 1.25x range"
        elif lift > 2.00:
            status = "Above 2.00x range"
        else:
            status = "Within 1.25x–2.00x range"
        top_str = f"{r['top1_mean_prob']:.4f} [{r['top1_ci_lower']:.4f}, {r['top1_ci_upper']:.4f}]"
        pool_str = f"{r['pool_mean_prob']:.4f} [{r['pool_ci_lower']:.4f}, {r['pool_ci_upper']:.4f}]"
        lift_str = f"{lift:.3f}x [{r['lift_ci_lower']:.3f}x, {r['lift_ci_upper']:.3f}x]"
        lines.append(f"| {r['response_model']} | {r['system']} | {int(r['seeds'])} | {top_str} | {pool_str} | {lift_str} | {status} |")

    lines.append("")
    lines.append("## Observations")
    for model in ["M1", "M2", "M3"]:
        m_df = cal_sum[cal_sum["response_model"] == model]
        if m_df.empty:
            continue
        parts = []
        for _, r in m_df.iterrows():
            parts.append(f"{r['system']} = {r['lift']:.3f}x [{r['lift_ci_lower']:.3f}x, {r['lift_ci_upper']:.3f}x]")
        lines.append(f"- **{model}**: " + "; ".join(parts) + ".")
    lines.append("")
    lines.append("> **Note**: All parameters remain strictly fixed to `docs/PARAMETERS.md`. Any lift falling outside the 1.25x–2.00x reference band is reported directly without post-hoc parameter tuning.")

    out_path = "docs/phase6b/calibration_report.md"
    with open(out_path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    print(f"Generated {out_path}")


def append_comparison_table(lines, df, slice_col=None):
    lines.append("| " + ("Slice | " if slice_col else "") + "Model | Candidate | Baseline | Metric | Candidate Mean [95% CI] | Baseline Mean [95% CI] | HL Shift | Holm p | W/L/T | Decision |")
    lines.append("|" + ("---|" if slice_col else "") + "---|---|---|---|---|---|---|---|---|---|")
    for _, r in df.iterrows():
        is_rate = any(k in r["metric"] for k in ["fulfillment", "share", "waste"])
        c_str = f"{r['candidate_mean']:.3f} [{r['candidate_ci_lower']:.3f}, {r['candidate_ci_upper']:.3f}]" if is_rate else f"{r['candidate_mean']:.1f} [{r['candidate_ci_lower']:.1f}, {r['candidate_ci_upper']:.1f}]"
        b_str = f"{r['baseline_mean']:.3f} [{r['baseline_ci_lower']:.3f}, {r['baseline_ci_upper']:.3f}]" if is_rate else f"{r['baseline_mean']:.1f} [{r['baseline_ci_lower']:.1f}, {r['baseline_ci_upper']:.1f}]"
        hl_str = f"{r['hodges_lehmann_shift']:+.3f}" if is_rate else f"{r['hodges_lehmann_shift']:+.1f}"
        wlt = f"{int(r['wins'])}/{int(r['losses'])}/{int(r['ties'])}"
        prefix = f"{r['experiment']} | " if slice_col else ""
        lines.append(f"| {prefix}{r['response_model']} | {r['candidate_system']} | {r['baseline_system']} | {r['metric']} | {c_str} | {b_str} | {hl_str} | {fmt_p(r['holm_p'])} | {wlt} | **{r['decision']}** |")


def append_decision_summary(lines, df, label):
    counts = df["decision"].value_counts().to_dict()
    imp = counts.get("IMPROVEMENT", 0)
    tie = counts.get("NO_MEANINGFUL_DIFFERENCE", 0)
    deg = counts.get("DEGRADATION", 0)
    lines.append(f"- **{label} Decision Counts** (total={len(df)}): **{imp}** IMPROVEMENT, **{tie}** NO_MEANINGFUL_DIFFERENCE, **{deg}** DEGRADATION.")


def generate_results_addendum():
    lines = []
    lines.append("# LifeLine / RaktSetu — Protocol Addendum 1 Results (Phase 6b)")
    lines.append("")
    lines.append("Pre-registered extensions under `docs/PROTOCOL_ADDENDUM_1.md` (tag `protocol-v1.1`), reporting seeds 1–30 across response models M1–M3.")
    lines.append("Decision rule (verbatim): *an improvement is claimed only if Holm-adjusted $p < 0.05$ and the effect is non-negligible; otherwise it is reported as no meaningful difference. Losses and ties appear in the main text.*")
    lines.append("")

    # 1. S5B
    s5b_stat = load_csv("results/s5b-final/s5b_statistical_summary.csv")
    s5b_val = load_csv("results/s5b-final/s5b_validation_metrics.csv")
    if s5b_stat is not None and s5b_val is not None:
        lines.append("## 1. S5B — Request-Conditional Learned Ranker")
        lines.append("")
        lines.append("### Validation Metrics (80/20 Chronological Split on 200,000-Event Outreach Log)")
        lines.append("")
        lines.append("| Response Model | Seeds | Train Events | Val Events | Mean Val AUC | Mean Val Log Loss |")
        lines.append("|---|---|---|---|---|---|")
        for model in ["M1", "M2", "M3"]:
            sub = s5b_val[s5b_val["response_model"] == model]
            if sub.empty:
                continue
            lines.append(f"| {model} | {len(sub)} | {int(sub['train_size'].iloc[0]):,} | {int(sub['validation_size'].iloc[0]):,} | {sub['validation_auc'].mean():.4f} | {sub['validation_log_loss'].mean():.4f} |")
        lines.append("")

        prim = s5b_stat[(s5b_stat["baseline_system"] == "S5B") & (s5b_stat["metric"].isin(["fulfillment_within_deadline", "contacts_per_fulfilled_request"]))]
        lines.append("### Primary Comparisons: S6 and S7 vs S5B")
        lines.append("")
        append_decision_summary(lines, prim, "S5B Primary Metrics")
        append_decision_summary(lines, s5b_stat, "S5B All Metrics & Baselines")
        lines.append("")
        append_comparison_table(lines, prim)
        lines.append("")

    # 2. E5B
    e5b_stat = load_csv("results/e5b-final/e5b_statistical_summary.csv")
    if e5b_stat is not None:
        lines.append("## 2. E5B — Sequential Fallback vs Top-B Parallel Outreach")
        lines.append("")
        prim = e5b_stat[e5b_stat["metric"].isin(["fulfillment_within_deadline", "contacts_per_fulfilled_request", "time_to_fulfill_median_minutes"])]
        append_decision_summary(lines, prim, "E5B Primary Metrics")
        append_decision_summary(lines, e5b_stat, "E5B All Metrics")
        lines.append("")
        append_comparison_table(lines, prim, slice_col=True)
        lines.append("")

    # 3. E11
    e11_stat = load_csv("results/e11-final/e11_statistical_summary.csv")
    if e11_stat is not None:
        lines.append("## 3. E11 — Proximity Half-Distance Override Sensitivity")
        lines.append("")
        prim = e11_stat[e11_stat["metric"].isin(["fulfillment_within_deadline", "contacts_per_fulfilled_request"])]
        append_decision_summary(lines, prim, "E11 Primary Metrics")
        append_decision_summary(lines, e11_stat, "E11 All Metrics")
        lines.append("")
        append_comparison_table(lines, prim, slice_col=True)
        lines.append("")

    # 4. E12
    e12_stat = load_csv("results/e12-final/e12_statistical_summary.csv")
    if e12_stat is not None:
        lines.append("## 4. E12 — Tie-Break Strategy (DONOR_ID vs LEAST_RECENTLY_CONTACTED)")
        lines.append("")
        prim = e12_stat[e12_stat["metric"].isin(["fulfillment_within_deadline", "per_donor_contact_gini", "per_donor_contact_max", "donors_ever_contacted_share"])]
        append_decision_summary(lines, prim, "E12 Protocol Metrics")
        append_decision_summary(lines, e12_stat, "E12 All Metrics")
        lines.append("")
        append_comparison_table(lines, prim)
        lines.append("")

    # 5. E3B
    e3b_stat = load_csv("results/e3b-final/e3b_statistical_summary.csv")
    if e3b_stat is not None:
        lines.append("## 5. E3B — Rarity Penalty Variants Across Scarcity Multipliers")
        lines.append("")
        prim = e3b_stat[(e3b_stat["candidate_system"] == "S6") & (e3b_stat["metric"].isin(["rare_type_waste_rate", "rare_request_fulfillment", "common_request_fulfillment"]))]
        append_decision_summary(lines, prim, "E3B S6 vs Variants (Protocol Metrics)")
        append_decision_summary(lines, e3b_stat, "E3B All Metrics")
        lines.append("")
        append_comparison_table(lines, prim, slice_col=True)
        lines.append("")

    out_path = "docs/phase6b/results_addendum.md"
    with open(out_path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    print(f"Generated {out_path}")


def main():
    generate_calibration_report()
    generate_results_addendum()


if __name__ == "__main__":
    main()
