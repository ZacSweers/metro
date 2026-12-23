#!/usr/bin/env bash
# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

set -euo pipefail

# All compilation modes share a single device and result file.
source "$(dirname "$0")/run_startup_benchmarks.sh"

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
file="$dir/app-benchmarkData.json"
# Use different values for launch, creation and each read so swapped metrics fail the test.
jq -n '
    def run($name; $launch; $create; $first; $next; $jit):
        {name: $name, metrics: {
            timeToInitialDisplayMs: {median: $launch},
            graphCreationFirstMs: {median: $create},
            graphFirstResolutionFirstMs: {median: $first},
            graphNavigationFirstMs: {median: $next},
            artJitCount: {median: $jit}
        }};
    {benchmarks: [
        run("startupFull"; 70; 1; 3; 0.1; 0),
        run("startupNone"; 120; 4; 8; 0.5; 5),
        run("startupPartial"; 80; 2; 6; 0.2; 1)
    ]}
' > "$file"

write_android_compilation_report "$dir" >/dev/null
diff -u - "$dir/compilation.tsv" <<'TSV'
Metric	None	Partial	Full
timeToInitialDisplayMs	120	80	70
graphCreationFirstMs	4	2	1
graphFirstResolutionFirstMs	8	6	3
graphNavigationFirstMs	0.5	0.2	0.1
artClassLoadCount	unavailable	unavailable	unavailable
artClassLoadSumMs	unavailable	unavailable	unavailable
artJitCount	5	1	0
TSV

# Neither the default comparison nor the mode table can silently fall back to implicit compilation.
[ "$(extract_android_macro_score "$dir")" = 120 ]
cp "$file" "$dir/original"
for replacement in startup startupPartial; do
    sed "s/startupNone/$replacement/" "$dir/original" > "$file"
    if write_android_compilation_report "$dir" >/dev/null 2>&1; then
        echo "Accepted an incomplete compilation matrix" >&2
        exit 1
    fi
done

# A startup time alone cannot establish what happened during first resolution.
jq 'del(.benchmarks[2].metrics.graphFirstResolutionFirstMs)' "$dir/original" > "$file"
if write_android_compilation_report "$dir" >/dev/null 2>&1; then
    echo "Accepted a missing graph section" >&2
    exit 1
fi

# Keep a legacy report readable without mixing its implicit mode into a None comparison.
echo '{"benchmarks":[{"name":"startup","metrics":{"timeToInitialDisplayMs":{"median":100}}}]}' > "$file"
if write_android_compilation_report "$dir" >/dev/null 2>&1; then
    echo "Compared a None result with implicit compilation" >&2
    exit 1
fi

ANDROID_STARTUP_TEST=""
write_android_compilation_report "$dir"
[ "$ANDROID_STARTUP_LABEL" = "implicit compilation" ]
[ "$(extract_android_macro_score "$dir")" = 100 ]

cp "$dir/original" "$file"
if write_android_compilation_report "$dir" >/dev/null 2>&1; then
    echo "Compared implicit compilation with a None result" >&2
    exit 1
fi
