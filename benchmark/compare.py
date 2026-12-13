#!/usr/bin/env python3
"""Usage: compare.py BASE_DIR HEAD_DIR THRESHOLDS_JSON

Compares jvm.json reports of kotlinx-benchmark (lower score is better).
Fails if any case became slower than its allowed percentage.
"""
import glob
import json
import os
import sys


def load(root):
    files = sorted(glob.glob(os.path.join(root, "**", "jvm.json"), recursive=True))
    if not files:
        sys.exit(f"no jvm.json report in {root}")
    result = {}
    for entry in json.load(open(files[-1])):
        name = ".".join(entry["benchmark"].split(".")[-2:])
        result[name] = entry["primaryMetric"]["score"]
    return result


base, head = load(sys.argv[1]), load(sys.argv[2])
limits = json.load(open(sys.argv[3]))
failed = False
print(f"{'case':50} {'base':>10} {'head':>10} {'diff':>8} {'limit':>6}")
for name, new in sorted(head.items()):
    old = base.get(name)
    if old is None:
        print(f"{name:50} {'-':>10} {new:10.4f} {'new':>8}")
        continue
    diff = (new - old) / old * 100
    limit = limits.get(name, limits["default"])
    bad = diff > limit
    failed |= bad
    print(f"{name:50} {old:10.4f} {new:10.4f} {diff:+7.1f}% {limit:5}% {'FAIL' if bad else ''}")
for name in sorted(set(base) - set(head)):
    print(f"{name:50} removed")
sys.exit(1 if failed else 0)
