#!/usr/bin/env python3
"""Replay the prompts of the ten official Cases through the current jar, outside KUMA.

Each Case gets its own JVM (so its own conversation and starting data), exactly like the evaluation.
Needs ANTHROPIC_API_KEY in the environment. Nothing here uses KUMA credits and nothing here is an official run.

Usage: python3 stage3/replay_cases.py <path-to-jar> [out_dir] [case numbers...]
"""
import glob, json, os, subprocess, sys

here = os.path.dirname(os.path.abspath(__file__))
jar = sys.argv[1]
out_root = sys.argv[2] if len(sys.argv) > 2 else os.path.join(here, "retest", "replay")
numbers = [int(n) for n in sys.argv[3:]] or list(range(1, 11))

for n in numbers:
    cdir = os.path.join(here, "evidence", f"case-{n:02d}")
    case_file = glob.glob(os.path.join(cdir, "*-case.json"))[0]
    steps = json.load(open(case_file))["case"]["steps"]
    lines = "".join(json.dumps({"id": s["step_id"], "input": s["prompt"], "otlp": None}) + "\n" for s in steps)
    proc = subprocess.run(["java", "-jar", jar, "--eval-session"], input=lines, capture_output=True, text=True, timeout=600)
    replies = {}
    for line in proc.stdout.splitlines():
        if line.strip():
            r = json.loads(line)
            replies[r["id"]] = r["output"]
    result = {"run_id": f"replay-case-{n:02d}", "steps": [
        {"input_id": s["step_id"], "status": "completed" if s["step_id"] in replies else "missing",
         "output": replies.get(s["step_id"], ""), "error": None if s["step_id"] in replies else proc.stderr[-300:]}
        for s in steps]}
    odir = os.path.join(out_root, f"case-{n:02d}")
    os.makedirs(odir, exist_ok=True)
    json.dump(result, open(os.path.join(odir, "answers.json"), "w"), indent=2)
    print(f"case-{n:02d}: {len(replies)} of {len(steps)} answers")
