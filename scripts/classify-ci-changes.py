#!/usr/bin/env python3

# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

"""Select PR checks from the complete Git diff; unknown paths retain full coverage."""

import argparse
import html
import json
import os
from pathlib import Path
import re
import subprocess
import sys


DOC_PATHS = frozenset(
    {
        "mkdocs.yml",
        ".github/workflows/mkdocs-requirements.txt",
        "scripts/install_docs_dependencies.sh",
        "scripts/generate_docs_dokka.sh",
        "scripts/copy_docs_files.sh",
    }
)
DOC_WORKFLOW_PATHS = frozenset(
    {".github/workflows/docs-validation.yml", ".github/workflows/docs-site.yml"}
)


IDEA = ("idea_tests", "idea")
GRADLE = ("core", "functional", "samples", "benchmarks", *IDEA, "ide_matrix")
FULL = ("compiler", "fixtures", "js_box", "shaded", *GRADLE)

# Lincheck model-checks the runtime's race tests, which takes much longer than the other jobs.
# It has its own route outside FULL, so an unknown path doesn't select it.
# These paths decide what `jvmLincheckTest` checks or how its CI job runs.
LINCHECK_PREFIXES = ("runtime/", "build-logic/", "gradle/", ".github/actions/setup-gradle/")
LINCHECK_PATHS = frozenset(
    {
        ".github/workflows/ci.yml",
        ".github/workflows/.java-version",
        "scripts/run-ci-gradle.sh",
    }
)


def is_prose(path: str) -> bool:
    return path.endswith(".md") or path.startswith(".github/ISSUE_TEMPLATE/")


def path_routes(path: str) -> tuple[str, ...]:
    """Select checks for one path so mixed PRs can combine their coverage."""
    if path in DOC_WORKFLOW_PATHS or path.startswith(("graphs/", "graph-viewer/")):
        return (*FULL, "docs")
    if path.startswith("gradle-plugin/src/main/resources/dev/zacsweers/metro/gradle/analysis/"):
        return (*GRADLE, "docs")
    if is_prose(path) or path.startswith("docs/") or path in DOC_PATHS:
        return ("docs",)
    if path.startswith("idea-plugin/"):
        return IDEA
    if path.startswith("ide-integration-tests/"):
        return (*IDEA, "ide_matrix")
    if path.startswith("gradle-plugin/src/test/"):
        return ("core",)
    if path.startswith("gradle-plugin/src/functionalTest/"):
        return ("functional",)
    if path.startswith("compiler-tests/src/test/data/"):
        fixture = path.removeprefix("compiler-tests/src/test/data/")
        if fixture.startswith("box/"):
            return ("fixtures", "js_box")
        if fixture.startswith("diagnostic/ideaParity/"):
            return ("fixtures", "idea_tests")
        if fixture.startswith("diagnostic/rich/"):
            return ("fixtures", "shaded")
        return ("fixtures",)
    if path.startswith("gradle-plugin/"):
        return GRADLE
    if path.startswith("samples/"):
        return ("samples",)
    if path.startswith("benchmark/"):
        return ("benchmarks",)
    if path.startswith(LINCHECK_PREFIXES) or path in LINCHECK_PATHS:
        return (*FULL, "lincheck")
    return FULL


def classify_paths(paths: list[str], event_name: str) -> dict[str, bool]:
    """Keep main/manual coverage and combine routes for every changed PR path.

    Only a changed PR path selects Lincheck. Pushes to main and PRs with an empty diff skip it.
    """
    selected = set()
    if event_name != "pull_request" or not paths:
        selected.update(FULL)
    else:
        for path in paths:
            selected.update(path_routes(path))
    routes = {name: name in selected for name in (*FULL, "lincheck", "docs")}
    # Dokka includes the root README in the API landing page.
    routes["reuse_api"] = selected == {"docs"} and all(
        is_prose(path) and path != "README.md" for path in paths
    )
    return routes


def git(repository: Path, *arguments: str) -> bytes:
    """Run Git with separate arguments so filenames and input SHAs stay literal."""
    return subprocess.run(
        ["git", *arguments],
        cwd=repository,
        check=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    ).stdout


