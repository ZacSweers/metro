#!/usr/bin/env bash
# Lists recent IntelliJ IDEA Ultimate versions from the JetBrains API.
# Useful for finding version numbers when adding new IU versions to test.
#
# Usage: ./list-intellij-versions.sh [--all]

set -euo pipefail

SHOW_ALL=false
if [[ "${1:-}" == "--all" ]]; then
  SHOW_ALL=true
fi

VERSIONS_FILE="$(dirname "$0")/ide-versions.txt"
API_BASE="https://data.services.jetbrains.com/products/releases?code=IU"

echo "Fetching IntelliJ IDEA Ultimate releases..."
echo ""

print_channel() {
  local type="$1"
  local display_name="$2"
  local count="${3:-3}"

  local api_response
  api_response=$(curl -sL "${API_BASE}&type=${type}") || {
    echo "  (failed to fetch $display_name releases)"
    echo ""
    return
  }

  echo "## $display_name"
  echo ""

  local items
  items=$(python3 -c '
import json
import sys
from pathlib import Path

channel, limit, versions_file = sys.argv[1:]
limit = int(limit)
releases = json.load(sys.stdin)["IIU"]

def branch(version):
    return tuple(version.split(".")[:2])

if channel == "release" and releases:
    # Keep new stable branches discoverable before they enter the test matrix.
    supported = {branch(releases[0]["version"])}
    for line in Path(versions_file).read_text().splitlines():
        coordinate = line.split("#", 1)[0].strip()
        if coordinate.startswith("IU:") and coordinate.count(":") == 1:
            supported.add(branch(coordinate[3:]))

    # JetBrains lists the newest releases first within each branch.
    seen = dict.fromkeys(supported, 0)
    selected = []
    for release in releases:
        key = branch(release["version"])
        if key in seen and seen[key] < limit:
            seen[key] += 1
            selected.append(release)
else:
    selected = releases[:limit]

for release in selected:
    print(release["version"], release["build"], release.get("date", "unknown"), sep="\t")
' "$type" "$count" "$VERSIONS_FILE" <<< "$api_response") || {
    echo "  (failed to parse response)"
    echo ""
    return
  }

  if [[ -z "$items" ]]; then
    echo "  (none found)"
    echo ""
    return
  fi

  while IFS=$'\t' read -r version build date; do
    echo "  IntelliJ IDEA Ultimate $version ($display_name)"
    echo "    Build: $build"
    echo "    Date:  $date"
    if [[ "$type" == "release" ]]; then
      echo "    ide-versions.txt: IU:$version"
    else
      # Prereleases use build number since they're not in the IntelliJ release repos
      echo "    ide-versions.txt: IU:$build:$type # $version $(echo "$type" | tr '[:lower:]' '[:upper:]')"
    fi
    echo ""
  done <<< "$items"
}

echo "Recent IntelliJ IDEA Ultimate Versions"
echo "======================================="
echo ""

if [[ "$SHOW_ALL" == true ]]; then
  count=3
else
  count=1
fi

print_channel "release" "Stable" "$count"
print_channel "rc" "Release Candidate" "$count"
print_channel "eap" "EAP" "$count"
