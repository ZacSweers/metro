#!/usr/bin/env python3
# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

"""Check every selected CI job and allow only skips requested by the change classifier."""

import argparse
import json
import os
import sys


CI_JOBS = {
    "compiler": (),
    "fixtures": ("compatibility",),
    "js_box": ("js-box",),
    "shaded": ("shaded-compiler-smoke",),
    "core": ("core",),
    "functional": ("functional-compatibility",),
    "samples": ("samples",),
    "benchmarks": ("benchmarks",),
    "idea_tests": ("idea-plugin",),
    "idea": ("idea-plugin-compatibility",),
    "lincheck": ("runtime-lincheck",),
    "docs": ("docs",),
}
IDE_JOBS = {
    "idea": ("generate-matrix", "build-metro", "build-idea-plugin", "ide-tests"),
    "ide_matrix": (),
}


def check_results(needs, workflow, is_main=False):
    """Return failures for missing jobs, failed jobs, and unexpected dependency skips."""
    changes = needs.get("changes", {})
    if changes.get("result") != "success":
        return ["Change classification did not succeed"]

    routes = changes.get("outputs", {})
    jobs = {"ci": CI_JOBS, "ide": IDE_JOBS}[workflow]
    if any(routes.get(name) not in ("true", "false") for name in jobs):
        return ["Change classification returned invalid routes"]

    required = {"changes"}
    for route, names in jobs.items():
        if routes[route] == "true":
            required.update(names)
    if workflow == "ci":
        if routes["fixtures"] == "true" or routes["functional"] == "true":
            for output in ("matrix", "default_kotlin_version", "latest_kotlin_version"):
                if not routes.get(output):
                    return [f"Missing compiler matrix output: {output}"]

        required.add("format")
        if is_main:
            required.add("multiplatform-tests")

    errors = []
    for name in sorted(required | needs.keys()):
        result = needs.get(name, {}).get("result")
        allowed = ("success",) if name in required else ("success", "skipped")
        if result not in allowed:
            errors.append(f"{name}: {result or 'missing'}")
    return errors


def main():
    """Read GitHub's complete needs object and fail the aggregate when coverage is missing."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("workflow", choices=("ci", "ide"))
    args = parser.parse_args()
    errors = check_results(json.loads(os.environ["NEEDS_JSON"]), args.workflow,
                          os.environ.get("GITHUB_REF") == "refs/heads/main")
    for error in errors:
        print(f"::error::{error}", file=sys.stderr)
    return bool(errors)


if __name__ == "__main__":
    sys.exit(main())