def changed_paths(repository: Path, base_sha: str, head_sha: str) -> list[str]:
    """Read both sides of renames and all changed paths from the PR merge base."""
    for sha in (base_sha, head_sha):
        if re.fullmatch(r"[0-9a-fA-F]{40}|[0-9a-fA-F]{64}", sha) is None:
            raise ValueError("PR base and head must be complete commit SHAs")

    # A shallow checkout can hide the common ancestor even when both tips exist.
    # Path classification needs commits and trees; historic file contents stay unfetched.
    if git(repository, "rev-parse", "--is-shallow-repository").strip() == b"true":
        git(
            repository,
            "fetch",
            "--no-tags",
            "--filter=blob:none",
            "--unshallow",
            "origin",
            base_sha,
            head_sha,
        )
    else:
        missing = []
        for sha in (base_sha, head_sha):
            try:
                git(repository, "cat-file", "-e", f"{sha}^{{commit}}")
            except subprocess.CalledProcessError:
                missing.append(sha)
        if missing:
            git(repository, "fetch", "--no-tags", "--filter=blob:none", "origin", *missing)

    bases = git(repository, "merge-base", "--all", base_sha, head_sha).splitlines()
    if len(bases) != 1:
        raise ValueError("PR history must have exactly one merge base")

    # Disabling rename detection yields the old deletion and new addition separately.
    # NUL delimiters preserve paths containing spaces, tabs, and newlines.
    output = git(
        repository,
        "diff",
        "--name-only",
        "--no-renames",
        "-z",
        bases[0].decode("ascii"),
        head_sha,
        "--",
    )
    return [os.fsdecode(path) for path in output.split(b"\0") if path]


def summary_code(value: str) -> str:
    """Keep arbitrary filenames printable and literal inside the Markdown summary."""
    display = json.dumps(value, ensure_ascii=True)[1:-1]
    if len(display) > 200:
        display = display[:197] + "..."
    escaped = html.escape(display)
    for character in "`*_[]\\":
        escaped = escaped.replace(character, f"&#{ord(character)};")
    return f"<code>{escaped}</code>"


def render_summary(paths: list[str], event_name: str, routes: dict[str, bool]) -> str:
    """Explain the existing routing result with bounded examples from each path group."""
    lines = [
        "## CI change classification",
        "",
        f"Event: {summary_code(event_name)}",
        "",
        f"Changed paths examined: {len(paths)}",
        "",
        "| Route | Decision |",
        "| --- | --- |",
    ]
    for name, enabled in routes.items():
        decision = "Selected" if enabled else "Skipped"
        lines.append(f"| {name} | {decision} |")
    lines.extend(["", "### Reasons", ""])

    if event_name != "pull_request":
        lines.append(
            "This event keeps full CI and IDEA plugin tests. No PR diff was inspected. "
            "Lincheck model checking only runs on PRs. "
            "Documentation publishing uses its separate workflow."
        )
    elif not paths:
        lines.append(
            "The PR diff contains no changed paths. Full CI and IDEA plugin tests "
            "remain selected as a conservative fallback. Lincheck model checking is skipped."
        )
    else:
        examples = {}
        counts = {}
        for path in paths:
            key = path_routes(path)
            counts[key] = counts.get(key, 0) + 1
            group = examples.setdefault(key, [])
            if len(group) < 5:
                group.append(path)
        for key, count in counts.items():
            reason = "Selected checks: " + ", ".join(key)
            noun = "path" if count == 1 else "paths"
            lines.extend([f"{reason} ({count} changed {noun}).", ""])
            lines.extend(f"- {summary_code(path)}" for path in examples[key])
            omitted = count - len(examples[key])
            if omitted:
                lines.append(f"- {omitted} additional paths omitted.")
            lines.append("")
    return "\n".join(lines) + "\n"


def write_summary(paths: list[str], event_name: str, routes: dict[str, bool]) -> None:
    """Keep optional summary I/O failures separate from the required routing outputs."""
    summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
    if not summary_path:
        return
    try:
        with open(summary_path, "a", encoding="utf-8") as summary:
            summary.write(render_summary(paths, event_name, routes))
    except OSError as error:
        print(f"Warning: Could not write CI classification summary: {error}", file=sys.stderr)


def main() -> int:
    """Print boolean action outputs; Git failures fail the required classifier job."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--event-name", required=True)
    parser.add_argument("--base-sha", default="")
    parser.add_argument("--head-sha", default="")
    arguments = parser.parse_args()

    paths = []
    if arguments.event_name == "pull_request":
        try:
            paths = changed_paths(Path.cwd(), arguments.base_sha, arguments.head_sha)
        except subprocess.CalledProcessError as error:
            print(
                f"Could not classify PR changes: git {error.cmd[1]} failed "
                f"with exit code {error.returncode}",
                file=sys.stderr,
            )
            return 1
        except (OSError, ValueError) as error:
            print(f"Could not classify PR changes: {error}", file=sys.stderr)
            return 1

    routes = classify_paths(paths, arguments.event_name)
    for name, enabled in routes.items():
        print(f"{name}={str(enabled).lower()}")
    write_summary(paths, arguments.event_name, routes)
    return 0


if __name__ == "__main__":
    sys.exit(main())
