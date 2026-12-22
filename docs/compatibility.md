# Kotlin Compiler Compatibility

Kotlin compiler plugin APIs are unstable. Each Metro release supports a specific range of Kotlin compiler versions.

Since Metro `0.6.9`, forward compatibility has been best effort. Metro usually targets the next two Kotlin tooling releases (`N+.2`). For example, a Metro release built against Kotlin `2.3.0` targets support through `2.3.20`. Some releases support a wider range.

Metro normally tests prereleases during their development cycle. After the stable release, those prereleases may still work but are no longer tested. Brackets mark the last tested Metro release, such as `[0.9.1]`.

| Kotlin version  | Metro versions (inclusive) | Notes                                                                    |
|-----------------|----------------------------|--------------------------------------------------------------------------|
| 2.5.20-dev-8861 | 1.7.0-SNAPSHOT -           |                                                                          |
| 2.5.20-Beta1    | 1.7.0-SNAPSHOT -           | Branched from `2.5.20-dev-7625`, uses the `2.5.20-dev-7612` compat impl. |
| 2.5.20-dev-4223 | 1.6.0 - [1.6.0]            |                                                                          |
| 2.5.20-dev-2623 | 1.5.2 - [1.5.2]            |                                                                          |
| 2.5.0           | 1.6.0 -                    |                                                                          |
| 2.5.0-RC        | 1.6.0 - [1.6.0]            | Branched from `2.5.0-dev-10257`, uses the `2.5.0-dev-10106` compat impl. |
| 2.5.0-Beta2     | 1.5.0 - [1.6.0]            | Branched from `2.5.0-dev-10257`, uses the `2.5.0-dev-10106` compat impl. |
| 2.5.0-dev-10106 | 1.5.0 - [1.5.2]            |                                                                          |
| 2.5.0-Beta1     | 1.5.0 - [1.6.0]            | Branched from `2.5.0-dev-7232`, uses the `2.5.0-dev-7307` compat impl.   |
| 2.5.0-dev-7307  | 1.5.0 - [1.5.2]            | Used by IntelliJ IDEA 2026.3 and Android Studio Stingray.                |
| 2.5.0-dev-6460  | 1.4.3 -                    | Used by early IntelliJ IDEA 2026.3 EAP builds.                           |
| 2.5.0-dev-4967  | 1.4.3 - [1.4.3]            |                                                                          |
| 2.5.0-dev-3513  | 1.4.2 - [1.4.2]            |                                                                          |
| 2.5.0-dev-498   | 1.3.2 - [1.4.2]            |                                                                          |
| 2.4.20          | 1.2.0 -                    |                                                                          |
| 2.4.20-RC3      | 1.2.0 - [1.4.2]            |                                                                          |
| 2.4.20-RC2      | 1.2.0 - [1.4.2]            |                                                                          |
| 2.4.20-RC       | 1.2.0 - [1.4.2]            |                                                                          |
| 2.4.20-Beta2    | 1.2.0 - [1.4.2]            |                                                                          |
| 2.4.20-Beta1    | 1.2.0 - [1.4.2]            |                                                                          |
| 2.4.20-dev-6138 | 1.2.0 -                    |                                                                          |
| 2.4.20-dev-3583 | 1.2.0 - [1.3.0]            |                                                                          |
| 2.4.20-dev-835  | 1.0.1 - [1.1.1]            |                                                                          |
| 2.4.10          | 1.0.0-RC3 -                |                                                                          |
| 2.4.10-RC2      | 1.0.0-RC3 - [1.3.2]        |                                                                          |
| 2.4.10-RC       | 1.0.0-RC3 - [1.3.2]        |                                                                          |
| 2.4.0           | 1.0.0-RC3 -                |                                                                          |
| 2.4.0-R2        | 1.0.0-RC3 - [1.1.1]        |                                                                          |
| 2.4.0-RC        | 1.0.0-RC3 - [1.1.1]        |                                                                          |
| 2.4.0-Beta2     | 1.0.0-RC3 - [1.1.1]        |                                                                          |
| 2.4.0-Beta1     | 0.13.0 -    [1.1.1]        |                                                                          |
| 2.4.0-dev-2124  | 0.12.0 -    [1.1.1]        |                                                                          |
| 2.4.0-dev-539   | 0.10.3 - [0.11.3]          |                                                                          |
| 2.3.21          | 0.10.0 -                   | Top-level declaration gen in JS only works in 0.12.1+                    |
| 2.3.21-RC2      | 0.10.0 - [1.0.0]           | Top-level declaration gen in JS only works in 0.12.1+                    |
| 2.3.21-RC       | 0.10.0 - [1.0.0]           | Top-level declaration gen in JS only works in 0.12.1+                    |
| 2.3.20          | 0.10.0 -                   |                                                                          |
| 2.3.20-RC3      | 0.10.0 - [0.11.3]          |                                                                          |
| 2.3.20-RC2      | 0.10.0 - [0.11.3]          |                                                                          |
| 2.3.20-RC       | 0.10.0 - [0.11.3]          |                                                                          |
| 2.3.20-Beta2    | 0.10.0 - [0.11.3]          |                                                                          |
| 2.3.20-Beta1    | 0.10.0 - [0.11.3]          |                                                                          |
| 2.3.20-dev-7791 | 0.10.0 - [0.10.2]          |                                                                          |
| 2.3.20-dev-5437 | 0.9.1 - [0.10.3]           |                                                                          |
| 2.3.10-RC       | 0.9.1 - [0.10.3]           |                                                                          |
| 2.3.0           | 0.9.1 -                    | [1]                                                                      |
| 2.3.0-RC3       | 0.6.9, 0.6.11 - [0.9.2]    |                                                                          |
| 2.3.0-RC2       | 0.6.9, 0.6.11 - [0.9.2]    |                                                                          |
| 2.3.0-RC        | 0.6.9, 0.6.11 - [0.9.2]    | Reporting doesn't work until `0.7.3`                                     |
| 2.3.0-Beta2     | 0.6.9, 0.6.11 - [0.9.2]    | Reporting doesn't work until `0.7.3`                                     |
| 2.3.0-Beta1     | 0.6.9, 0.6.11 - [0.9.2]    |                                                                          |
| 2.2.21          | 0.6.6 - 1.1.0              |                                                                          |
| 2.2.20          | 0.6.6 - 1.1.0              |                                                                          |
| 2.2.10          | 0.4.0 - 0.6.5              |                                                                          |
| 2.2.0           | 0.4.0 - 0.6.5              |                                                                          |
| 2.1.21          | 0.3.1 - 0.3.8              |                                                                          |
| 2.1.20          | 0.1.2 - 0.3.0              |                                                                          |

