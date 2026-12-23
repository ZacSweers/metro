#!/usr/bin/env python3
# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

"""Compare the combined startup workload and prepare CI artifacts for each ref."""

import json
import math
import shutil
import subprocess
import sys
from pathlib import Path


def allocation_bytes(row: dict) -> float | None:
    """JMH omits allocation metrics when the GC profiler is off."""
    metrics = row.get("secondaryMetrics", {})
    metric = metrics.get("gc.alloc.rate.norm", metrics.get("·gc.alloc.rate.norm", {}))
    score = metric.get("score")
    if type(score) not in (int, float) or not math.isfinite(score):
        return None

    return score if metric.get("scoreUnit", "B/op") == "B/op" else None


def save_result(source: Path, destination: Path, label: str) -> tuple[float, float | None]:
    """Keep the raw file and give the chart one labeled copy of the selected row."""
    files = list(source.rglob("results.json"))
    if len(files) != 1:
        raise ValueError(f"Expected one {label} results.json in {source}, found {len(files)}")

    result = files[0]
    selector = Path(__file__).with_name("select_startup_jmh.jq")
    row = json.loads(subprocess.check_output(["jq", "-sec", "-f", selector, result]))

    artifact = destination / f"benchmark-{label}"
    artifact.mkdir(parents=True)
    shutil.copyfile(result, artifact / "results.json")
    chart = [dict(row, benchmark=label)]
    (artifact / f"{label}.json").write_text(json.dumps(chart))

    # The JVM runner writes binary metrics next to the JMH results.
    metrics = result.with_name("class-metrics.json")
    binary = {}
    if metrics.is_file():
        shutil.copyfile(metrics, artifact / metrics.name)
        binary = json.loads(metrics.read_text())

    print(f"{label}_fields={int(binary.get('fields', 0))}")
    print(f"{label}_methods={int(binary.get('methods', 0))}")
    print(f"{label}_size_kb={binary.get('total_size_bytes', 0) / 1024:.1f}")

    score = row["primaryMetric"]["score"]
    allocation = allocation_bytes(row)
    alloc_kb = "N/A" if allocation is None else f"{allocation / 1024:.2f}"
    print(f"{label}_score={score}")
    print(f"{label}_alloc_kb={alloc_kb}")
    return score, allocation


def compare(baseline: Path, current: Path, destination: Path) -> None:
    """Write the step outputs shared by the summary, PR comment and chart history."""
    before, before_alloc = save_result(baseline, destination, "baseline")
    after, after_alloc = save_result(current, destination, "current")
    if before == 0:
        raise ValueError("Cannot compare startup times against a zero baseline")

    delta = round((after - before) / before * 100, 2)
    print(f"delta_pct={delta:.2f}")
    print(f"is_regression={str(delta > 5).lower()}")

    # A percentage from a measured zero is undefined.
    alloc_delta = "N/A"
    if before_alloc not in (None, 0) and after_alloc is not None:
        alloc_delta = f"{(after_alloc - before_alloc) / before_alloc * 100:.2f}%"

    print(f"alloc_delta={alloc_delta}")


if __name__ == "__main__":
    compare(*map(Path, sys.argv[1:]))
