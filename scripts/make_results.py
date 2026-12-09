#!/usr/bin/env python3
"""
Master reproduction script for LifeLine / RaktSetu Research Artifacts.
Regenerates Phase 6 and Phase 6b markdown summaries, LaTeX tables, and PDF figures
strictly from raw experiment outputs in results/, then runs check_alignment.py.
"""

import sys
import subprocess


def run_step(desc, cmd):
    print("\n========================================================")
    print(f"--> {desc}")
    print("========================================================")
    res = subprocess.run(cmd, shell=True)
    if res.returncode != 0:
        print(f"ERROR: Step failed with return code {res.returncode}")
        sys.exit(res.returncode)


def main():
    print("LifeLine Research Artifacts Reproduction Pipeline")
    print("Operating on validated raw outputs in results/ ...")

    run_step("Generating Consolidated Phase 6 Results Summary", "python scripts/analyze_results.py")
    run_step("Generating LaTeX Tables", "python scripts/generate_latex_tables.py")
    run_step("Generating Publication-Quality PDF Figures", "python scripts/generate_pdf_figures.py")
    run_step("Generating Phase 6b Calibration & Addendum Reports", "python scripts/generate_phase6b_reports.py")
    run_step("Generating IEEE Paper Draft & Claims/Limitations Summary", "python scripts/generate_paper.py")
    run_step("Checking Markdown / LaTeX / CSV Alignment", "python scripts/check_alignment.py")

    print("\n========================================================")
    print("SUCCESS: All research artifacts regenerated and alignment-verified!")
    print("========================================================\n")


if __name__ == "__main__":
    main()
