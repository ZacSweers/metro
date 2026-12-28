# Hilt Interop Notes

Internal notes for Metro's Hilt interop implementation. User-facing docs live in [`docs/interop.md`](../interop.md#hilt).

## Goal

`metro { interop { hilt {} } }` lets a Metro graph merge Hilt declarations that target the same logical scope:

- `@InstallIn(<component>) @Module` contributes its `@Provides` declarations as a binding container.
- `@InstallIn(<component>) @EntryPoint` contributes the entry point interface as a graph supertype.

The Hilt layer only discovers and translates Hilt metadata. Metro's normal contribution pipeline still owns nested contribution generation, hint emission, supertype merging, binding-container processing, replacements, exclusions, and IR graph validation.

## Main Files

- `compiler/.../hilt/HiltSymbols.kt`: Hilt `ClassId`s, FIR predicates, standard component IDs, and canonical component scopes.
- `HiltComponentScopeMapping` maps components to scopes and discovers source declarations annotated with `@InstallIn`. It also resolves scopes on user-defined `@DefineComponent` interfaces.
- `compiler/.../hilt/HiltAggregatedDepsScanner.kt`: parses compiled Hilt `@AggregatedDeps` markers from `hilt_aggregated_deps`.
- `compiler/.../hilt/HiltFirDeclarationExtension.kt`: emits contribution hints and contribution targets for in-round Hilt modules and entry points.
- `HiltCompilerExtension` registers the Hilt hooks when interop is enabled.
- `HiltSessionComponent` shares discovery across the FIR generators and checkers. It publishes module IDs, entry point IDs and marker names to `HiltContributions` for IR.
- `compiler/.../api/fir/MetroFirDeclarationGenerationExtension.kt`: exposes `getContributionTargets()` so interop layers can ask Metro to generate the same nested contribution type as `@ContributesTo`.
- `ContributionProvider` supplies binding containers and supertypes for a scope.
- `ContributedInterfaceSupertypeGenerator` asks the Hilt provider whether a binary hint matches the graph’s scope.
- `compiler/.../fir/generators/ContributionsFirGenerator.kt`: generates nested contribution interfaces for extension-provided `ContributionTarget`s.

## Discovery Paths

There are two broad inputs.

In-round source:

- `HiltComponentScopeMapping.inRoundInstallIns` scans source classes annotated with `@InstallIn`.
- Modules emit hints and are later handled as binding containers because `hilt {}` also enables Dagger annotation interop.
- Entry points emit hints and `ContributionTarget`s. Metro generates a nested `MetroContributionTo<Scope>` interface that extends the entry point, matching native `@ContributesTo` behavior.

Compiled classpath metadata:

- Hilt's processor writes `@AggregatedDeps` markers.
- Automatic discovery uses the `HiltMarkers` artifact transform to track marker membership and target components. The Kotlin compile task consumes the per-artifact summaries.
- With `declarations(...)`, the compiler derives direct and wrapper marker names from source names. It records lookups for absent markers too. An empty selection disables marker discovery. Local declarations and Metro hints use their usual paths.
- `HiltAggregatedDepsScanner` parses marker fields into component, module and entry point class IDs. It records missing types so restoring a class can update the graph even when the marker stays unchanged.
- Hilt can publish a wrapper for an internal module and name the original in `replaces`. Metro verifies that the wrapper includes the original before replacing both.
- FIR queries the session component directly. Metro calls `snapshotForIr()` after annotation resolution so IR can merge graphs that never ran a FIR query.

## Internal entry points

Hilt can generate a public Java wrapper that extends an internal Kotlin entry point. When Kotlin creates a fake override for an inherited accessor, it can copy the internal dispatch receiver onto the graph and its implementation. Strict IR verification rejects that receiver before Metro runs its IR generators.

FIR reserves candidate accessor names before it knows the merged supertypes. It generates an abstract override only for a wrapper the graph actually inherits. The override preserves the return type and qualifier annotations and appears on the graph in JVM bytecode. An existing declaration on the graph takes precedence. Graphs with `@MergeContributionsInIr` still implement the wrapper directly on the generated implementation.

