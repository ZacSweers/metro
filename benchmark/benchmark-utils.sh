#!/usr/bin/env bash
# Copyright (C) 2025 Zac Sweers
# SPDX-License-Identifier: Apache-2.0
#
# Common utility functions for benchmark scripts.
# Source this file from other scripts: source "$(dirname "$0")/benchmark-utils.sh"

# Prevent multiple sourcing (use ${VAR:-} syntax for set -u compatibility)
if [ -n "${BENCHMARK_UTILS_SOURCED:-}" ]; then
    return 0
fi
BENCHMARK_UTILS_SOURCED=true

is_metro_mode() {
    [[ "$1" == metro || "$1" == metro-companion-blocks ]]
}

BENCHMARK_KOTLIN_VERSION=2.5.0
# Koin compiler 1.2.4 calls a removed Kotlin 2.5 IR API.
KOIN_KOTLIN_VERSION=2.4.20

configure_benchmark_kotlin() {
    if [ "$1" = koin ]; then
        export ORG_GRADLE_PROJECT_benchmarkKotlinVersion="$KOIN_KOTLIN_VERSION"
    else
        export ORG_GRADLE_PROJECT_benchmarkKotlinVersion="$BENCHMARK_KOTLIN_VERSION"
    fi
}

benchmark_kotlin_summary() {
    case ",$1," in
        ,koin,) echo "$KOIN_KOTLIN_VERSION" ;;
        *,koin,*) echo "$BENCHMARK_KOTLIN_VERSION (Koin uses $KOIN_KOTLIN_VERSION)" ;;
        *) echo "$BENCHMARK_KOTLIN_VERSION" ;;
    esac
}

# ============================================================================
# Colors for output
# ============================================================================
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# ============================================================================
# Metro Version Detection
# ============================================================================

# Check if a string is a semantic version (Metro version) rather than a git ref
# Returns 0 (true) if it matches semver pattern, 1 (false) otherwise
# Matches: 1.0.0, 1.2.3, 0.1.0, 2.0.0-alpha01, 1.0.0-RC1, 1.0.0-SNAPSHOT, etc.
is_metro_version() {
    local ref="$1"
    if [[ "$ref" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-[a-zA-Z0-9._-]+)?$ ]]; then
        return 0
    fi
    return 1
}

# Get ref type description for display
get_ref_type_description() {
    local ref="$1"
    if is_metro_version "$ref"; then
        echo "Metro version"
    else
        echo "git ref"
    fi
}

# ============================================================================
# Git State Management
# ============================================================================

BENCHMARK_CHECKOUT_DIR=""

benchmark_sha256_stream() {
    if command -v sha256sum &> /dev/null; then
        sha256sum | awk '{print $1}'
    elif command -v shasum &> /dev/null; then
        shasum -a 256 | awk '{print $1}'
    else
        echo "Neither sha256sum nor shasum is available" >&2
        return 1
    fi
}

# Returns "clean" or a stable SHA-256 fingerprint of every tracked change and nonignored
# untracked file in the repository.
benchmark_repo_state_fingerprint() {
    local repo_dir="${1:-$(git rev-parse --show-toplevel)}"
    local status
    status=$(git -C "$repo_dir" status --porcelain=v1 --untracked-files=all)
    if [ -z "$status" ]; then
        echo "clean"
        return
    fi

    local fingerprint
    if ! fingerprint=$(
        {
            git -C "$repo_dir" diff --binary HEAD --
            git -C "$repo_dir" status --porcelain=v1 -z --untracked-files=all
            while IFS= read -r -d '' path; do
                printf 'untracked\000%s\000' "$path"
                if [ -L "$repo_dir/$path" ]; then
                    printf 'symlink\000'
                    readlink "$repo_dir/$path"
                elif [ -f "$repo_dir/$path" ]; then
                    printf 'file\000'
                    cat -- "$repo_dir/$path"
                fi
                printf '\000'
            done < <(git -C "$repo_dir" ls-files --others --exclude-standard -z)
        } | benchmark_sha256_stream
    ); then
        return 1
    fi
    echo "sha256:$fingerprint"
}

is_current_checkout() {
    [[ "$1" =~ ^(HEAD|head|current)$ ]]
}

resolve_metro_commit() {
    # CI fetches remote branches without creating local branches for them.
    git -C "$SCRIPT_DIR" rev-parse --verify --quiet --end-of-options "$1^{commit}" ||
        git -C "$SCRIPT_DIR" rev-parse --verify --quiet --end-of-options "refs/remotes/origin/$1^{commit}" || {
            echo "Invalid Metro git ref: $1" >&2
            return 1
        }
}

validate_metro_ref() {
    if ! is_current_checkout "$1" && ! is_metro_version "$1"; then
        resolve_metro_commit "$1" >/dev/null
    fi
}

