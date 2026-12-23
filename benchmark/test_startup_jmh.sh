#!/usr/bin/env bash
# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

set -euo pipefail

# Creation improves by 50% while the historical combined workload regresses by 25%.
write_jmh_fixture() {
    local file="$1" ref="$2" order="$3"
    jq -n --arg ref "$ref" --arg order "$order" '
        def row(name; score; bytes): {
            benchmark: ("StartupBenchmark." + name),
            primaryMetric: {score: score, scoreUnit: "ms/op"},
            secondaryMetrics: {"gc.alloc.rate.norm": {score: bytes, scoreUnit: "B/op"}}
        };
        if $ref == "baseline" then
            [row("graphCreation"; 1; 10), row("graphCreationAndInitialization"; 4; 40)]
        else
            [row("graphCreation"; 0.5; 5), row("graphCreationAndInitialization"; 5; 50)]
        end
        | if $order == "combined-first" then reverse else . end
    ' > "$file"
}

if [[ "${BASH_SOURCE[0]}" != "$0" ]]; then
    return
fi

source "$(dirname "$0")/run_startup_benchmarks.sh"

# Keep device and host probes out of these synthetic reports.
build_benchmark_metadata_json() { echo '{}'; }

# macOS can ignore TMPDIR unless the template includes it.
RESULTS_DIR=$(mktemp -d "${TMPDIR:-/tmp}/startup-jmh.XXXXXXXX")
trap 'rm -rf "$RESULTS_DIR"' EXIT
MODES=metro
root="$RESULTS_DIR/$TIMESTAMP"

for target in jvm jvm-r8; do
    base="$root/baseline/${target}_metro"
    next="$root/candidate/${target}_metro"
    mkdir -p "$base" "$next"

    for base_order in combined-first creation-first; do
        write_jmh_fixture "$base/results.json" baseline "$base_order"
        validate_jmh_result_file "$base/results.json" baseline
        for next_order in combined-first creation-first; do
            write_jmh_fixture "$next/results.json" candidate "$next_order"
            validate_jmh_result_file "$next/results.json" candidate
            generate_comparison_summary baseline candidate "$target" > /dev/null
            grep -Fx '| Metro | 4 ms | baseline | 5 ms | baseline | +25.00% |' "$root/comparison-summary.md"
            build_startup_benchmark_json baseline candidate metro "$target" |
                jq -e --arg key "${target//-/_}" '
                    .benchmarks[] | select(.key == $key) | .results[]
                    | .key == "metro" and .ref1 == 4 and .ref2 == 5
                ' > /dev/null
        done
    done
done

# Call the real helpers in a conditional so a masked failure can't pass via set -e.
expect_failure() {
    if "$@" > /dev/null 2>&1; then
        echo "Unexpected success: $*" >&2
        exit 1
    fi
}

for target in jvm jvm-r8; do
    next="$root/candidate/${target}_metro"
    file="$next/results.json"
    ln -s "$next" "$root/${target}_metro"

    # Supply the binary artifacts required by completeness checks.
    if [ "$target" = jvm ]; then
        echo '{"fields":0,"methods":0,"shards":0,"total_size_bytes":0}' > "$next/class-metrics.json"
        echo '{}' > "$next/jar-unminified-metrics.json"
        echo jar > "$next/component-unminified.jar"
    else
        echo '{"size_bytes":0}' > "$next/jar-metrics.json"
        echo jar > "$next/minified-jar.jar"
    fi

    # A single historical row is sufficient. Other modes may be absent.
    write_jmh_fixture "$file" candidate combined-first
    jq '[.[0]]' "$file" > "$root/single.json"
    cp "$root/single.json" "$file"
    validate_result_completeness "$root" "$target" metro
    generate_single_summary candidate "$target" > /dev/null
    grep -Fx '| Metro | 5 | baseline |' "$root/single-summary.md"
    build_startup_benchmark_json candidate "" metro,dagger-ksp "$target" |
        jq -e '.benchmarks[0].results | map(select(.ref1 != null)) | map(.ref1) == [5]' > /dev/null

    for invalid in '[]' '.[0].benchmark = "othergraphCreationAndInitialization"' \
        '. + .' '. + (.[0].primaryMetric.score = null)' \
        '.[0].primaryMetric.scoreUnit = "ns/op"' '.[0].primaryMetric.score = "5"'; do
        jq "$invalid" "$root/single.json" > "$file"
        expect_failure validate_jmh_result_file "$file" "$invalid"
    done

    echo '[{"benchmark":"StartupBenchmark.graphCreationAndInitialization","primaryMetric":{"score":NaN,"scoreUnit":"ms/op"}}]' > "$file"
    expect_failure validate_jmh_result_file "$file" NaN

    # A stale text log must never override a present, invalid JSON file.
    echo 'StartupBenchmark.graphCreationAndInitialization avgt 10 7 ± 0.1 ms/op' > "$next/jmh-output.txt"
    expect_failure validate_result_completeness "$root" "$target" metro
    expect_failure generate_comparison_summary baseline candidate "$target"
    expect_failure generate_comparison_summary candidate baseline "$target"
    expect_failure generate_single_summary candidate "$target"
    expect_failure build_startup_benchmark_json baseline candidate metro "$target"
    expect_failure generate_summary "$target"
    expect_failure generate_html_report baseline candidate metro "$target"
    expect_failure generate_non_ref_html_report "$target"

    # Only historical reports may fall back to text. Binary runs need no timing.
    rm "$file"
    expect_failure validate_result_completeness "$root" "$target" metro
    main summary --benchmark "$target" --modes metro > /dev/null
    grep -Fx '| Metro | 7.00 | baseline |' "$root/summary.md"
    mv "$next/jmh-output.txt" "$next/results.txt"
    build_non_ref_benchmark_json "$target" | jq -e '.benchmarks[0].results[0].value == 7' > /dev/null
    rm "$next/results.txt"
    BINARY_METRICS_ONLY=true validate_result_completeness "$root" "$target" metro
done

# Exercise real checkouts even when CI fetches just one commit.
git init -q -b z/candidate "$RESULTS_DIR/repo"
cd "$RESULTS_DIR/repo"
git config user.name "Startup benchmark"
git config user.email "startup@example.invalid"
git commit -q --allow-empty -m baseline
git commit -q --allow-empty -m candidate

# Use the checked-out commit to choose the synthetic score.
setup_for_mode() { :; }
run_jvm_benchmark_only() {
    local dir="$RESULTS_DIR/$TIMESTAMP/jvm_metro"
    mkdir -p "$dir"
    echo '{"fields":0,"methods":0,"shards":0,"total_size_bytes":0}' > "$dir/class-metrics.json"
    write_jmh_fixture "$dir/results.json" "$(git log -1 --format=%s)" creation-first
}

# Each command has its own EXIT trap to restore the original checkout.
for ref in HEAD 1.0.0; do
    (main compare --ref1 HEAD~1 --ref2 "$ref" --benchmark jvm --modes metro --timestamp "$ref") >/dev/null
    grep -Fx '| Metro | 4 ms | baseline | 5 ms | baseline | +25.00% |' "$RESULTS_DIR/$ref/comparison-summary.md"
    [ "$(git branch --show-current)" = z/candidate ]
done
