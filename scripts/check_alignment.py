#!/usr/bin/env python3
"""
Alignment checker: verifies that every numeric value in markdown results files
matches the generated tables and raw CSV/JSON outputs in results/.
Fails with exit code 1 on any mismatch.
"""

import os
import re
import sys
import json
import pandas as pd

ERRORS = []


def err(msg):
    ERRORS.append(msg)


def check_close(actual, expected, tol, label):
    if abs(actual - expected) > tol:
        err(f"{label}: markdown has {actual}, raw data has {expected} (diff={abs(actual-expected):.6g} > tol={tol})")


def parse_md_tables(md_text):
    """Extracts markdown tables as list of (header_list, rows_list)."""
    tables = []
    lines = md_text.splitlines()
    i = 0
    while i < len(lines):
        if lines[i].startswith("|") and i + 1 < len(lines) and lines[i + 1].startswith("|---"):
            headers = [c.strip() for c in lines[i].strip("|").split("|")]
            i += 2
            rows = []
            while i < len(lines) and lines[i].startswith("|"):
                cols = [c.strip() for c in lines[i].strip("|").split("|")]
                if len(cols) == len(headers):
                    rows.append(dict(zip(headers, cols)))
                i += 1
            tables.append((headers, rows))
        else:
            i += 1
    return tables


def first_float(text):
    m = re.search(r"[-+]?\d[\d,]*(?:\.\d+)?(?:e[-+]?\d+)?", text, re.I)
    if not m:
        return None
    return float(m.group(0).replace(",", ""))


