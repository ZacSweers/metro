#!/usr/bin/env bash
# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

# Exercise the runner's host selection with a recording wrapper and no Gradle build.
set -euo pipefail
source "$(dirname "$0")/run_startup_benchmarks.sh"

RESULTS_DIR=$(mktemp -d "$PWD/.native-target.XXXXXXXX")
trap 'rm -rf "$RESULTS_DIR"' EXIT
cd "$RESULTS_DIR"
cat > gradlew <<'WRAPPER'
#!/bin/bash
printf '%s\n' "$@"
WRAPPER
chmod +x gradlew

# These are the two uname queries used for native target selection.
arch=arm64
uname() {
    if [[ "${1:-}" == -m ]]; then
        echo "$arch"
    else
        echo Darwin
    fi
}

check_target() {
    local target=$1 task=$2 flag=${3:-} output
    run_multiplatform_benchmark_only "$target" > /dev/null
    output="$RESULTS_DIR/$TIMESTAMP/multiplatform-${target}_metro/benchmark-output.txt"
    grep -Fx ":startup-multiplatform:$task" "$output"
    if [[ -n "$flag" ]]; then
        grep -Fx -- "$flag" "$output"
    elif grep -q 'benchmark.native' "$output"; then
        return 1
    fi
}

check_target native macosArm64Benchmark -Pbenchmark.native.macos=true
check_target all benchmark -Pbenchmark.native.macos=true
check_target jvm jvmBenchmark

# The generated project only declares macosArm64.
arch=x86_64
check_target all benchmark
if run_multiplatform_benchmark_only native >/dev/null 2>&1; then
    echo "Expected an unsupported native target to fail" >&2
    exit 1
fi
