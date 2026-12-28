#!/bin/bash

# Generate API documentation using Dokka
# This script handles the API docs generation that's shared between CI and local builds

set -eo pipefail

# The docs validation checkout includes the versioned site on gh-pages.
if [[ "${1:-}" == "--reuse-published" ]]; then
  version=$(sed -n 's/^VERSION_NAME=//p' gradle.properties)
  api="origin/gh-pages:$version/api"
  if git cat-file -e "$api/index.html" 2>/dev/null; then
    echo "Reusing published API docs for $version"
    mkdir -p docs/api
    git archive "$api" | tar -x -C docs/api
    exit 0
  fi
  echo "No published API docs for $version. Generating them locally."
fi

echo "Generating API docs using dokka..."

# Generate the API docs
# --rerun-tasks because Dokka has bugs :(
./gradlew :dokkaGenerate --rerun-tasks --no-build-cache --no-configuration-cache

echo "API docs generation complete!"