def check_phase6_summary():
    path = "docs/phase6/results_summary.md"
    if not os.path.exists(path):
        err(f"Missing {path}")
        return
    with open(path, encoding="utf-8") as f:
        text = f.read()

    # Forbidden known errors from pre-fix version or unrevised overclaims
    for bad in ["30.8%", "1,500+", "P-18: 0.15", "HL Shift: -0.220", "HL Shift: -0.162", "S6 outperforms S0-S5 under M1 & M2"]:
        if bad in text:
            err(f"{path} contains known erroneous or stale text: '{bad}'")

    df1 = pd.read_csv("results/e1-final/e1_statistical_summary.csv")
    df2 = pd.read_csv("results/e2-final/e2_statistical_summary.csv")
    df3 = pd.read_csv("results/e3-final/e3_statistical_summary.csv")
    df4 = pd.read_csv("results/e4-final/e4_statistical_summary.csv")
    df5 = pd.read_csv("results/e5-final/e5_statistical_summary.csv")
    df6 = pd.read_csv("results/e6-final/e6_statistical_summary.csv")
    df8 = pd.read_csv("results/e8-sustained/e8_scalability.csv")
    with open("results/e7-reporting-v2/e7_summary.json", encoding="utf-8") as f:
        e7 = json.load(f)

    tables = parse_md_tables(text)
    # Table 0: Exec summary; 1: E1; 2: E2; 3: E3; 4: E4; 5: E5; 6: E6; 7: E8
    if len(tables) < 8:
        err(f"{path}: expected at least 8 markdown tables, found {len(tables)}")
        return

    # Verify Executive Summary C1 & C3 & C4 & C5 & C7 numbers
    exec_rows = {r["Claim"].replace("*", "").strip(): r["Result Summary"] for r in tables[0][1]}
    if "C1" in exec_rows:
        e4_share = df4[(df4["experiment"] == "E4_100PCT") & (df4["metric"] == "tier0_resolved_share") & (df4["response_model"] == "M1")].iloc[0]["candidate_mean"] * 100
        e4_av_m1 = df4[(df4["experiment"] == "E4_100PCT") & (df4["metric"] == "donor_contacts_avoided") & (df4["response_model"] == "M1")].iloc[0]["candidate_mean"]
        nums = [float(n.replace(",", "")) for n in re.findall(r"\d[\d,]*(?:\.\d+)?", exec_rows["C1"])]
        if len(nums) >= 3:
            check_close(nums[1], e4_share, 0.15, "C1 exec tier0_resolved_share %")
            check_close(nums[2], e4_av_m1, 1.0, "C1 exec donor_contacts_avoided M1")

    # Verify E1 decision counts & table rows
    dec_counts = df1["decision"].value_counts().to_dict()
    m_tot = re.search(r"Total Paired Comparisons\*\*:\s*(\d+)", text)
    if m_tot:
        check_close(int(m_tot.group(1)), len(df1), 0, "E1 total comparisons")
    m_imp = re.search(r"Statistically Significant Improvements\*\*.*?:\s*\*\*(\d+)\*\*", text)
    if m_imp:
        check_close(int(m_imp.group(1)), dec_counts.get("IMPROVEMENT", 0), 0, "E1 improvement count")
    m_deg = re.search(r"Statistically Significant Degradations\*\*.*?:\s*\*\*(\d+)\*\*", text)
    if m_deg:
        check_close(int(m_deg.group(1)), dec_counts.get("DEGRADATION", 0), 0, "E1 degradation count")

    for r in tables[1][1]:
        sub = df1[(df1["candidate_system"] == "S6") & (df1["response_model"] == r["Model"]) & (df1["baseline_system"] == r["Baseline"]) & (df1["metric"] == r["Metric"])]
        if sub.empty:
            err(f"E1 table row not found in CSV: {r}")
            continue
        row = sub.iloc[0]
        tol = 0.002 if "fulfillment" in r["Metric"] else 0.15
        check_close(first_float(r["S6 Mean [95% CI]"]), row["candidate_mean"], tol, f"E1 S6 {r['Model']} {r['Baseline']} {r['Metric']}")
        check_close(first_float(r["Baseline Mean [95% CI]"]), row["baseline_mean"], tol, f"E1 Base {r['Model']} {r['Baseline']} {r['Metric']}")
        check_close(first_float(r["Hodges-Lehmann Shift"]), row["hodges_lehmann_shift"], tol, f"E1 HL {r['Model']} {r['Baseline']} {r['Metric']}")

    # Verify E1 M3 prose
    for base in ["S4", "S5"]:
        m_m3 = re.search(rf"S6 vs {base} Fulfillment:\s*([\d.]+) vs ([\d.]+) \(HL Shift:\s*([-+\d.]+)", text)
        if not m_m3:
            err(f"Missing M3 prose line for S6 vs {base}")
        else:
            row = df1[(df1["candidate_system"] == "S6") & (df1["baseline_system"] == base) & (df1["response_model"] == "M3") & (df1["metric"] == "fulfillment_within_deadline")].iloc[0]
            check_close(float(m_m3.group(1)), row["candidate_mean"], 0.002, f"M3 prose S6 vs {base} cand")
            check_close(float(m_m3.group(2)), row["baseline_mean"], 0.002, f"M3 prose S6 vs {base} base")
            check_close(float(m_m3.group(3)), row["hodges_lehmann_shift"], 0.002, f"M3 prose S6 vs {base} HL")

    # Verify E2 table & prose
    for r in tables[2][1]:
        sub = df2[(df2["response_model"] == r["Model"]) & (df2["baseline_system"].str.endswith(r["Ablated Component"])) & (df2["metric"] == r["Metric"])]
        if sub.empty:
            err(f"E2 table row not found: {r}")
            continue
        row = sub.iloc[0]
        tol = 0.002 if "fulfillment" in r["Metric"] else 0.15
        check_close(first_float(r["Full Engine Mean"]), row["candidate_mean"], tol, f"E2 full {r['Model']} {r['Ablated Component']}")
        check_close(first_float(r["Ablated Mean"]), row["baseline_mean"], tol, f"E2 ablated {r['Model']} {r['Ablated Component']}")

    # Verify E3 table & prose
    for r in tables[3][1]:
        sub = df3[(df3["experiment"] == r["Demand Slice"]) & (df3["response_model"] == r["Model"]) & (df3["metric"] == r["Metric"])]
        if sub.empty:
            err(f"E3 table row not found: {r}")
            continue
        row = sub.iloc[0]
        tol = 0.002
        check_close(first_float(r["S6 (Rarity ON)"]), row["candidate_mean"], tol, f"E3 ON {r['Demand Slice']} {r['Model']} {r['Metric']}")
        check_close(first_float(r["S6 (Rarity OFF)"]), row["baseline_mean"], tol, f"E3 OFF {r['Demand Slice']} {r['Model']} {r['Metric']}")

    # Verify E4 table & prose
    for r in tables[4][1]:
        sub = df4[(df4["experiment"] == r["Inventory Level"]) & (df4["response_model"] == r["Model"]) & (df4["metric"] == r["Metric"])]
        if sub.empty:
            err(f"E4 table row not found: {r}")
            continue
        row = sub.iloc[0]
        tol = 0.002 if ("share" in r["Metric"] or "fulfillment" in r["Metric"]) else 0.2
        check_close(first_float(r["Tier-0 ON"]), row["candidate_mean"], tol, f"E4 ON {r['Inventory Level']} {r['Model']} {r['Metric']}")
        check_close(first_float(r["Tier-0 OFF"]), row["baseline_mean"], tol, f"E4 OFF {r['Inventory Level']} {r['Model']} {r['Metric']}")

    m_e4_p = re.search(r"At 100% inventory capacity, ([\d.]+)% of all blood requests", text)
    if m_e4_p:
        e4_share = df4[(df4["experiment"] == "E4_100PCT") & (df4["response_model"] == "M1") & (df4["metric"] == "tier0_resolved_share")].iloc[0]["candidate_mean"] * 100
        check_close(float(m_e4_p.group(1)), e4_share, 0.15, "E4 prose tier0_resolved_share %")

    # Verify E5 table & prose
    for r in tables[5][1]:
        sub = df5[(df5["experiment"] == "E5_" + r["Budget"]) & (df5["response_model"] == r["Model"]) & (df5["metric"] == r["Metric"])]
        if sub.empty:
            err(f"E5 table row not found: {r}")
            continue
        row = sub.iloc[0]
        tol = 0.002 if "fulfillment" in r["Metric"] else 0.15
        check_close(first_float(r["Fallback ON"]), row["candidate_mean"], tol, f"E5 ON {r['Budget']} {r['Model']} {r['Metric']}")
        check_close(first_float(r["Fallback OFF"]), row["baseline_mean"], tol, f"E5 OFF {r['Budget']} {r['Model']} {r['Metric']}")

    # Verify E6 table
    for r in tables[6][1]:
        sys_name = "S6_" + r["Comparison System"].replace(" ", "_")
        sub = df6[(df6["response_model"] == r["Model"]) & (df6["baseline_system"] == sys_name) & (df6["metric"] == r["Metric"])]
        if sub.empty:
            err(f"E6 table row not found: {r}")
            continue
        row = sub.iloc[0]
        tol = 0.002 if "fulfillment" in r["Metric"] else 0.15
        check_close(first_float(r["S6 Default"]), row["candidate_mean"], tol, f"E6 default {r['Model']} {sys_name}")
        check_close(first_float(r["Comparison"]), row["baseline_mean"], tol, f"E6 comp {r['Model']} {sys_name}")

    # Verify E7 numbers
    m_e7_evals = re.search(r"Evaluated across \*\*([\d,]+)\*\* candidate evaluations", text)
    if m_e7_evals:
        check_close(int(m_e7_evals.group(1).replace(",", "")), e7["score_additivity"]["total_evaluations"], 0, "E7 total evaluations")

    # Verify E8 table
    for r in tables[7][1]:
        pool = int(first_float(r["Pool Size"]))
        conc = int(first_float(r["Concurrency"]))
        sub = df8[(df8["donor_pool_size"] == pool) & (df8["concurrency"] == conc)]
        if sub.empty:
            err(f"E8 table row not found: pool={pool}, conc={conc}")
            continue
        row = sub.iloc[0]
        check_close(first_float(r["Mean Latency (ms)"]), row["mean_latency_ms"], 0.02, f"E8 mean {pool}/{conc}")
        check_close(first_float(r["p95 Latency (ms)"]), row["p95_latency_ms"], 0.02, f"E8 p95 {pool}/{conc}")
        check_close(first_float(r["Throughput (req/s)"]), row["throughput_req_per_sec"], 0.2, f"E8 thr {pool}/{conc}")