## Component Scope Mapping

The built-in Hilt component mapping is:

- `SingletonComponent` -> `@Singleton`
- `ActivityRetainedComponent` -> `@ActivityRetainedScoped`
- `ActivityComponent` -> `@ActivityScoped`
- `ViewModelComponent` -> `@ViewModelScoped`
- `FragmentComponent` -> `@FragmentScoped`
- `ServiceComponent` -> `@ServiceScoped`
- `ViewComponent` -> `@ViewScoped`
- `ViewWithFragmentComponent` -> `@ViewScoped`

For user-defined `@DefineComponent` interfaces, Metro looks for an annotation on the component whose annotation class is itself annotated with `@Scope`. The `parent` argument is intentionally not used to derive Metro graph-extension relationships.

This mapping is an aggregation key mapping. It does not make `@FeatureScoped` equal to `@SingleIn(FeatureScoped::class)` for binding scope validation. If Hilt module bindings are scoped with the concrete Hilt scope annotation, the Metro graph must also carry that concrete annotation.

## FIR Resolution Notes

Do not rely on `lazyResolveToPhase` from these compiler extensions. In compiler mode it is not a general way to force annotation resolution, and using it from the wrong phase can create re-entry problems.

The working pattern here is:

- Read raw `fir.annotations` when the code needs all annotations on an in-round symbol. `resolvedCompilerAnnotationsWithClassIds` can be cached before every annotation is resolved.
- Use `toAnnotationClassIdSafe(session)` so both resolved and unresolved annotation forms work.
- For `@InstallIn` class-array arguments, use the `installInComponents(...)` helpers with either a `MetroFirTypeResolver` or `TypeResolveService`.

## Cache Invariant

The CLI shares the `@InstallIn` scan within a FIR session. The IDE repeats it because more symbols can become available after the previous read.

`HiltComponentScopeMapping` caches resolved scopes for the session. A user-defined `@DefineComponent` may still be missing its annotations during an early FIR query. A later query can retry that lookup before IR receives the results.

## Hint Modes

FIR hint generation calls `HiltFirDeclarationExtension.getContributionHints()` and supports cross-module Metro-only Hilt interop for modules and entry points.

IR hint generation only visits classes with Metro contribution annotations, so plain Hilt classes do not get Metro hints in that mode. Cross-module Hilt-only inputs are still supported through Hilt's `@AggregatedDeps` markers. Same-module inputs are handled by the in-round scan.

Box tests for cross-module Metro-only Hilt inputs should set `// GENERATE_CONTRIBUTION_HINTS_IN_FIR`. `ContributionProvidersBoxTest` enables this by default.

## Tests

- `WITH_HILT`: adds `hilt-core`.
- `ENABLE_HILT_INTEROP`: enables Metro Hilt interop and implies `WITH_HILT`.
- `HILT_DECLARATION`: selects an upstream Hilt declaration by source name. Repeat it for each declaration.
- `ENABLE_HILT_KSP`: runs Hilt KSP processors, implies `WITH_HILT`, and also enables Dagger KSP.
- `GENERATE_CONTRIBUTION_HINTS_IN_FIR`: needed for cross-module Metro-only Hilt tests.

`Ksp2AdditionalSourceProvider` loads all `dagger.hilt.processor.*` KSP processors for `ENABLE_HILT_KSP`. Loading only `AggregatedDepsProcessor` is not enough because Hilt's processors coordinate validation across multiple processors.

The compiler tests load the bundled Hilt service through the same registration code as the Gradle plugin.

## Current Limitations

- `@TestInstallIn` and `@CustomTestApplication` are not supported.
- `@DefineComponent.parent` is not used to derive Metro graph-extension relationships.
- There is no `EntryPointAccessors` equivalent; cast the graph to the entry-point interface.
- `AggregatedDeps.componentEntryPoints` is ignored.
- A custom `@DefineComponent` without a `@Scope` annotation is skipped without a diagnostic.
- Hilt component generation from `@HiltAndroidApp` is not consumed.
