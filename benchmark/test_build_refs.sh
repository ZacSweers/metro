#!/usr/bin/env bash
# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

set -euo pipefail

source "$(dirname "$0")/run_benchmarks.sh"
# macOS can ignore TMPDIR unless the template includes it.
RESULTS_DIR=$(mktemp -d "${TMPDIR:-/tmp}/build-refs.XXXXXXXX")
trap 'rm -rf "$RESULTS_DIR"' EXIT

# Use real checkouts even when CI fetches just one commit.
git init -q -b z/candidate "$RESULTS_DIR/repo"
cd "$RESULTS_DIR/repo"
git config user.name "Build benchmark"
git config user.email "build@example.invalid"
git config commit.gpgsign false
echo 4000 > fixture-ms
git add fixture-ms
git commit -q -m baseline
baseline=$(git rev-parse HEAD)
echo 5000 > fixture-ms
git commit -qam candidate
candidate=$(git rev-parse HEAD)

# Only the checked-out project determines the synthetic Gradle Profiler scores.
generate_projects() { :; }
verify_and_capture_workload_manifest() { :; }
collect_build_metadata() { :; }
load_report_workload_metadata() { :; }
generate_html_report() { :; }
run_scenarios() {
    local dir="$RESULTS_DIR/${1}_$TIMESTAMP/abi_change"
    local ms i
    ms=$(cat fixture-ms)
    mkdir -p "$dir"

    for ((i = 1; i <= BENCHMARK_INCREMENTAL_WARMUP_COUNT; i++)); do
        echo "warm-up build #$i,$ms,1000"
    done > "$dir/benchmark.csv"

    for ((i = 1; i <= BENCHMARK_MEASURED_SAMPLE_COUNT; i++)); do
        echo "measured build #$i,$ms,1000"
    done >> "$dir/benchmark.csv"
}

COMPARE_REF1=HEAD~1
COMPARE_MODES=metro,koin
SCENARIOS_FILTER=abi_change
for COMPARE_REF2 in HEAD 1.0.0; do
    TIMESTAMP="$COMPARE_REF2"
    dir="$RESULTS_DIR/$TIMESTAMP"
    RERUN_NON_METRO=false
    if [ "$COMPARE_REF2" = 1.0.0 ]; then
        RERUN_NON_METRO=true
    fi

    # Run each comparison in a subshell so its exit trap restores the checkout.
    (run_compare) >/dev/null
    test "$(git branch --show-current)" = z/candidate
    test "$(cat "$dir/HEAD_1/commit.txt")" = "$baseline"
    test "$(cat "$dir/$COMPARE_REF2/commit.txt")" = "$candidate"
    grep -Fx "# Benchmark Comparison: HEAD_1 vs $COMPARE_REF2" "$dir/comparison-summary.md"
    grep -Fx '| Metro | 4.0s (gc: 1.00s) | baseline | 5.0s (gc: 1.00s) | baseline | +25.00% |' "$dir/comparison-summary.md"
done

grep -Fx '**Modes benchmarked on ref2:** metro' "$RESULTS_DIR/HEAD/comparison-summary.md"
grep -Fx '**Modes benchmarked on ref2:** metro,koin' "$RESULTS_DIR/1.0.0/comparison-summary.md"
grep -Fx 'Metro version: 1.0.0' "$RESULTS_DIR/1.0.0/1.0.0/version-info.txt"