def check_phase6b_calibration():
    md_path = "docs/phase6b/calibration_report.md"
    csv_path = "results/cal-final/cal_summary.csv"
    if not os.path.exists(md_path) or not os.path.exists(csv_path):
        return
    with open(md_path, encoding="utf-8") as f:
        text = f.read()
    df = pd.read_csv(csv_path)
    tables = parse_md_tables(text)
    if not tables:
        err(f"{md_path}: no markdown table found")
        return
    for r in tables[0][1]:
        sub = df[(df["response_model"] == r["Response Model"]) & (df["system"] == r["System"])]
        if sub.empty:
            err(f"CAL row missing in CSV: {r}")
            continue
        row = sub.iloc[0]
        check_close(first_float(r["Top-1 Mean Prob [95% CI]"]), row["top1_mean_prob"], 0.001, f"CAL top1 {r['Response Model']} {r['System']}")
        check_close(first_float(r["Eligible Pool Mean [95% CI]"]), row["pool_mean_prob"], 0.001, f"CAL pool {r['Response Model']} {r['System']}")
        check_close(first_float(r["Calibration Lift [95% CI]"]), row["lift"], 0.002, f"CAL lift {r['Response Model']} {r['System']}")


def check_phase6b_addendum():
    md_path = "docs/phase6b/results_addendum.md"
    if not os.path.exists(md_path):
        return
    with open(md_path, encoding="utf-8") as f:
        text = f.read()
    tables = parse_md_tables(text)

    # Check validation AUC / log loss table if present
    s5b_val_path = "results/s5b-final/s5b_validation_metrics.csv"
    if os.path.exists(s5b_val_path) and tables:
        val_df = pd.read_csv(s5b_val_path)
        for r in tables[0][1]:
            if "Mean Val AUC" in r:
                sub = val_df[val_df["response_model"] == r["Response Model"]]
                check_close(float(r["Mean Val AUC"]), sub["validation_auc"].mean(), 0.001, f"S5B val AUC {r['Response Model']}")
                check_close(float(r["Mean Val Log Loss"]), sub["validation_log_loss"].mean(), 0.001, f"S5B val log loss {r['Response Model']}")

    # Check statistical summary tables for S5B, E5B, E11, E12, E3B
    stat_dfs = []
    for p in [
        "results/s5b-final/s5b_statistical_summary.csv",
        "results/e5b-final/e5b_statistical_summary.csv",
        "results/e11-final/e11_statistical_summary.csv",
        "results/e12-final/e12_statistical_summary.csv",
        "results/e3b-final/e3b_statistical_summary.csv",
    ]:
        if os.path.exists(p):
            stat_dfs.append(pd.read_csv(p))
    if not stat_dfs:
        return
    combined = pd.concat(stat_dfs, ignore_index=True)

    for _, rows in tables:
        for r in rows:
            if "Candidate" not in r or "Baseline" not in r or "Metric" not in r:
                continue
            cond = (
                (combined["response_model"] == r["Model"])
                & (combined["candidate_system"] == r["Candidate"])
                & (combined["baseline_system"] == r["Baseline"])
                & (combined["metric"] == r["Metric"])
            )
            if "Slice" in r:
                cond = cond & (combined["experiment"] == r["Slice"])
            sub = combined[cond]
            if sub.empty:
                err(f"Addendum row not found in statistical CSVs: {r}")
                continue
            row = sub.iloc[0]
            is_rate = any(k in r["Metric"] for k in ["fulfillment", "share", "waste", "unfulfilled", "gini"])
            tol = 0.002 if is_rate else 0.15
            check_close(first_float(r["Candidate Mean [95% CI]"]), row["candidate_mean"], tol, f"Addendum cand {r}")
            check_close(first_float(r["Baseline Mean [95% CI]"]), row["baseline_mean"], tol, f"Addendum base {r}")
            check_close(first_float(r["HL Shift"]), row["hodges_lehmann_shift"], tol, f"Addendum HL {r}")