# Only the Metro composite changes between runs. Keep the generator, Gradle wrapper and
# benchmark modules in the invoking checkout, including any local edits.
prepare_metro_source() {
    local ref="$1" ref_dir="$2"
    local harness_root
    harness_root=$(git -C "$SCRIPT_DIR" rev-parse --show-toplevel)
    unset METRO_VERSION METRO_LOCAL_CLONE
    mkdir -p "$ref_dir"

    git -C "$harness_root" rev-parse HEAD > "$ref_dir/harness-commit.txt"
    benchmark_repo_state_fingerprint "$harness_root" > "$ref_dir/harness-dirty-diff-fingerprint.txt"

    local suffix=""
    if is_metro_version "$ref"; then
        export METRO_VERSION="$ref"
        suffix=" (Metro $ref)"
        echo "Metro version: $ref" > "$ref_dir/version-info.txt"
    elif ! is_current_checkout "$ref"; then
        local commit
        commit=$(resolve_metro_commit "$ref") || return 1
        if [ -z "$BENCHMARK_CHECKOUT_DIR" ]; then
            BENCHMARK_CHECKOUT_DIR=$(mktemp -d "${TMPDIR:-/tmp}/metro-benchmarks.XXXXXXXX")
            trap 'rm -rf -- "$BENCHMARK_CHECKOUT_DIR"' EXIT
        fi

        # Resolve in the original repository so local branches and relative refs work.
        local checkout
        checkout=$(mktemp -d "$BENCHMARK_CHECKOUT_DIR/ref.XXXXXXXX")
        git clone --quiet --local --no-checkout "$harness_root" "$checkout/metro"
        git -C "$checkout/metro" checkout --quiet --detach "$commit"
        export METRO_LOCAL_CLONE="$checkout/metro"
    fi

    local source_root="${METRO_LOCAL_CLONE:-$harness_root}"
    git -C "$source_root" rev-parse HEAD > "$ref_dir/commit.txt"
    git -C "$source_root" log -1 --format="%h %s$suffix" > "$ref_dir/commit-info.txt"
}

# Get a filesystem-safe name for a git ref or version
get_ref_safe_name() {
    local ref="$1"
    # Replace slashes and other special chars with underscores
    echo "$ref" | sed 's/[^a-zA-Z0-9._-]/_/g'
}

# Get a short display name for a git ref
get_ref_display_name() {
    local ref="$1"
    # If it's a Metro version, return as-is
    if is_metro_version "$ref"; then
        echo "$ref"
        return
    fi
    # Try to resolve to a short commit hash
    local short_hash=$(git rev-parse --short "$ref" 2>/dev/null || echo "$ref")
    # If it's a branch name, use that; otherwise use the short hash
    if git show-ref --verify --quiet "refs/heads/$ref" 2>/dev/null; then
        echo "$ref"
    elif git show-ref --verify --quiet "refs/remotes/origin/$ref" 2>/dev/null; then
        echo "$ref"
    else
        echo "$short_hash"
    fi
}

# ============================================================================
# Percentage Calculations
# ============================================================================

# Calculate percentage difference: ((value - baseline) / baseline) * 100
# Args: value baseline [precision]
# Returns: percentage as a number (e.g., "3.7" or "-2.5")
# Returns empty string if calculation fails
calc_pct_diff() {
    local value="$1"
    local baseline="$2"
    local precision="${3:-1}"

    if [ -z "$value" ] || [ -z "$baseline" ] || [ "$baseline" = "0" ]; then
        echo ""
        return
    fi

    local pct_raw=$(echo "scale=6; (($value - $baseline) / $baseline) * 100" | bc 2>/dev/null || echo "")
    if [ -z "$pct_raw" ]; then
        echo ""
        return
    fi

    printf "%.${precision}f" "$pct_raw" 2>/dev/null | sed 's/\.0$//' || echo "$pct_raw"
}

# Calculate multiplier: value / baseline
# Args: value baseline [precision]
# Returns: multiplier as a number (e.g., "1.04" or "0.95")
# Returns empty string if calculation fails
calc_multiplier() {
    local value="$1"
    local baseline="$2"
    local precision="${3:-2}"

    if [ -z "$value" ] || [ -z "$baseline" ] || [ "$baseline" = "0" ]; then
        echo ""
        return
    fi

    printf "%.${precision}f" "$(echo "scale=6; $value / $baseline" | bc 2>/dev/null)" 2>/dev/null || echo ""
}

# Format percentage difference with sign and multiplier for display
# Args: value baseline
# Returns: formatted string like "+3.7% (1.04x)" or "-2.5% (0.97x)" or "—" if invalid
format_vs_baseline() {
    local value="$1"
    local baseline="$2"

    local pct=$(calc_pct_diff "$value" "$baseline" 1)
    local mult=$(calc_multiplier "$value" "$baseline" 2)

    if [ -z "$pct" ] || [ -z "$mult" ]; then
        echo "—"
        return
    fi

    # Add + sign for positive percentages
    if [[ "$pct" != -* ]]; then
        echo "+${pct}% (${mult}x)"
    else
        echo "${pct}% (${mult}x)"
    fi
}

# Format percentage difference with sign only (no multiplier)
# Args: value baseline [precision]
# Returns: formatted string like "+3.7%" or "-2.5%" or "—" if invalid
format_pct_diff() {
    local value="$1"
    local baseline="$2"
    local precision="${3:-1}"

    local pct=$(calc_pct_diff "$value" "$baseline" "$precision")

    if [ -z "$pct" ]; then
        echo "—"
        return
    fi

    # Add + sign for positive percentages
    if [[ "$pct" != -* ]] && [[ "$pct" != "0" ]] && [[ "$pct" != "0.0" ]] && [[ "$pct" != "0.00" ]]; then
        echo "+${pct}%"
    else
        echo "${pct}%"
    fi
}

# ============================================================================
# Duration Formatting
# ============================================================================

# Format duration in human-readable format
format_duration() {
    local seconds=$1
    local minutes=$((seconds / 60))
    local remaining_seconds=$((seconds % 60))
    if [ $minutes -gt 0 ]; then
        echo "${minutes}m ${remaining_seconds}s"
    else
        echo "${seconds}s"
    fi
}
