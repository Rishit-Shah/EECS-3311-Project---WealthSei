#!/usr/bin/env python3
"""Copy the shareable evidence of one finished KUMA Case into stage3/evidence/case-NN/.

Usage: python3 stage3/export_case.py <NN> <run_id_or_prefix> [results_dir]

Copies the Judge report (run_<id>.json) and the generated Case (run_<id>-case.json), and writes answers.json with only
the agent's answers, the step status and the capture summary of each step. The hidden .kuma/ folder is never copied:
it can hold request settings. Anything that looks like a key is replaced by <redacted>.
"""
import glob
import json
import os
import re
import shutil
import sys

SECRET = re.compile(r"(sk-[\w-]{8,}|dfx_[\w-]{8,}|Bearer\s+\S+)")


def clean(text):
    return SECRET.sub("<redacted>", text) if isinstance(text, str) else text


def main():
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    number, prefix = sys.argv[1].zfill(2), sys.argv[2]
    results = os.path.expanduser(sys.argv[3] if len(sys.argv) > 3 else "~/kuma-course/course-demo/results")
    prefix = prefix if prefix.startswith("run_") else "run_" + prefix
    reports = [p for p in glob.glob(os.path.join(results, prefix + "*.json")) if not p.endswith("-case.json")
               and not os.path.basename(p).startswith("resume-")]
    if len(reports) != 1:
        sys.exit(f"Expected exactly one report for {prefix}, found {len(reports)}: {reports}")
    report = reports[0]
    run_id = os.path.basename(report)[:-len(".json")]
    case = os.path.join(results, run_id + "-case.json")
    if not os.path.exists(case):
        sys.exit("Missing " + case)
    here = os.path.dirname(os.path.abspath(__file__))
    if number.upper().startswith("R"):
        out = os.path.join(here, "retest", "official-" + number.upper())
    else:
        out = os.path.join(here, "evidence", "case-" + number)
    os.makedirs(out, exist_ok=True)
    shutil.copy(report, out)
    shutil.copy(case, out)
    answers = []
    for step in sorted(glob.glob(os.path.join(results, ".kuma", "runs", run_id, "submissions", "*.json"))):
        d = json.load(open(step, encoding="utf-8"))
        trace = (d.get("extensions") or {}).get("trace_capture_summary") or {}
        answers.append({
            "input_id": d.get("input_id"),
            "status": d.get("status"),
            "output": clean(d.get("output")),
            "error": clean(d.get("error")),
            "observed_spans": trace.get("observed_spans"),
            "sensitive_detected": (d.get("extensions") or {}).get("sensitive_detected"),
        })
    with open(os.path.join(out, "answers.json"), "w", encoding="utf-8") as f:
        json.dump({"run_id": run_id, "steps": answers}, f, indent=2)
        f.write("\n")
    print("Wrote", out)
    for name in sorted(os.listdir(out)):
        print("  ", name)


if __name__ == "__main__":
    main()
