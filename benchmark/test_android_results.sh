#!/usr/bin/env bash
# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

set -euo pipefail

# Exercise Android result discovery and reporting without a device.
source "$(dirname "$0")/run_startup_benchmarks.sh"

RESULTS_DIR=$(mktemp -d)
trap 'rm -rf "$RESULTS_DIR"' EXIT
MODES=metro
base="$RESULTS_DIR/$TIMESTAMP"

# The report's environment probes include adb.
build_benchmark_metadata_json() { echo '{}'; }

# Make the file order predictable across filesystems.
find() { command find "$@" | LC_ALL=C sort; }

# Keep Android's additional output layout, including the per-device directories.
write_micro_results() {
    local dir="$1/android_metro"
    local name="${2:-graphCreationAndInitialization}" ns="${3:-2000000}"
    mkdir -p "$dir/microbenchmark/Pixel 8"
    echo '{"size_bytes":100}' > "$dir/apk-metrics.json"
    echo apk > "$dir/app-release.apk"
    printf '{"benchmarks":[{"name":"%s","metrics":{"timeNs":{"median":%s}}}]}\n' "$name" "$ns" \
        > "$dir/microbenchmark/Pixel 8/app-benchmarkData.json"
}

# A macro result must never be inferred from the micro result.
write_micro_results "$base"
validate_result_completeness "$base" android metro
build_non_ref_benchmark_json android | jq -e '
    [.benchmarks[].key] == ["android_micro"] and .benchmarks[0].results[0].value == 2
' >/dev/null

INCLUDE_MACROBENCHMARK=true
if validate_result_completeness "$base" android metro >/dev/null; then
    echo "Expected missing macrobenchmark results to fail validation" >&2
    exit 1
fi

# The macrobenchmark can contain multiple test rows for one device.
write_macro_results() {
    mkdir -p "$1"
    printf '{"benchmarks":[%s]}\n' "$2" > "$1/app-benchmarkData.json"
}

# Sort the startup file before the microbenchmark directory on one ref and after it on the other.
startup='{"name":"startup","metrics":{"timeToInitialDisplayMs":{"median":120}}}'
write_micro_results "$base/first"
write_macro_results "$base/first/android_metro/a" "$startup"
validate_result_completeness "$base/first" android metro

dir="$base/last/android_metro"
write_micro_results "$base/last"
write_macro_results "$dir/z" "$startup"
validate_result_completeness "$base/last" android metro

generate_single_summary last android >/dev/null
grep -Fx '| Metro | 120 | baseline |' "$base/single-summary.md"
grep -Fx '| Metro | 2 | baseline |' "$base/single-summary.md"

build_startup_benchmark_json first last metro android | jq -e '
    .benchmarks | map({key, value: [.results[0].ref1, .results[0].ref2]}) | from_entries
    == {android_macro: [120, 120], android_micro: [2, 2]}
' >/dev/null

# Regenerating a comparison must detect startup results on either ref.
INCLUDE_MACROBENCHMARK=false
build_startup_benchmark_json . last metro android | jq -e '
    .benchmarks[] | select(.key == "android_macro") | .results[0] | .ref1 == null and .ref2 == 120
' >/dev/null
INCLUDE_MACROBENCHMARK=true

# Suppressed AndroidX warnings prefix the test name. Keep zero as a valid number.
write_micro_results "$base" DEBUGGABLE_graphCreationAndInitialization 0
[ "$(extract_android_micro_score "$base/android_metro")" = 0 ]

# A duplicate must fail validation and reporting, even when the values agree.
expect_ambiguous_results() {
    if validate_result_completeness "$base/last" android metro >/dev/null 2>&1 ||
        build_startup_benchmark_json first last metro android >/dev/null 2>&1; then
        echo "Accepted ambiguous Android results for $1" >&2
        exit 1
    fi
}

write_macro_results "$dir/z" "$startup,$startup"
expect_ambiguous_results "duplicate startup rows"

partial='{"name":"startupPartial","metrics":{"timeToInitialDisplayMs":{"median":80}}}'
full='{"name":"startupFull","metrics":{"timeToInitialDisplayMs":{"median":50}}}'
write_macro_results "$dir/z" "$partial,$full"
expect_ambiguous_results "no selected compilation mode"
[ "$(extract_android_macro_score_for_ref last metro startupPartial)" = 80 ]

write_macro_results "$dir/z" "$startup"
write_macro_results "$dir/other" "$startup"
expect_ambiguous_results "multiple startup devices"

mv "$dir/other" "$base/unused"
cp -R "$dir/microbenchmark/Pixel 8" "$dir/microbenchmark/Pixel 9"
expect_ambiguous_results "multiple microbenchmark devices"
