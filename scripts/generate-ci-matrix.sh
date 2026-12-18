#!/bin/bash

# Copyright (C) 2025 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

set -euo pipefail

# Generate the CI matrix for tested versions
# The versions come from `:compiler-tests:printTestVersions`

pull_request=false
for arg in "$@"; do
    case "$arg" in
        --pull-request) pull_request=true ;;
        *) echo "Unknown argument: $arg" >&2; exit 1 ;;
    esac
done

echo "🔍 Reading registered test versions..."
# --skip-prepare: printTestVersions only reads the registered test versions, so it never reaches
# DevKit's writeJarIndex task and doesn't need the jar index warm-up in run-ci-gradle.sh.
versions_out=$(./scripts/run-ci-gradle.sh --skip-prepare :compiler-tests:printTestVersions --quiet)

all_versions=()
cli_versions=()
ide_versions=()
version_line_re=$'^[0-9][^[:space:]]*\t(cli|ide)$'
while IFS= read -r line; do
    if [[ ! "$line" =~ $version_line_re ]]; then
        continue
    fi

    IFS=$'\t' read -r version kind <<< "$line"
    all_versions+=("$version")
    if [[ "$kind" == "cli" ]]; then
        cli_versions+=("$version")
    else
        ide_versions+=("$version")
    fi
done <<< "$versions_out"

if [ ${#all_versions[@]} -eq 0 ]; then
    echo "::error::No registered test versions found"
    exit 1
fi

latest_kotlin_version=${cli_versions[${#cli_versions[@]}-1]}

default_kotlin_version=$(sed -n 's/^kotlin = "\(.*\)"/\1/p' gradle/libs.versions.toml)
if [[ -z "$default_kotlin_version" ]]; then
    echo "::error::Could not read the default Kotlin version"
    exit 1
fi
if ! printf '%s\n' "${cli_versions[@]}" | grep -Fxq "$default_kotlin_version"; then
    echo "::error::Default Kotlin version $default_kotlin_version is not in the compiler matrix"
    exit 1
fi

matrix_versions=("${all_versions[@]}")
functional_versions=("${cli_versions[@]}")
if [[ "$pull_request" == true ]]; then
    # Main covers stable .10 and .x1 releases. PRs always keep the default and latest versions.
    matrix_versions=()
    functional_versions=()
    for version in "${cli_versions[@]}"; do
        if [[ "$version" == "$default_kotlin_version" || "$version" == "$latest_kotlin_version" ]]; then
            matrix_versions+=("$version")
            functional_versions+=("$version")
        elif [[ ! "$version" =~ ^[0-9]+\.[0-9]+\.(10|[0-9]*1)$ ]]; then
            matrix_versions+=("$version")
            functional_versions+=("$version")
        fi
    done
    if [ ${#ide_versions[@]} -gt 0 ]; then
        matrix_versions+=("${ide_versions[@]}")
    fi
fi

to_json_array() {
    local json="["
    local first=true
    for version in "$@"; do
        if [ "$first" = true ]; then
            first=false
        else
            json="$json,"
        fi
        json="$json\"$version\""
    done
    echo "$json]"
}

# Create the matrix JSON object with the kotlin-compiler key
matrix_json="{\"kotlin-compiler\":$(to_json_array "${matrix_versions[@]}")}"
functional_matrix_json="{\"kotlin-compiler\":$(to_json_array "${functional_versions[@]}")}"
classified_dump_versions=$(IFS=,; echo "${all_versions[*]}")

bootstrap_kotlin_version=""
for version in "${cli_versions[@]}"; do
    if [[ "$version" == *-dev-* ]]; then
        bootstrap_kotlin_version="$version"
    fi
done

echo ""
echo "📦 Compiler matrix: $matrix_json"
echo "📦 Functional matrix: $functional_matrix_json"
echo "📦 Default Kotlin version: $default_kotlin_version"
echo "📦 Latest Kotlin version: $latest_kotlin_version"
echo "📦 Classified dump versions: $classified_dump_versions"
echo "📦 Bootstrap Kotlin version: ${bootstrap_kotlin_version:-none}"

# Output for GitHub Actions (if running in CI)
if [ "${GITHUB_OUTPUT:-}" ]; then
    echo "matrix=$matrix_json" >> "$GITHUB_OUTPUT"
    echo "functional-matrix=$functional_matrix_json" >> "$GITHUB_OUTPUT"
    echo "default_kotlin_version=$default_kotlin_version" >> "$GITHUB_OUTPUT"
    echo "latest_kotlin_version=$latest_kotlin_version" >> "$GITHUB_OUTPUT"
    echo "classified_dump_versions=$classified_dump_versions" >> "$GITHUB_OUTPUT"
    echo "bootstrap_kotlin_version=$bootstrap_kotlin_version" >> "$GITHUB_OUTPUT"
    echo "🚀 Matrix written to GITHUB_OUTPUT"
fi
