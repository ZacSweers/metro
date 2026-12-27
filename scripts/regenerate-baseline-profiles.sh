#!/usr/bin/env bash

# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

set -euo pipefail

cd "$(dirname "$0")/.."
./gradlew -p runtime --include-build "$PWD/samples" -Pmetro.generateBaselineProfiles generateBaselineProfile --quiet "$@"
