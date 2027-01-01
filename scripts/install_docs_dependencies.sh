#!/bin/bash
set -euo pipefail

# The pinned Pillow commit needs JPEG and zlib headers to build on Ubuntu.
if [[ "${RUNNER_OS:-}" == "Linux" ]]; then
  sudo apt-get update
  sudo apt-get install -y libjpeg-dev zlib1g-dev
fi

pip install --requirement .github/workflows/mkdocs-requirements.txt
