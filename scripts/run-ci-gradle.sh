#!/bin/bash

# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

set -euo pipefail

# CI invokes Gradle through this wrapper so every job uses the same worker and heap limits.
# This leaves memory for Gradle, Kotlin daemons, and test JVMs on GitHub-hosted runners.

read_meminfo_kb() {
  local key="$1"
  if [[ -r "/proc/meminfo" ]]; then
    awk -v key="$key" '$1 == key ":" { print $2 }' /proc/meminfo
  else
    echo "unavailable"
  fi
}

read_cgroup_value() {
  local file="$1"
  if [[ -r "$file" ]]; then
    tr -d '\n' < "$file"
  else
    echo "unavailable"
  fi
}

read_oom_kill_count() {
  local events_file="/sys/fs/cgroup/memory.events"
  if [[ -r "$events_file" ]]; then
    awk '$1 == "oom_kill" { print $2 }' "$events_file"
  else
    echo "unavailable"
  fi
}

log_resources() {
  local mem_available_kb
  local swap_free_kb
  local disk_available_kb
  local java_processes
  local java_rss_kb
  local cgroup_memory
  local cgroup_memory_max
  local cgroup_oom_kills

  mem_available_kb=$(read_meminfo_kb "MemAvailable")
  swap_free_kb=$(read_meminfo_kb "SwapFree")
  disk_available_kb=$(df -Pk "${GITHUB_WORKSPACE:-.}" | awk 'NR == 2 { print $4 }')
  read -r java_processes java_rss_kb < <(
    ps -eo rss=,comm= | awk '$NF ~ /(^|\/)java$/ { count += 1; rss += $1 } END { print count + 0, rss + 0 }'
  )
  cgroup_memory=$(read_cgroup_value "/sys/fs/cgroup/memory.current")
  cgroup_memory_max=$(read_cgroup_value "/sys/fs/cgroup/memory.max")
  cgroup_oom_kills=$(read_oom_kill_count)

  echo "CI resources: mem_available_kb=$mem_available_kb swap_free_kb=$swap_free_kb disk_available_kb=$disk_available_kb java_processes=$java_processes java_rss_kb=$java_rss_kb cgroup_memory_bytes=$cgroup_memory cgroup_memory_max_bytes=$cgroup_memory_max cgroup_oom_kills=$cgroup_oom_kills"
}

monitor_resources() {
  # The sleep process must exit before the step's output pipe can close.
  stop_monitor() {
    local child_pid
    for child_pid in $(jobs -pr); do
      kill "$child_pid" 2>/dev/null || true
    done
    wait 2>/dev/null || true
    exit 0
  }
  trap stop_monitor TERM INT

  while true; do
    log_resources
    sleep 60 &
    wait "$!"
  done
}

# Resource samples help diagnose runner memory pressure without cluttering normal logs.
# GitHub sets RUNNER_DEBUG=1 when a run is rerun with debug logging enabled.
if [[ "${RUNNER_DEBUG:-0}" == "1" ]]; then
  monitor_resources &
  monitor_pid=$!

  cleanup() {
    kill "$monitor_pid" 2>/dev/null || true
    wait "$monitor_pid" 2>/dev/null || true
  }
  trap cleanup EXIT
fi

# `--skip-prepare` skips the jar index warm-up below. Pass it for invocations that never reach
# DevKit's `writeJarIndex` task, such as :compiler-tests:printTestVersions.
skip_prepare=false
gradle_args=()
for arg in "$@"; do
  case "$arg" in
    --skip-prepare) skip_prepare=true ;;
    *) gradle_args+=("$arg") ;;
  esac
done

gradle_jvm_args="-Xmx4g -Dfile.encoding=UTF-8 --enable-native-access=ALL-UNNAMED"
gradle_max_workers=4
if [[ "${RUNNER_OS:-}" == "macOS" ]]; then
  processor_count=$(sysctl -n hw.logicalcpu)
  if (( processor_count < gradle_max_workers )); then
    gradle_max_workers=$processor_count
  fi
  # Release idle Kotlin daemons after preparation.
  gradle_jvm_args+=" -Dkotlin.daemon.options=autoshutdownIdleSeconds=60"
fi

# DevKit's `writeJarIndex` reads the compiler's dependency jars during configuration-cache store
# and at execution. Fresh runners don't have the local project jars yet, so build them in this
# separate invocation first. The -P and -D flags select the same jars the main invocation
# resolves (VERSION_NAME and defaultTestVersion overrides).
targets_root_build=true
if [[ " $* " == *" -p "* ]]; then
  # Only the root build has the prepare task.
  targets_root_build=false
fi

if [[ "$targets_root_build" == true && "$skip_prepare" == false ]]; then
  prepare_flags=()
  for arg in ${gradle_args[@]+"${gradle_args[@]}"}; do
    case "$arg" in
      -P*|-D*) prepare_flags+=("$arg") ;;
    esac
  done

  ./gradlew \
    "--max-workers=$gradle_max_workers" \
    "-Dorg.gradle.jvmargs=$gradle_jvm_args" \
    -Pkotlin.daemon.jvmargs=-Xmx2g \
    :compiler:prepareWriteJarIndexDependencies \
    --quiet \
    ${prepare_flags[@]+"${prepare_flags[@]}"}
fi

./gradlew \
  "--max-workers=$gradle_max_workers" \
  "-Dorg.gradle.jvmargs=$gradle_jvm_args" \
  -Pkotlin.daemon.jvmargs=-Xmx2g \
  ${gradle_args[@]+"${gradle_args[@]}"}