[1]: Metro versions 0.6.9–0.9.0 had a [version comparison bug](https://github.com/ZacSweers/metro/issues/1544) that caused them to incorrectly select a compat module for Kotlin 2.2.20 when running on the Kotlin 2.3.0 final release. This was fixed in 0.9.1.

Some Kotlin releases introduce breaking changes that require a Metro update. Check open Metro PRs for that Kotlin version. The tested versions table below is updated with each Metro release.

## Header Compilation

Starting with Kotlin `2.3.20`, Metro detects `-Xheader-mode` directly. You can compile a library as a header and use that header to compile modules that depend on it. Use the fully compiled library when linking or running the application.

Metro keeps the generated declarations and metadata that downstream modules need to discover contributions and resolve bindings. It defers binding graph validation to full compilation. A successful header build can still have missing bindings or dependency cycles.

JVM tools can also ask the Kotlin compiler to skip method bodies through `JVMConfigurationKeys.SKIP_BODIES`. When the compiler runs Metro's IR extensions in this mode, Metro handles the compilation like a header build.

Kotlin `2.4.0` added `-Xheader-mode-type`. Keep the default, `-Xheader-mode-type=any`, when other modules depend on Metro's generated declarations. Starting with Kotlin `2.4.20`, Kotlin/Native can skip IR generation for modules without inline functions when you pass `-Xheader-mode-type=compilation`. Metro warns when this happens because a FIR-only header can be missing generated declarations and metadata.

## Annotation Defaults in KLIB Dependencies

Kotlin `2.3.0` and `2.3.10` can leave annotation defaults unavailable to compiler plugins when the annotation class comes from a KLIB dependency. Metro keeps these values omitted during annotation comparison. An explicit value might fail to match an equivalent omitted default, including defaults inside nested annotations. This can affect binding lookup and duplicate detection. Source annotation defaults, explicit argument values, and JVM binary defaults remain supported.

We recommend upgrading to Kotlin `2.3.20` or newer. If you're staying on an affected version, supply the values explicitly at every affected annotation use, including nested annotations. Update affected annotation uses in dependencies too and rebuild those binaries.

Kotlin `2.3.0` and `2.3.10` also serialize omitted array arguments as empty arrays, even when their defaults are nonempty. That metadata is indistinguishable from an explicit empty array. Metro can't recover the original default from it. Rebuild affected dependencies with Kotlin `2.3.20` or newer, or supply the array values explicitly before rebuilding.

## IDE Support

The Kotlin IDE plugin bundles its own compiler version. Metro selects the nearest compatible implementation and aims to support stable IntelliJ and Android Studio releases, plus the next IntelliJ EAP.

!!! note "IntelliJ's unusual Kotlin tags"

    IntelliJ sometimes bundles Kotlin versions without a public repository tag, such as `2.3.20-ij253-45`. Regular dev versions, such as `2.3.20-dev-1234`, have a public tag and Maven artifact.

    The IDE artifacts are available in a known Maven repository, but their source commit and position among dev builds can be unclear. Metro first selects the highest available `-dev-***` compatibility implementation for the base version, such as `2.3.20`. It then falls back to other release types, such as stable and beta.

    Please star this issue: https://youtrack.jetbrains.com/issue/KTIJ-37076

!!! note "Android Studio's custom versions"

    Android Studio can report a Kotlin compiler version that has no matching public release. For example, Otter 2 reported `2.2.255-dev-255`, and Panda canaries reported `2.3.255-dev-255`. Metro makes a best-effort selection of the nearest lower compatibility context.

    Please star this issue: https://issuetracker.google.com/issues/474940910

## Tested Versions

[![CI](https://github.com/ZacSweers/metro/actions/workflows/ci.yml/badge.svg)](https://github.com/ZacSweers/metro/actions/workflows/ci.yml)

The following Kotlin versions are tested via CI:

| Kotlin Version  |
|-----------------|
| 2.5.20-dev-8861 |
| 2.5.20-Beta1    |
| 2.5.0-dev-7307  |
| 2.5.0-dev-6460  |
| 2.5.0           |
| 2.4.20-dev-6138 |
| 2.4.20          |
| 2.4.10          |
| 2.4.0-dev-2124  |
| 2.4.0           |
| 2.3.21          |
| 2.3.20          |
| 2.3.10          |
| 2.3.0           |

!!! note
    Versions without dedicated compiler-compat modules will use the nearest available implementation _below_ that version. See [`compiler-compat/version-aliases.txt`](https://github.com/ZacSweers/metro/blob/main/compiler-compat/version-aliases.txt) for the full list.

### IDE Tested Versions

[![IDE Integration Tests](https://github.com/ZacSweers/metro/actions/workflows/ide-integration.yml/badge.svg)](https://github.com/ZacSweers/metro/actions/workflows/ide-integration.yml)

The following IDE versions are tested via IDE integration tests:

| IntelliJ IDEA | Android Studio                   |
|---------------|----------------------------------|
| 2025.3.2      | 2025.3.1.8 (Panda 1 Patch 1)     |
| 2025.3.6.3    | 2025.3.2.6 (Panda 2)             |
| 2026.1.1      | 2025.3.3.6 (Panda 3)             |
| 2026.1.2      | 2025.3.4.7 (Panda 4 Patch 1)     |
| 2026.1.3      | 2026.1.1.8 (Quail 1)             |
| 2026.1.5.2    | 2026.1.2.10 (Quail 2)            |
| 2026.2        | 2026.1.3.7 (Quail 3)             |
| 2026.2.1      | 2026.1.4.7 (Quail 4)             |
| 2026.2.2      | 2026.2.1.8 (Rabbit 1)            |
| 2026.2.3      | 2026.2.2.8 (Rabbit 2)            |
| 2026.2.4      | 2026.2.2.9 (Rabbit 2 Patch 1)    |
| 2026.2.5.1    | 2026.2.2.11 (Rabbit 2 Patch 3)   |
| 2026.3        | 2026.2.3.5 (Rabbit 3 RC 2)       |
| 2026.3.0.1    | 2026.3.1.4 (Stingray 1 Canary 4) |
| 263.8311.100  |                                  |

## Runtime Compatibility

Metro's runtime artifacts target Kotlin languageVersion and apiVersion `2.2`.

## Gradle Compatibility

Metro's Gradle plugin targets Kotlin languageVersion and apiVersion `2.0`.

## What about Metro's stability?

See the [stability docs](stability.md).
