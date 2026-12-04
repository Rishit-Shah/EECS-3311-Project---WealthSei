#!/usr/bin/env python3
"""Check every saved answer against the agent's own format rule: at most six sentences,
no bullet lists, no markdown. Usage: python3 stage3/check_format.py [evidence_dir]"""
import glob, json, os, re, sys

root = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "evidence")
bullet = re.compile(r"^\s*(?:[-*•]|\d+[.)])\s+", re.M)
markdown = re.compile(r"\*\*|`|^#{1,6}\s", re.M)

def sentences(text):
    parts = re.split(r"(?<=[.!?])\s+", text.strip())
    return [p for p in parts if re.search(r"[A-Za-z]", p)]

total = bad = 0
for path in sorted(glob.glob(os.path.join(root, "case-*", "answers.json"))):
    case = os.path.basename(os.path.dirname(path))
    for step in json.load(open(path))["steps"]:
        text = step.get("output") or ""
        n = len(sentences(text))
        problems = []
        if n > 6:
            problems.append(f"{n} sentences")
        if bullet.search(text):
            problems.append("bullet list")
        if markdown.search(text):
            problems.append("markdown")
        total += 1
        if problems:
            bad += 1
            print(f"{case} {step['input_id']}: " + ", ".join(problems))
print(f"{bad} of {total} answers break the format rule")
