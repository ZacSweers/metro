# Metro Compiler Compatibility Layer

This module provides a compatibility layer for Metro's compiler plugin to work across different Kotlin compiler versions. As the Kotlin compiler APIs evolve and change between versions, this layer abstracts away version-specific differences.

This artifact is published and is also shaded into Metro's compiler plugin. Consumers that need the compatibility layer directly can depend on it:

```kotlin
implementation("dev.zacsweers.metro:compiler-compat:<metro-version>")
```

## Overview

The Kotlin compiler plugin APIs are not stable and can change between versions. Some APIs get deprecated, renamed, or removed entirely. This compatibility layer provides a uniform interface (`CompatContext`) that Metro's compiler can use regardless of the underlying Kotlin version.

The module builds with the [Kotlin Compiler Plugin DevKit](https://github.com/Kotlin/compiler-plugin-dev-kit). The DevKit compiles the same sources against every supported Kotlin version and packs the per-version classes into a single jar.

## Supertypes of generated graphs

Metro adds supertypes while creating its own nested declarations and graphs supplied through `MetroFirDeclarationGenerationExtension`. An independently registered FIR plugin can also generate a nested `@DependencyGraph`. Metro never receives that plugin's declaration generation context. The compatibility adapter keeps Kotlin's deprecated `computeAdditionalSupertypesForGeneratedNestedClass` callback for these graphs so their contributed interfaces remain visible to Kotlin callers. [KT-68133](https://youtrack.jetbrains.com/issue/KT-68133) doesn't provide a replacement for adding supertypes to another plugin's declarations.

## IDE Plugin

The Kotlin IDE plugin bundles its own compiler copy. It reports Kotlin versions that have no public repository tag, such as `2.3.20-ij253-45` or Android Studio's synthetic `2.3.255-dev-255`. The DevKit keeps the IDE build mappings.

### Prerelease Mappings

Beta and RC releases rank above every dev build of the same base version, so a version check against a dev-build threshold treats a prerelease as newer than dev builds it doesn't actually contain.

`prerelease-mappings.txt` maps each Beta and RC of an in-flight base version to the dev build its release branch forked from on master. Version checks then compare against that branch point. `fetch-prerelease-kotlin-versions.py` regenerates the file from the tags in `JetBrains/kotlin` and drops the entries once the base version ships stable.

The DevKit picks the compat classes on its own and never selects a dev variant for a prerelease, so these mappings only affect version comparisons.

## Adding Support for New Kotlin Versions

1. Update the Plugin DevKit to its latest version
2. Add a `split` for the new version in [build.gradle.kts](build.gradle.kts) if its APIs differ from the versions below it.
3. Implement the version-specific members in the new pre/post source set, based on the APIs available in that range.
4. Run the compiler tests against the new version with its `k<version>Test` task.

## Development Notes

- Include docs explaining version-specific behavior
- Test thoroughly with the target Kotlin version before releasing
- Keep implementations focused and minimal - avoid adding version-specific extensions beyond what's necessary for `expect/actual`
