#!/usr/bin/env bash
# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

# Exercise CI's startup comparison without running a benchmark.
set -euo pipefail

cd "$(dirname "$0")"
source ./test_startup_jmh.sh

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

# CI keeps both readers outside the checkout while it switches refs.
cp select_startup_jmh.jq compare_startup_jmh.py "$work/"
cd "$work"

# The raw file keeps all workloads. Only the combined row goes to the chart.
check_chart() {
    local label="$1" raw="$2"
    local dir="artifacts/benchmark-$label"
    cmp "$raw" "$dir/results.json"
    jq -e --arg label "$label" --slurpfile raw "$raw" '
        . == [$raw[0][] | select(.benchmark | endswith(".graphCreationAndInitialization")) | .benchmark = $label]
    ' "$dir/$label.json" >/dev/null
}

for platform in jvm jvm-r8; do
    for before in combined-first creation-first; do
        for after in combined-first creation-first; do
            case_dir="$platform-$before-$after"
            mkdir -p "$case_dir"/{baseline,current}/"${platform}_metro"
            cd "$case_dir"
            base="baseline/${platform}_metro/results.json"
            current="current/${platform}_metro/results.json"
            write_jmh_fixture "$base" baseline "$before"
            write_jmh_fixture "$current" candidate "$after"

            python3 ../compare_startup_jmh.py baseline current artifacts > outputs
            grep -Fqx 'baseline_score=4' outputs
            grep -Fqx 'current_score=5' outputs
            grep -Fqx 'delta_pct=25.00' outputs
            grep -Fqx 'is_regression=true' outputs
            grep -Fqx 'baseline_alloc_kb=0.04' outputs
            grep -Fqx 'current_alloc_kb=0.05' outputs
            grep -Fqx 'alloc_delta=25.00%' outputs
            check_chart baseline "$base"
            check_chart current "$current"
            cd ..
        done
    done
done

# Missing profiler data differs from zero. Exactly 5% is within the timing limit.
mkdir baseline current
write_jmh_fixture rows.json baseline combined-first
jq '[.[0] | del(.secondaryMetrics)]' rows.json > baseline/results.json
jq '[.[0] | .primaryMetric.score = 4.2 |
    .secondaryMetrics = {"·gc.alloc.rate.norm": {"score": 0, "scoreUnit": "B/op"}}]' rows.json > current/results.json
python3 compare_startup_jmh.py baseline current artifacts > outputs
grep -Fqx 'baseline_alloc_kb=N/A' outputs
grep -Fqx 'current_alloc_kb=0.00' outputs
grep -Fqx 'alloc_delta=N/A' outputs
grep -Fqx 'delta_pct=5.00' outputs
grep -Fqx 'is_regression=false' outputs

# A second matching row must fail even if its score is invalid.
jq '[.[0], (.[0] | .primaryMetric.score = "bad")]' rows.json > current/results.json
if python3 compare_startup_jmh.py baseline current invalid >/dev/null 2>&1; then
    echo "Expected a duplicate combined result to fail" >&2
    exit 1
fi

echo "Startup CI comparison tests passed"