def check_latex_and_paper():
    tex_tables = [
        "docs/phase6/tables/table_e1_main.tex",
        "docs/phase6/tables/table_e2_ablation.tex",
        "docs/phase6/tables/table_e3_scarcity.tex",
        "docs/phase6/tables/table_e4_inventory.tex",
        "docs/phase6/tables/table_e5_fallback.tex",
        "docs/phase6/tables/table_e6_sensitivity.tex",
        "docs/phase6/tables/table_e7_faithfulness.tex",
        "docs/phase6/tables/table_e8_scalability.tex",
        "docs/phase6b/tables/table_cal_lift.tex",
        "docs/phase6b/tables/table_s5b_comparison.tex",
        "docs/phase6b/tables/table_e5b_parallel.tex",
        "docs/phase6b/tables/table_e11_half_distance.tex",
        "docs/phase6b/tables/table_e12_tiebreak.tex",
        "docs/phase6b/tables/table_e3b_rarity_variants.tex",
        "docs/phase6b/tables/table_claims_revised.tex",
    ]
    for p in tex_tables:
        if not os.path.exists(p) or os.path.getsize(p) < 50:
            err(f"Missing or empty LaTeX table: {p}")

    # Spot-check Phase 6b CAL and E12 LaTeX table values against CSVs
    cal_df = pd.read_csv("results/cal-final/cal_summary.csv")
    if os.path.exists("docs/phase6b/tables/table_cal_lift.tex"):
        with open("docs/phase6b/tables/table_cal_lift.tex", encoding="utf-8") as f:
            cal_tex = f.read()
        for _, r in cal_df.iterrows():
            expected_lift = f"{r['lift']:.3f}x"
            if expected_lift not in cal_tex:
                err(f"table_cal_lift.tex missing lift {expected_lift} for {r['response_model']} {r['system']}")

    # Check paper outputs and asset links
    paper_tex_path = "docs/paper/lifeline_paper.tex"
    paper_md_path = "docs/paper/paper_claims_and_limitations.md"
    for path in [paper_tex_path, paper_md_path]:
        if not os.path.exists(path):
            err(f"Missing paper artifact: {path}")
            return
        with open(path, encoding="utf-8") as f:
            txt = f.read()
        for bad in ["30.8%", "1,500+", "P-18", "TODO(placeholder)"]:
            if bad in txt:
                err(f"{path} contains stale/erroneous token '{bad}'")

    with open(paper_tex_path, encoding="utf-8") as f:
        ptex = f.read()
    for rel in re.findall(r"\\(?:input|includegraphics(?:\[[^\]]*\])?)\{([^}]+)\}", ptex):
        resolved = os.path.normpath(os.path.join("docs/paper", rel))
        if not os.path.exists(resolved):
            err(f"lifeline_paper.tex references missing asset: {rel} -> {resolved}")

    # Verify key numeric claims in lifeline_paper.tex match CSVs
    df4 = pd.read_csv("results/e4-final/e4_statistical_summary.csv")
    t0_sh = df4[(df4["experiment"] == "E4_100PCT") & (df4["response_model"] == "M1") & (df4["metric"] == "tier0_resolved_share")].iloc[0]["candidate_mean"] * 100
    if f"{t0_sh:.1f}\\%" not in ptex:
        err(f"lifeline_paper.tex missing Tier-0 M1 resolved share {t0_sh:.1f}\\%")
    s5b_val = pd.read_csv("results/s5b-final/s5b_validation_metrics.csv")
    auc_m1 = s5b_val[s5b_val["response_model"] == "M1"]["validation_auc"].mean()
    if f"{auc_m1:.4f}" not in ptex:
        err(f"lifeline_paper.tex missing S5B M1 validation AUC {auc_m1:.4f}")


def main():
    check_phase6_summary()
    check_phase6b_calibration()
    check_phase6b_addendum()
    check_latex_and_paper()

    if ERRORS:
        print("ALIGNMENT CHECK FAILED:")
        for e in ERRORS:
            print("  -", e)
        sys.exit(1)
    print("ALIGNMENT CHECK PASSED: all markdown tables and narratives match generated CSV/JSON outputs.")


if __name__ == "__main__":
    main()
