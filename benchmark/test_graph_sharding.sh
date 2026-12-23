#!/usr/bin/env bash
# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

set -euo pipefail

source "$(dirname "$0")/run_startup_benchmarks.sh"

# The generator replaces the entire project in its working directory.
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"
RESULTS_DIR="$work/results"
MODES=metro
MODULE_COUNT=20

# Keep the metadata probe offline.
adb() { return 1; }

# Check the DSL written for a small graph and the metadata used by both HTML reports.
check_sharding() {
    local requested="$1" effective="$2" label="$3"
    shift 3
    local args
    args=$(get_generator_args metro "$@")
    kotlin "$SCRIPT_DIR/generate-projects.main.kts" $args --count "$MODULE_COUNT" > generator.log

    grep -Fx "Graph sharding: $label" generator.log
    grep -Fx "  enableGraphSharding.set($effective)" app/component/build.gradle.kts
    if [ "${1:-}" = "--multiplatform" ]; then
        grep -Fq 'alias(libs.plugins.kotlin.multiplatform)' app/component/build.gradle.kts
    fi

    build_benchmark_metadata_json jvm | jq -e \
        --arg requested "$requested" --argjson effective "$effective" \
        '.options.graphSharding == {requested: $requested, effective: $effective}' >/dev/null
}

check_sharding default true enabled
ENABLE_GRAPH_SHARDING=false check_sharding false false disabled
ENABLE_GRAPH_SHARDING=true check_sharding true true enabled
ENABLE_GRAPH_SHARDING=false check_sharding false false disabled --multiplatform
