#!/usr/bin/env python3
"""Usage: compare.py BASE_DIR HEAD_DIR THRESHOLDS_JSON

Compares jvm.json reports of kotlinx-benchmark (lower is better):
time per operation and allocated bytes per operation (gc.alloc.rate.norm).
Fails if any case became worse than its allowed percentage.
"""
import glob
import json
import os
import sys

ALLOC_KEY = "gc.alloc.rate.norm"


def load(root):
    files = sorted(glob.glob(os.path.join(root, "**", "jvm.json"), recursive=True))
    if not files:
        sys.exit(f"no jvm.json report in {root}")
    time, alloc = {}, {}
    for entry in json.load(open(files[-1])):
        name = ".".join(entry["benchmark"].split(".")[-2:])
        time[name] = entry["primaryMetric"]["score"]
        for key, metric in entry.get("secondaryMetrics", {}).items():
            if key.endswith(ALLOC_KEY):
                alloc[name] = metric["score"]
    return time, alloc


def compare(title, base, head, limit_of):
    failed = False
    print(f"\n{title}")
    print(f"{'case':50} {'base':>12} {'head':>12} {'diff':>8} {'limit':>6}")
    for name, new in sorted(head.items()):
        old = base.get(name)
        if old is None:
            print(f"{name:50} {'-':>12} {new:12.4f} {'new':>8}")
            continue
        diff = (new - old) / old * 100 if old else 0.0
        limit = limit_of(name)
        bad = diff > limit
        failed |= bad
        print(f"{name:50} {old:12.4f} {new:12.4f} {diff:+7.1f}% {limit:5}% {'FAIL' if bad else ''}")
    for name in sorted(set(base) - set(head)):
        print(f"{name:50} removed")
    return failed


base_time, base_alloc = load(sys.argv[1])
head_time, head_alloc = load(sys.argv[2])
limits = json.load(open(sys.argv[3]))
alloc_limits = limits.get("alloc", {"default": 10})

failed = compare("Time per op", base_time, head_time,
                 lambda n: limits.get(n, limits["default"]))
failed |= compare("Allocated bytes per op", base_alloc, head_alloc,
                  lambda n: alloc_limits.get(n, alloc_limits["default"]))
sys.exit(1 if failed else 0)
