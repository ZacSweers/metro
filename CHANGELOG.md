Changelog
=========

**Unreleased**
--------------

### New

#### Moving a graph extension to its own dependency graph

If you want a graph extension's module to compile in parallel with its parent's module, you can move the extension to a standalone `@DependencyGraph`. The tricky part is figuring out which bindings the extension gets from its parents.

The new experimental `generate<Target><Compilation>MetroGraphDependencies` Gradle task reads Metro's graph reports and generates an interface for those bindings. This command enables reports and generates the interface for `LoggedInGraph`.

```bash
./gradlew :app:compileKotlin --rerun :app:generateMainMetroGraphDependencies --graph=LoggedInGraph -Pmetro.reportsDestination=metro
```

If `LoggedInGraph` uses a `Clock` from `AppGraph`, the generated `LoggedInGraphDependencies` interface includes a `Clock` accessor. Have `AppGraph` implement the interface, then pass it to the new graph's factory as an `@Includes` parameter.

- **[IDEA]** Once you've generated a dependencies interface for a graph extension, invoke **Convert graph extension to standalone graph** on the extension. The IDE plugin updates the graph, its factory and the parent graphs. You'll still need to update the call sites.

See the [conversion guide](https://zacsweers.github.io/metro/latest/graph-analysis#generating-graph-dependencies-interfaces) for the full example.

#### [**[MEEP-2341]**](https://github.com/ZacSweers/metro/discussions/2341) Reporting binding overrides in graph extensions

By default, if a graph extension provides a binding that it already inherits from a parent graph, the child's binding then [overrides that inherited binding](docs/dependency-graphs.md#overriding-inherited-bindings) in the child graph. This can be undesirable behavior for some though, so this release introduces a new experimental `parentBindingOverrideSeverity` option in your buildscript to allow configuring this behavior.

```kotlin
@OptIn(ExperimentalMetroGradleApi::class)
metro {
  parentBindingOverrideSeverity.set(DiagnosticSeverity.WARN)
}
```

With `WARN`, the compiler and the IDE report `Metro/ParentBindingOverride` on the extension's binding. Use `ERROR` to fail the build (this would also match Dagger's behavior). The check is off by default (`NONE`).

### Enhancements

- **[Compiler]** Graph metadata JSON now omits empty roots and extensions, zero counters, and optional fields that match their defaults. Scripts that read the JSON directly should treat missing counters as zero.
- **[Compiler]** Metro now respects Kotlin's `-Xheader-mode` and `JVMConfigurationKeys.SKIP_BODIES`. It defers binding graph validation to full compilation and warns when a FIR-only header may be missing generated declarations.
- **[FIR]** FIR contribution hints skip the `@GraphExtension` scan on unrelated edits unless a Metro extension or a Kotlin plugin other than serialization registers a declaration generator.
- **[FIR]** Starting with Kotlin `2.5.20-dev-7612`, top-level function injection no longer causes incremental builds to recompile files that only use `@Inject` on classes, constructors, or members.
- **[FIR]** Add supertypes when generating graph companions, Circuit factories and graphs supplied by Metro extensions.
- **[FIR]** Starting with Kotlin `2.5.20-dev-8861`, other compiler plugins can add members to Metro's generated graph companions.
- **[FIR/IR]** The generated constructor for an injected top-level function now matches the function's visibility. This lets Metro generate slightly more efficient code by calling the constructor directly when the graph can access it.
- **[IR]** `Metro/MissingBinding` now points out when a direct graph extension declares the requested binding.
- **[IR]** On JVM builds with IR-generated classes and annotation tracking, a private body edit in the requested class no longer forces a graph to recompile solely because it uses a qualified default argument.
- **[IR]** Build `Map<K, Provider<V>>` on demand for direct requests.
- **[IR]** Allocate fewer graph shards by filling gaps left by dependency cycles and provider adapters.
- **[IR]** When `parallel-threads` is enabled, Metro now analyzes the graphs of all roots in a module together. Graphs at the same depth can run in parallel across roots.
- **[IR]** Omit the ID and dispatch check from switching providers with one binding.
- **[IR]** Skip redundant provider fields for constructor arguments in switching providers.
- **[IR]** Switching providers now skip redundant provider fields for arguments passed by value to `@Provides` methods.
- **[IR]** Don't copy a `Provider` reference into a second graph field for an `@Binds` alias.
- **[IR]** Split large binding expressions into smaller getters so ART and HotSpot can optimize them.
- **[IR]** Metro now allocates fewer objects for scoped bindings when creating graphs with switching providers enabled.

    ```text
    Before (3 caches, 3 switching providers)
      Cache<A> --> SwitchingProvider(graph, 0)
      Cache<B> --> SwitchingProvider(graph, 1)
      Cache<C> --> SwitchingProvider(graph, 2)

    After (3 caches, 1 switching provider)
      Cache<A>(0) ──┐
      Cache<B>(1) ──┼──► SwitchingProvider(graph)
      Cache<C>(2) ──┘
    ```

- **[IR/IC]** Allow the compiler to skip recompiling a graph after a private edit in the same file as a local `@Inject` class when `generateClassesInIr` is enabled.
- **[Runtime]** `runtime`, `runtime-coroutines`, `metrox-android`, `metrox-viewmodel`, and `metrox-viewmodel-compose` now each ship an Android Baseline Profile.
- **[compat]** Add support for Kotlin `2.5.20-Beta1`.
- **[compat]** Move Kotlin 2.5.20 dev support from `2.5.20-dev-6103` to `2.5.20-dev-8861`.
- **[compat]** Use Kotlin's declaration filters for FIR lookups in top-level function injection, contribution discovery, Circuit and Hilt starting with Kotlin `2.5.20-dev-7612`.
- **[compat]** Use Kotlin's `PluginTypeResolver` to resolve types in the declaring class's scope starting with Kotlin `2.5.20-dev-7612`.

### Fixes

- **[core]** Fix a bug where classes using Anvil's `@ContributesMultibinding` or a custom `@ContributesIntoSet` annotation still required `@Inject` even with `contributesAsInject` enabled.
- **[core]** `contributesAsInject` no longer treats Dagger's `@ElementsIntoSet` or `@IntoMap` as `@Inject`.
- **[core]** Report a `Metro/MultibindingConflict` error when `@Multibinds` declarations for the same set or map disagree on `allowEmpty`. Omitting `allowEmpty` is equivalent to setting it to `false`.
- **[Compiler]** Fix graphs overwriting each other’s reports when names differ only by dots, underscores or hyphens.
- **[Compiler]** Keep separate trace files for FIR sessions and IR fragments that share a module name. Trace filenames now end in `-<index>.perfetto-trace`.
- **[Compiler]** Keep log and lookup entries from every session and fragment in a compilation.
- **[Compiler]** Fix a crash when the IDE reported a different Kotlin version. Metro ignored `compiler-version` and `compiler-version-aliases` when creating diagnostics and reading IR annotations.
- **[FIR]** Report an error when an injected top-level function uses `@OptionalBinding` on a parameter without a default.
- **[FIR]** Metro now rejects qualifiers and scopes with `SOURCE` retention. Use `BINARY` or `RUNTIME` so Metro can read them during incremental builds and across modules.
- **[FIR]** Fix a compiler crash when a factory inherits a method that returns a generic graph.
- **[FIR]** Fix a crash when a graph extension and its contributed factory share multiple scopes.
- **[FIR]** Fix a scope or other class reference in a contribution annotation resolving to a Kotlin default import, like `kotlin.Result`, when a declaration or explicit import in the file has the same name.
- **[FIR]** Metro incorrectly marked the generated `invoke()` method for injected composable functions with `@Stable`. It now uses `@NonRestartableComposable`.
- **[FIR]** Pick up Circuit and Hilt contributions that become visible after the IDE first queries a module.
- **[FIR]** Fix `SUPERTYPE_APPEARS_TWICE` when a graph's companion object already implements its factory interface.
- **[FIR]** Fix missing bindings when a contribution uses a nested type alias for its scope.
- **[FIR]** Fix missing bindings when a generic graph's factory inherits its creation method from a nested interface.
- **[FIR]** Fix a crash when Dagger's `@BindsOptionalOf` returns `Optional<*>` or `Optional<T>`.
- **[FIR]** Fix false positives in `INLINABLE_PROVIDES_WARNING` for scoped providers.
- **[FIR]** Fix an `INTERFACE_WITH_SUPERCLASS` error when a graph excludes a nested binding container.
- **[FIR]** Fix a compiler crash when a class inherits injected members from a generic ancestor.
- **[FIR/Circuit]** Report duplicate Circuit factory names when `generateClassesInIr` is enabled.
- **[FIR/IR]** Injected top-level functions now support default arguments for missing dependencies. Metro keeps unnamed context parameters with the same raw type distinct.
- **[FIR/IR]** Keep separate contributions when generated provider names collide or two scopes have the same short name.
- **[FIR/IR]** Fix a missing map key error when a property declares `@IntoMap` and its getter declares the key, or vice versa.
- **[FIR/IR]** Fix a duplicate JVM signature for `@Inject fun members()`.
- **[FIR/IR]** Metro now converts Anvil's `rank` to a priority when Anvil interop is enabled in the module that compiles the contribution. The graph module's interop setting no longer affects that priority.
- **[FIR/IR/IC]** With contribution hints disabled, graphs now pick up new local contributions to their scopes on incremental builds.
- **[FIR/IR/interop]** Fix strict IR verification for graphs that use Hilt wrappers around internal entry points and modules.
- **[FIR/IR/interop]** Support replacements of Hilt modules that use a generated public wrapper.
- **[FIR/IR/interop]** Update graphs when a missing Hilt component or entry point becomes available without changes to its aggregation metadata.
- **[FIR/IR/interop]** Update graphs when a custom Hilt component changes scope during an incremental build.
- **[IR]** Allow graphs with IR class generation enabled to load provider factories from dependencies that use FIR class generation.
- **[IR]** Fix an IR validation error when injecting a private top-level function without default arguments.
- **[IR]** Changing a qualifier’s default value now recompiles graphs that use it to choose between an injected binding and a default argument, including across JVM modules.
- **[IR]** Metro now uses the type arguments of an `@Includes` parameter when resolving its accessors. For example, `@Includes dependencies: Dependencies<String>` supplies a `String` through `val value: T` on `Dependencies<T>`.
- **[IR]** Fix missing entries from generic binding containers in nullable `@Multibinds` sets and maps.
- **[IR]** Fix warnings on declarations from compiled libraries failing the build even when configured as warnings.
- **[IR]** Fix a compiler crash when Metro splits initialization for a generic graph across methods.
- **[IR]** Fix invalid IR when Metro shards a generic graph.
- **[IR]** Fix cross-package calls to protected providers, protected constructors and Java package-private declarations.
- **[FIR/IR/Circuit]** Fix a `ClassCastException` when injecting a `Map` or `Lazy<*>` into a `@CircuitInject` class.
- **[FIR/IR/Circuit]** Circuit factories now call the secondary constructor marked `@Inject` when a class has one.
- **[FIR/IR/Circuit]** Check only the injected constructor of a `@CircuitInject` class. Circuit factories now accept injected dependencies named `screen` or `factory` and match screen and navigator arguments by type.
- **[IR/interop]** Fix Hilt entry points leaking into graphs with similarly named scopes such as `Feature.Scope` and `Feature_Scope`.
- **[IR]** Fix a `ClassCastException` when a sharded graph creates a graph extension.
- **[IR]** Fix a compiler crash when a sharded graph exposes a factory input or a parent graph's binding as a `javax.inject.Provider`.
- **[IR]** Fix graphs exceeding `keysPerGraphShard` when a binding needs both Metro and `javax.inject` providers.
- **[IR]** Fix a compiler crash when an unwrapped map key uses its default value.
- **[IR]** Ignore Dagger's `@BindsOptionalOf` when Dagger interop is disabled so Metro generates the graph accessor.
- **[IR]** Report duplicate bindings instead of crashing when two accessors on the same `@Includes` input supply the same binding, such as `Lazy<T>` and `T`.
- **[IR]** Fix a `ClassCastException` when a generated factory uses a default value for a `Provider<T>`, `Lazy<T>` or `Provider<Lazy<T>>` constructor parameter.
- **[IR]** Default arguments in `@Inject` constructors can now refer to earlier `Provider` and `Lazy` parameters.
- **[IR]** Fix default arguments on suspending `@Provides` functions.
- **[IR]** Fix a regression (from 0.10.3!) that could rebuild an `@AssistedFactory` and its delegate on every direct request.
- **[IR]** Fix a crash during graph creation when multiple assisted factories create the same type and the graph exposes one factory through a provider.
- **[IR]** Fix a crash when an assisted class depends on one of its own factories and several factories create that class.
- **[IR]** When an assisted class depends on a graph extension, each `create()` call now creates a fresh extension. Closing one product's extension no longer leaves the next product with a closed graph.
- **[IR]** Fix a compiler crash when multiple suspend assisted factories create the same type with a suspend dependency.
- **[IR]** Fix duplicate text in the error message for a factory with multiple abstract methods.
- **[IR]** Warn when Metro corrects a parameter qualifier that Kotlin recorded incorrectly in a KLIB.
- **[IR]** Split map and set builders with more than 64 entries into helper methods to avoid JVM method size errors. Set `multibinding-chunk-size` to `0` to disable chunking.
- **[IR]** Fix missing bindings when Java graph accessors or Java constructors injected by Dagger request a multibound `Set` or `Map`. Previously these could get interpreted as `MutableSet` or `MutableMap`.
- **[IR]** Fix a `ClassCastException` when a class implements `javax.inject.Provider` of itself and is bound to another interface. For example, given `class SystemClock : Clock, javax.inject.Provider<SystemClock>`, requesting `Clock` caused Metro to cast the `SystemClock` instance to `dev.zacsweers.metro.Provider` and invoke it. The graph now returns the clock directly.
- **[IR]** Fix a compiler crash when a graph exposes a generic `@GraphExtension.Factory` such as `ChildGraph.Factory<String>`.
- **[IR]** Fix a compiler crash when a graph extension requests a scoped injectable from a generic parent.
- **[IR]** Fix a bug where Metro could use more threads than `parallel-threads` allowed when the Kotlin compiler ran inside another `ForkJoinPool`.
- **[IR]** Fix a compiler crash when runtime tracing is enabled on a sharded graph.
- **[IR]** Preserve individual priorities when a class in another module repeats `@ContributesBinding` or `@ContributesIntoMap` in the same scope. This fixes false duplicate binding and map key errors.
- **[IR]** Fix a false `SuspiciousUnusedMultibinding` warning for collections declared with `@Multibinds`.
- **[IR]** Fix `@IntoSet` contributions to `Set<Set<T>>` when the graph also declares a `Set<T>`.
- **[IR]** Fix false duplicate binding errors when a dynamic graph replaces a binding.
- **[IR]** Metro now reports a duplicate map key when a graph extension reuses the key of a scoped `@IntoMap` entry from its parent, including an implicit `@ClassKey`. Previously, the code compiled and the extension's map silently kept the parent's value.
- **[IR]** Make an `@Includes` input available to the graph and its extensions even when the input declares no accessors.
- **[IR]** Omit defaulted annotation arguments from diagnostics. For example, a bare `@Tagged` qualifier now appears as `@Tagged` instead of `@Tagged(<null>)`.
- **[IR]** Fix scoped dependencies getting separate instances when they're only reachable through a `@Provides` function returning a map of providers.
- **[IR]** Fix missing bindings when a child graph requests a scoped map of providers from its parent.
- **[IR]** Fix missing bindings inherited by a contributed interface when Metro generates graph classes in IR.
- **[IR]** Dynamic graphs and their factories now see contributions declared later in the same module.
- **[IR]** Fix a missing binding error when injecting a `@BindingContainer` that a library uses in a dynamic graph.
- **[IR]** Fix a compiler crash when a graph inherits a provider from a class with injected members.
- **[IR]** Fix a missing binding when an `@AssistedFactory` uses both `@ContributesTo` and `@ContributesBinding` for the same scope with `generateClassesInIr` enabled.
- **[IR]** Fix `createDynamicGraph()` throwing `UnsupportedOperationException` in a contributed class's default constructor argument.
- **[IR]** Fix a compiler crash for dynamic graphs with many contributions.
- **[IR]** Fix nested graph creation calls throwing `UnsupportedOperationException` at runtime.
- **[IR]** Report an error when an injection recurses indefinitely, such as `Node<T>` requesting `Node<List<T>>`. Previously the compiler could run out of memory.
- **[IR]** Fix a compiler crash when a graph extension requests a provider from a generic parent.
- **[IR]** Reject an entry point that extends `Graph<String>` when it contributes to `Graph<Int>`.
- **[IR]** If a parent closes while a graph extension is initializing, suspend creators now wait for the extension’s cleanup before reporting failure.
- **[IR]** Fix generated `@Provides` factories that exposed `Map<K, Provider<V>>` as `Map<K, V>`.
- **[IR]** Fix missing scoped entries from generic binding containers in a graph extension’s sets and maps.
- **[IR]** Fix missing bindings for providers inherited from generic graph supertypes.
- **[IR/JS]** Fix an `IrPropertySymbolImpl is already bound` crash when a multibinding initializer and another property in the same graph shard have the same name.
- **[IR/JS]** Fix a Kotlin/JS compiler crash when a generic `@Inject` constructor or `@Provides` function takes a function provider such as `() -> T`.
- **[IR/IC]** Fix a JS and Wasm incremental build failure when a contribution changes scopes.
- **[IR/IC]** Recompile graphs when a map key uses an annotation default that changes in a dependency.
- **[IR/IC]** Recompile graphs that use `@MergeContributionsInIr` when a contributed interface or one of its parents gains or loses an accessor.
- **[IR/IC]** Fix an `AbstractMethodError` after adding an accessor to a `@GraphExtension` in `main`. Incremental builds now regenerate the extension implementation in graphs that use it from `test`.
- **[IR/IC]** Fix an `AbstractMethodError` when a graph extension gains an accessor after an unrelated edit with `generateClassesInIr` disabled.
- **[IR/IC]** Fix stale bindings after changing `@DefaultBinding` on a type with multiple implementations.
- **[IR/IC]** Pick up new bindings in nested binding containers, dynamic graph inputs and containers supplied by another module.
- **[IR/IC]** Recompile graphs when the type of an injected method parameter changes in another module. Kotlin 2.4.0 and later also detect changes to qualifier arguments.
- **[IR/IC]** Recompile graphs when a Dagger `@BindsOptionalOf` method in another Metro module changes its return type or qualifier, including when a graph extension inherits the binding.
- **[IR/IC]** Recompile graphs when a constructor parameter with a default value gains or loses a matching binding.
- **[IR/IC]** Fix an `AbstractMethodError` after adding an inherited accessor to an interface contributed to a graph extension. Incremental builds now regenerate the child implementation.
- **[IR/IC]** Fix a `NoSuchFieldError` after an injected object becomes a class. Incremental builds now resolve the binding again.
- **[IR/Circuit]** Fix a `ClassCastException` when generated Circuit factories pass `dagger.Lazy` or `javax.inject.Provider` to `@CircuitInject` classes and functions.
- **[Gradle/IC/interop]** Recompile graphs when a dependency adds or restores a Hilt `@AggregatedDeps` marker or changes its target components.
- **[Gradle]** Keep Metro's classloader out of compile task cache keys. Previously it would accidentally capture the buildscript classpath in `KotlinCompile` task inputs, causing build cache misses if anything about the buildscript classpath changed even if it was unrelated.
- **[Runtime]** If an `@IntoSet` provider modifies an `@ElementsIntoSet` collection, `Provider<Set<T>>` and traced reads now include those changes, just like direct set requests. If you ever ran into this problem, you were probably having a bad day.
- **[IDEA]** Resolve contribution priorities using the declaring module's Anvil settings and the priorities recorded on compiled bindings.
- **[IDEA]** Fix missing generic contributions and apply their priorities when resolving derived bindings.
- **[IDEA]** Fix missing bindings from compiled libraries that use `generateContributionProviders`, including bindings for internal implementations.
- **[IDEA]** Implementation inlay hints and code vision now appear when new binding data is ready, without reopening the file.
- **[IDEA]** Graph validation no longer reports a duplicate binding when a graph extension declares a binding that its parent gets from an `@Includes` graph. The extension's binding wins, like in the compiler.
- **[IDEA]** Dependency cycle diagnostics now link to each binding in the cycle.
- **[IDEA]** Duplicate map key diagnostics list contributions in source order, matching the compiler.
- **[IDEA]** When an accessor or lifecycle callback requests a suspend binding, the diagnostic now shows how to make the request suspend or defer it.
- **[IDEA]** The IDE now applies all `diagnostic-level` overrides in a module. Previously, only the last one took effect.
- **[IDEA]** Report graph accessors that expose a `@GraphPrivate` binding.
- **[IDEA]** Check provider scopes declared on property getters.
- **[IDEA]** Resolve `@field:` qualifiers on providers and injected properties.
- **[IDEA]** Fix `replaces` hiding a binding outside the replacement’s scope.
- **[IDEA]** Clear stale Metro labels in Find Usages after source edits and graph refreshes.
- **[IDEA]** Fix duplicate providers when a library contributes a binding container to multiple scopes in a graph.
- **[IDEA]** Fix false unused warnings for graph lifecycle callbacks and Dagger’s `@BindsOptionalOf` declarations.
- **[IDEA]** Fix the IDE losing the non-null constraint on `T & Any` in contributions from compiled libraries.
- **[IDEA]** Recognize graph annotation type aliases in the graph browser and the Validate Metro Graph action.
- **[IDEA]** Fix false missing-binding errors on getters annotated with `@get:OptionalBinding`.
- **[IDEA]** Show and validate extensions contributed in the module that creates a dynamic graph.
- **[IDEA]** Fix incorrect derived bindings when modules define the same type with different supertypes.
- **[IDEA]** Invalid Metro options in one module no longer block indexing in other modules.
- **[IDEA]** Keep array component types and dimensions when matching qualifiers and map keys.
- **[IDEA]** Refresh bindings and requests after edits to qualifiers, scopes, map keys or nested annotation defaults.
- **[IDEA]** Refresh generic binding matches when a type argument gains or loses a supertype.
- **[IDEA]** Use the requesting module's annotation defaults, including nested annotations and Java array class literals.
- **[IDEA]** Fix a race that could hide custom map keys from the contribution picker or skip dynamic graph calls during indexing.

### Changes

- **[core]** **One-time upgrade note:** When upgrading to this release, recompile upstream libraries that use contribution priorities. Metro may otherwise miss their priorities and report duplicate bindings or map keys.
- **[core]** If `Feature` and `Feature.Bindings` both contribute to a graph, excluding `Feature` now still keeps `Feature.Bindings`. Previously Metro would sometimes exclude nested classes.
- **[Compiler]** If a script reads metadata dumps, update it to use paths such as `graph-metadata/org/example/AppGraph.kt`. Read accessor names from the JSON report. The raw dump no longer lists them.
- **[Runtime]** Update `androidx.core:core` to `1.20.0`.
- **[Gradle/interop]** We've made some changes to better support incremental builds/compilation with Hilt interop.
  - Configure experimental Hilt interop now with its nested DSL: `metro { interop { hilt {} } }`
  - This introduces a new Gradle artifact transform that caches upstream Hilt metadata per dependency.
    - Use `declarations(...)` to select specific modules and entry points by source name or `enableArtifactTransforms.set(false)` to skip automatic discovery.
  - This deprecates `includeHilt()` and `includeHiltAnnotations` in favor of their properties within the new DSL.
- Test IntelliJ IDEA `2025.3.6.4`, `2026.1.5.3`, `2026.2.6`, `2026.2.7`, `2026.3.1`, and `2026.3.2`.
- Test Android Studio Rabbit 3, Rabbit 3 Patch 1, Stingray 1 RC 1, and Stingray 2 Canary 1.
- Metro now compiles Android modules against Android SDK 37.1.
- Metro now builds with Kotlin 2.5.0. Runtime targets still target Kotlin 2.3.0.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@consp1racy](https://github.com/consp1racy)
- [@eygraber](https://github.com/eygraber)
- [@dimka-sark](https://github.com/dimka-sark)
- [@SebastianHeil](https://github.com/SebastianHeil)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.6.1
-----

_2026-12-02_

### Enhancements

- **[core]** Stop copying and re-sorting each binding's dependencies when ordering the graph.
- **[core]** Store one copy of the encoded type for each unqualified binding key.
- **[FIR]** Skip formatting class and function names for FIR trace events when compiler tracing is disabled.
- **[IR]** Compare shared bindings only once when compiling graph extensions. This cut compile time from 43.5 s to 3.2 s on a 58-class test graph.
- **[IDEA]** The IDE's Plugins dialog and JetBrains Marketplace now list IDEA and core changes and credit contributors.
- **[IDEA]** Opening a second module with the same Metro options now reuses the existing graph index.
- **[IDEA]** Reading cached gutter icons and inlay hints no longer queues extra work for the index.
- **[IDEA]** Look up binding data once per file when drawing inlay hints.
- **[IDEA]** Avoid taking a second snapshot of the same Kotlin type when indexing a plain binding request or a map request.
- **[IDEA]** Stop copying the full batch of pending file edits each time another edit arrives.

### Fixes

- **[core]** Include the graph accessor in missing-binding errors, even when the missing dependency is several constructors deep.
- **[core]** Generated set and map entries now have the same graph keys in the IDE and compiler reports, including entries from libraries.
- **[core]** Set and map entries declared as properties now use the property name in both the IDE and compiler reports.
- **[core]** Report a clear missing binding when a key like `Thing<String, *>` names a generic `@Inject` class. Previously, the compiler reported a missing binding for the class's raw type parameter, and the IDE resolved the key to the class.
- **[core]** Fix unsigned qualifier arguments such as `@Id(4294967295u)` appearing as `-1` in binding keys, reports, and error messages.
- **[Compiler]** Preserve unrelated files when clearing old reports from `reportsDestination`.
- **[FIR]** Limit generated contribution providers to bindings declared for their scope. Previously when a class contributed bindings to multiple scopes, FIR exposed all of them in each scope. Each container now generates providers only for its own bindings.
- **[FIR]** Report abstract properties on `@AssistedFactory` and `@DependencyGraph.Factory` at compile time. Reading one on an assisted factory could throw `AbstractMethodError`.
- **[FIR]** `@ElementsIntoSet` could put lists in a `Set<String>` when a provider returned `Batch<String>` and `Batch<T>` implemented `List<List<T>>`. Metro now reports a compile error. Declare `Set<List<String>>` and return `batch.toSet()`.
- **[FIR/IR]** Fix `@get:` site targets for `@OptionalBinding`.
- **[FIR/IR]** Fix a bug where a provider returning `Map<K, V>?` could supply `null` to a non-null `Map<K, V>` accessor.
- **[FIR/IR]** Fix a JVM compiler crash (`Function has no body`) when a class has overloaded `@Inject` methods such as `accept(Int)` and `accept(String)`.
- **[FIR/IR]** Fix a compiler crash when resolving bindings with star projections such as `Map<String, *>` and `Lazy<*>`.
- **[FIR/IR]** Fix a compiler crash when a graph factory returns a specialized type such as `AppGraph<String>`.
- **[IR]** Record `@Inject` methods in declaration order in library metadata. Sorting them by name could swap two `@Named` arguments of the same type when another module injected the class.
- **[IR]** Fix a `ClassCastException` in generated factories that passed an `@Provides` method's extension receiver or context parameter in the argument slot for the graph.
- **[IR]** Fix `@set:Inject` writing directly to the backing field and skipping the custom setter.
- **[IR]** If a graph already exposed a provided `Map<String, String>`, Metro could reuse it for a `Map<String, () -> String>` accessor. Metro now reports a missing binding for the second accessor.
- **[IR]** Fix a `ClassCastException` when injecting a provided `Map<Class<*>, V>` with `enableKClassToClassInterop` enabled. Metro tried to convert keys that were already Java classes.
- **[IR]** Fix a compiler crash when a generic dependency graph declares a scoped provider.
- **[IR]** Report a missing binding when a graph requests an unbound class with injected members. Previously, Metro could mistake a member injector for a binding for the class and crash during IR generation.
- **[IR]** Fix a `NoSuchMethodError` when `createGraph()` tried to call a suspend function synchronously to get an extension receiver (e.g. `@Provides suspend fun next(): Int` for `@Provides fun Int.twice(): Long`).
- **[IR]** Fix a compiler crash when two `@IntoSet` or `@IntoMap` functions have names with the same hash code, such as `provideAa` and `provideBB`.
- **[IR]** Fix a compiler crash when a graph extension adds an `@IntoMap` entry to a map that its parent graph also contributes to. This happened when the parent's entry was a scoped `@Provides` function using `@ClassKey` with no class argument.
- **[IR]** Fix single-entry set multibindings that allowed mutation on non-JVM targets.
- **[IR]** Fix a compiler crash when a graph extension calls an inherited provider on a generic parent graph.
- **[IR]** Fix graph diagnostics that could go missing when two of them fell back to the same declaration. Their messages are now joined in one report.
- **[IR]** Fix a missing binding error when a compilation requests a qualified `@Inject` class or `@AssistedFactory` both with and without its qualifier. Previously, only the first request resolved.
- **[IR]** Fix a JVM name clash between a graph accessor function such as `fun getFoo(): Foo` and the getter that Metro generates for a shared `Foo` binding. Before, the build failed with "Platform declaration clash" (Kotlin 2.4.10), or the graph class failed to load with `ClassFormatError` (Kotlin 2.4.20).
- **[IR]** Keep the scope on `@Provides` functions in Dagger modules that come from another compilation. Previously, Metro treated these providers as unscoped and created a new instance on every request.
- **[IR]** Fix how error messages such as duplicate binding errors print providers with parameters. The return type no longer wraps to its own line, and context parameters now print before `fun` or `val`.
- **[Gradle]** The hidden dependency check no longer fails because of dependencies that only another source set in the same project uses. For example, adding test fixtures no longer makes the check report `main`'s `implementation` dependencies.
- **[IDEA]** Discard a file snapshot if its worker is canceled while reading it for the IDE index.
- **[IDEA]** After a lookup in the inactive graph browser, unrelated edits no longer trigger an index build.
- **[IDEA]** Selecting a module with Metro disabled no longer triggers index rebuilds in other modules on unrelated edits.
- **[IDEA]** The graph browser now finds graphs annotated through a Kotlin `typealias`. Changing the alias updates the index without an edit to the graph.
- **[IDEA]** When a missing parent interface appears, the graph browser picks up its inherited accessors without an edit to the graph.
- **[IDEA]** Graph accessors that refer to a missing Java class now resolve when the class appears.
- **[IDEA]** Fix false suspend errors in child graphs when a parent's generic binding recursively requests larger types.
- **[IDEA]** Adding an entry to a child graph's map no longer flags scoped entries inherited from the parent as duplicate keys.
- **[IDEA]** Graph validation now reports duplicate map keys when different annotations unwrap to the same value.
- **[IDEA]** A matching generic provider in a dynamic graph's container now overrides a static provider. An exact provider in the dynamic container still wins.
- **[IDEA]** **Go to Metro Binding** on a provider's extension receiver now jumps to the receiver's binding. It used to jump back to the provider itself.
- **[IDEA]** Pinning a graph no longer hides a generic provider's consumers from **Find Usages** or the gutter.
- **[IDEA]** **Select in Metro** now finds the generic provider in the graph browser when it supplies a concrete type.
- **[IDEA]** When graphs specialize an inherited generic parameter differently, its inlay hint now shows the implementation from the pinned graph.
- **[IDEA]** **Find Usages** on a generic provider returning a `Set` or `Map` now includes requests that use it.
- **[IDEA]** In projects without graphs, **Find Usages** no longer lists consumers in modules that can't see the provider.
- **[IDEA]** In projects without graphs, **Find Usages** no longer reports consumers for generic providers when derived bindings are disabled.
- **[IDEA]** Resolve a qualified `@Inject` class or `@AssistedFactory` for a request with no qualifier, like the compiler does. Previously, graph validation reported a missing binding and editor navigation found no binding for the request.

### Changes

- **[core]** Report a new `Metro/MultibindingConflict` error when a `Set` or `Map` key has both a direct binding and multibinding contributions or a `@Multibinds` declaration. Previously, this compiled and Metro silently dropped the contributions, so code that compiled before can now fail.
    ```kotlin
    @DependencyGraph
    interface AppGraph {
      val strings: Set<String>

      // Error: Metro/MultibindingConflict
      @Provides fun strings(): Set<String> = setOf("a")
      @Provides @IntoSet fun b(): String = "b"
    }
    ```
    A graph extension's contributions to a `Set` or `Map` that its parent provides directly are an error too.
    ```kotlin
    @DependencyGraph
    interface AppGraph {
      @Provides fun strings(): Set<String> = setOf("a")
      fun child(): ChildGraph
    }

    @GraphExtension
    interface ChildGraph {
      val strings: Set<String>

      // Error: Metro/MultibindingConflict
      @Provides @IntoSet fun b(): String = "b"
    }
    ```
    A graph extension's own whole `Set` or `Map` still replaces its parent's contributions.
- Test IntelliJ IDEA `2025.3.6.3`, `2026.1.5.2`, `2026.2.5.1`, `2026.3.0.1`, and `2026.3.1 RC`.
- Test Android Studio Rabbit 2 Patch 3, Rabbit 3 RC 2, and Stingray 1 Canary 4.
- **[compat]** Support Kotlin `2.5.0`. Metro retains the Kotlin 2.5 dev adapters used by IntelliJ IDEA 2026.3 and Android Studio Stingray.
- **[compat]** Support Kotlin `2.5.20-dev-6103`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@aglose](https://github.com/aglose)
- [@IlyaGulya](https://github.com/IlyaGulya)
- [@scottjasso](https://github.com/scottjasso)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.6.0
-----

_2026-11-16_

### New

#### [**[MEEP-3124]**](https://github.com/ZacSweers/metro/discussions/3124) Derived bindings

`@Provides` and `@Binds` functions can now have type parameters. One generic provider supplies a binding for every type it fits, so you don't need a separate provider for each type.

```kotlin
@BindingContainer
object Serializers {
  // Provides KSerializer<List<User>>, KSerializer<List<List<String>>>, and so on.
  @Provides
  fun <T> list(element: KSerializer<T>): KSerializer<List<T>> = ListSerializer(element)

  // Reified type parameters work too. This provides a KSerializer for any serializable type.
  @Provides inline fun <reified T> forType(): KSerializer<T> = serializer()
}
```

When a graph needs a type that has no binding of its own, Metro finds a generic provider whose return type matches and infers its type arguments. Here, a request for `KSerializer<List<User>>` calls `list(forType<User>())`. A binding that you declare for the exact type always wins over a generic one.

This is experimental and off by default. Turn it on with `metro { enableDerivedBindings.set(true) }`.

See the [derived bindings docs](docs/derived-bindings.md) for more info. Please share feedback on the MEEP!

#### [**[MEEP-2929]**](https://github.com/ZacSweers/metro/discussions/2929) Graph lifecycle callbacks

This release introduces experimental support for graph lifecycle callbacks. Graph lifecycle callbacks allow you to define functions that are called when a graph is initialized or closed. This can be useful for performing cleanup or other tasks when a graph is no longer needed.

A graph that implements `CloseableGraph` can annotate functions with `@OnGraphInit` and `@OnGraphClose`. Metro invokes them at the corresponding lifecycle events, injects their parameters, and generates `close()` implementations.

With suspend provider support, callbacks can suspend and implement `SuspendCloseableGraph` instead.

See [graph lifecycle](docs/dependency-graphs.md#graph-lifecycle) for more info. Please share feedback on the MEEP!

#### Experimental companion blocks support

This release adds experimental support for companion block `@Provides` functions and properties on Kotlin `2.5.0-Beta1` and later. See [companion-block configuration](docs/installation.md#companion-blocks).

**Note this feature is experimental in both Metro *and* Kotlin itself.**

### Enhancements

- **[FIR]** Report an error on generic classes annotated with `@ContributesBinding` annotations unless derived bindings are enabled. Note that `@ContributesIntoSet` and `@ContributesIntoMap` are always prohibited on generic classes.
- **[IR]** Generate fewer classes for `@Includes` dependencies.
- **[IR]** Generate fewer provider fields in graphs with dependency cycles. Previously, bindings used by a cycle-breaking binding were accidentally counted twice and always resulted in a shared provider field.
- **[Runtime]** Map multibinding providers such as `Provider<Map<K, V>>` and `Provider<Map<K, Lazy<V>>>` now only copy their result map once per call.

### Fixes

- **[FIR]** Fix Metro's FIR extensions using unsynchronized lazy values in IDE mode, where the IDE analyzes code on several threads at once. 
- **[FIR]** Stop a single-threaded compilation from turning off thread-safe lazy values for other compilations running in the same Kotlin daemon.
- **[FIR]** Fix `inline` `@Provides` declarations that are already `@PublishedApi internal` getting a warning to add `@PublishedApi`. The warning still applies when a containing class is `internal` without `@PublishedApi`.
- **[FIR]** Fix the duplicate check for multibinds annotations, which read the assisted annotation's slot. A declaration with two multibinds annotations, such as Metro's and Dagger's `@Multibinds`, now fails with "Multiple multibinds annotations found" during FIR analysis. It previously failed later in IR.
- **[FIR/IR]** Fix contributed `@Inject` classes skipping declared and inherited member injection when `generateContributionProviders` is enabled.
- **[FIR/IR]** Fix dependency graphs with a user-declared `companion object` failing to compile or to call their generated creator, such as `AppGraph.create()`. User-declared `factory(...)` overloads in these companions now work. A user-declared no-arg `factory()` that clashes with the generated one now reports an error.
- **[IR]** Fix anonymous objects with suspend members in injected constructor defaults causing compiler crashes or incorrect JVM bytecode.
- **[IR]** Fix dynamic graphs missing `internal` contributions from friend compilations (such as `main` contributions used by tests).
- **[IR]** Fix an `Unknown file` compiler crash when a contribution's `@Origin` references a compiled class.
- **[IR]** Better reuse provider instances across repeated graph accessor and unscoped consumer requests. 
  - Converted provider accessors and constructor parameters reuse their wrappers (i.e. different types of `Provider` types). Canonical providers used only to initialize one cached conversion can be inlined.
  - Repeated requests for multibinding providers reuse their providers. A `Provider<Map<K, Provider<V>>>` returns the same map of entry providers on each invocation, like Dagger.
  - Unscoped values still create a fresh instance on each provider invocation.
  - Note that this results in more fields to allow reuse, in exchange for less allocations at runtime. If you have any issues, please file an issue with details. you can force these to just be getters instead via temporary compiler option in the meantime via `metro { compilerOptions.put("force-provider-getters", "true") }`
- **[IR]** Fix JVM compilation failures when nested `@GraphExtension` implementations would produce class file names longer than 255 bytes.
- **[IR]** Fix `@GraphPrivate @Binds` declarations leaking into graph extensions. Child graphs now resolve their own bindings or report a missing binding when the parent's alias is private.
- **[IR]** Fix a compiler crash when a graph extension reads a `@Binds` alias whose `@GraphPrivate` source is unscoped. Also fix a crash when that source is a `@Binds` alias of an unscoped binding that an ancestor graph builds too.
- **[IR]** Fix eager reads of included dependency accessors when graph extensions request `Provider` or `Lazy` values.
- **[IR]** Fix missing graph references in getter-only shards when accessing included dependencies.
- **[IR]** Fix graphs creating new providers every time a `Map<K, Provider<V>>` is requested. The graph now stores one map of entry providers and returns it on every read.
- **[IR]** Fix a `ClassFormatError` when a contributed `@Binds` extension property or function shares a name with a graph accessor.
- **[IR]** Fix an internal compiler error replacing a missing-binding error when another binding in the graph has an error type.
- **[IR]** Fix the invalid assisted injection error naming the injection site as `null` when the request has no declaration to name.
- **[IR]** Fix a compiler crash for map multibindings with two or more entries whose values are maps, such as `Map<String, Map<String, Int>>`, when the map is requested through a `Provider`.
- **[IR]** Fix suspend `@Provides` functions requested as a `SuspendProvider` retaining the whole graph. Their generated provider lambdas now capture only what the provider's factory would hold. Provider lambdas that wrap an `@Includes` accessor also stop retaining the graph and capture only the included instance.
- **[IR/IC]** Fix consumer graphs retaining stale scopes on Kotlin <`2.4.0` after an injected class in another module gains or loses a scope annotation.
- **[IR/interop]** Fix an issue with Dagger-processed providers/constructors with default parameters with their generated factory. Previously, Metro would treat the source function's parameter as optional if it had a default value and not reconcile that correctly with Dagger's generated factory (which would not propagate that default since Dagger uses a different mechanism for optional bindings).
- **[Runtime]** Fix `Provider<Set<T>>` throwing `IllegalStateException: Codegen error? Duplicates in the provider list` when two contributions have equal providers, such as two `@Binds @IntoSet` aliases of bound instances with equal values.
- **[Runtime]** Fix scoped providers that recursively invoke themselves accepting two equal but distinct instances. `DoubleCheck` compares the instances by identity, like Dagger, and throws if they differ.

### Changes

- **[compat]** Support Kotlin `2.5.20-dev-4223`.
- Test Kotlin `2.5.0-RC`.
- Test IntelliJ IDEA `2026.2.4` and `2026.3` stable.
- Test Android Studio Rabbit 2 stable and Patch 1.
- Test Android Studio Rabbit 3 canaries (Canary 3).

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@aglose](https://github.com/aglose)
- [@falqadi](https://github.com/falqadi)
- [@hossain-khan](https://github.com/hossain-khan)
- [@kevinguitar](https://github.com/kevinguitar)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.5.2
-----

_2026-11-03_

### Fixes

- **[FIR]** Fix compat with Kotlin `2.5.20` dev builds around inherited member injection.
- **[IR]** Fix graph extensions creating separate instances of inherited class binding containers. Extensions now reuse the parent instance and can share set and map getters.
- **[IR]** Fix a `NoSuchMethodError` when reporting diagnostics without a source location on Kotlin `2.4.20` and newer.
- **[IR]** Fix providers for parent-owned bindings retaining child graphs. Generated provider lambdas now capture the owning ancestor directly.
- **[IR]** Add an opt-in `fix-empty-smap-ranges` compiler option to fix empty Kotlin SMAP line ranges (`1#1,0:1`) in synthetic files. See the [Kotlin issue](https://youtrack.jetbrains.com/issue/KT-91212) and [R8 fix](https://r8-review.googlesource.com/c/r8/+/138963).

### Changes

- **[compat]** Support Kotlin `2.5.20-dev-2623`.
- Update androidx.tracing to `2.0.5`.
- Update Kotlin Toolchain usage docs.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@Plastix](https://github.com/Plastix)
- [@raosangi](https://github.com/raosangi)
- [@sockeye-d](https://github.com/sockeye-d)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.5.1
-----

_2026-10-29_

### Fixes

- **[IR/IC]** Avoid recompiling unrelated files in the graph module when the constructor of an upstream `@Contributes*` class changes.
- **[Gradle]** Fix false hidden-dependency reports for contributions from associated compilations, such as main sources in tests. This particularly affects KMP.

### Changes

- Update shaded wire version in the compiler to `7.1.2`.

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.5.0
-----

_2026-10-26_

### New

- **[metrox-viewmodel-compose]** Add support for `linuxX64`.
- **[FIR]** Add the `diagnostic-level` compiler option to change the severity of Metro diagnostics reported in FIR. It works like kotlinc's `-Xwarning-level` but can also lower errors and use IDE-only levels. See [changing diagnostic severity](docs/validation-and-error-reporting.md#changing-diagnostic-severity).
- **[FIR/IC]** Add the `function-inject-annotations-override` compiler option to use dedicated annotations for top-level function injection. See [custom function injection annotations](docs/injection-types.md#custom-function-injection-annotations).
- **[FIR/IR]** Support context parameters and extension receivers on `@Provides` functions and properties. Both are dependencies and can be qualified.
- **[Gradle]** Add opt-in checks to find Metro contributions hidden from a graph's compile classpath. Run `checkMainMetroHiddenDependencies` (i.e., on CI). It writes a report and fails if it finds hidden contributions.
  - Supports JVM and Android compilations, including JVM targets in KMP. See [checking for hidden contributions](docs/aggregation.md#checking-for-hidden-contributions).
  - Also checks Hilt aggregation metadata when Hilt interop is enabled.
  - Configure scope filters with `scopes` in the experimental `metro.hiddenDependencies` DSL. Enable `checkOnCompile` in the same block to run each check automatically after its Kotlin compilation, including when compilation fails. Automatic checks are disabled by default and may become the default in a future release.

### Enhancements

- **[IR]** Reduce generated code in graph extensions by reusing existing parent bindings when their contributions and resolved dependencies are unchanged. Objects constructed in a single extension can receive sets and maps from parent getters when the parent already uses those collections.
- **[IR]** Graphs no longer generate a private getter for a multibinding that only one site reads. That site builds the collection itself.
  - Reads from graph extensions that reuse the multibinding count too.
  - Multibindings with more than 25 contributions also keep a getter so they don't crowd their reader's method. You can configure that threshold with the new `multibinding-getter-threshold` compiler option.
- **[IR]** When several graph extensions use the same binding, their nearest common ancestor now generates its construction code in a shared getter. This also applies when different classes in those extensions depend on the binding. Unscoped bindings still create a new instance on each call.
- **[IR]** When several accessors request the same key and return type, the first accessor holds the binding's code and the others call through to it.
- **[IR]** Graphs no longer store themselves in a field. Code that needs the graph reads `this`, or the graph reference that a shard or switching provider already holds.
- **[IR]** Generated code wraps instances in providers with `providerOf()`. On JVM that's one static call. `InstanceFactory.invoke()` also loaded its companion and boxed the value class.
- **[IR]** Provider lambdas that Metro generates are SAM-converted to `Provider` directly. The inline `provider()` function they went through before added a type check and a second wrapper object at every site.
- **[IR]** Each switching provider class numbers its bindings from zero. Shards used to switch on graph-wide IDs with gaps between them.
- **[IR]** Switching provider branches read the graph reference into a local when more than one branch needs it.
- **[IR]** Graph shard constructors read the graph from their constructor parameter. A shard drops its `graph` field when only its constructor used it.
- **[IR]** Instance reads of `@Includes` graph accessors that return `Provider<T>` or `() -> T` call the accessor directly. They used to cache a converted provider in a field or wrap the accessor in a new provider lambda. `Lazy` accessors still cache their handle, so their value is computed once.
- **[IR/JVM]** Fields in generated graphs, shards, and switching providers are now package-private on JVM. This reduces synthetic accessors.
- **[IR/JVM]** Generated code calls `@JvmStatic` functions in objects and companion objects statically on JVM. This keeps companion classes out of the caller's constant pool. At runtime each call still goes through the companion, since the static method forwards to it. In a 500-module benchmark this made the generated graph classes 17% smaller.
- **[IR/JS]** On JS, converting a `Provider` to `() -> T` or `suspend () -> T` now calls a small runtime helper. Each site used to generate its own wrapper lambda.
- **[IR/interop]** Providers of absent `@BindsOptionalOf` bindings use an `InstanceFactory` that holds `Optional.empty()` instead of generating a local lambda each time.

### Fixes

- **[FIR]** Reduce redundant lookups when discovering contributed graph extension factories.
- **[FIR]** Fix accessor override status on Kotlin `2.5.0-dev-10106`.
- **[FIR/IC]** Avoid unnecessary recompilation of independent injected classes when generating contribution hints.
- **[FIR/interop]** Fix duplicate class errors during caused by Hilt interop generating hints for upstream modules.
- **[FIR/IR/interop]** Fix incremental builds not updating graphs when an upstream Hilt `@AggregatedDeps` marker changes or is removed.
- **[FIR/IR/Gradle]** Fix false self-loop errors in `analyzeMetroGraph` when one qualified map depends on another.
- **[IR]** Fix a qualified request resolving to an unqualified `@Inject` class. A qualified optional binding now uses its default, and other qualified requests report a missing binding.
- **[IR]** Fix member injection across modules when an injected member uses a generic base class's type parameter.
- **[IR]** Fix missing binding errors for accessors inherited from another module having no source location.
- **[IR]** Fix `MissingRuntimeCoroutines` errors for injected top-level functions pointing at `0:0` in a generated file. They're now reported on the function.
- **[IR]** Fix declaration parents for copied default argument lambdas and callable references, including references inside generated provider wrappers.
- **[IR]** Include extension receivers in generated lambda function types, including set and map builder callbacks.
- **[IR]** Fix a compiler crash when injecting a provider of a single-entry `Map<Class<*>, V>` with `enableKClassToClassMapKeyInterop` enabled.
- **[IR]** Fix IR diagnostic reporting on Kotlin `2.5.0-dev-10106`.
- **[IR]** Fix graphs storing an `@Includes` graph parameter in two fields when the included graph has graph extensions.
- **[IR]** Fix runtime tracing passing a contextual type that matches the binding's type. It's now `null` as documented.
- **[IR/IC]** Fix stale graphs in incremental builds when a replacing binding container's `@ContributesTo` annotation is removed and restored.
- **[IR/native/circuit]** Fix an `IrLinkageError` in generated `SubCircuit` UI factories on Kotlin/Native with Kotlin `2.5.0-Beta1`.
- **[compat]** Fix Kotlin `2.5.0-Beta1` selecting a compat implementation built for newer `2.5.0` dev builds. Kotlin Beta and RC releases now map to the dev compat implementation that matches their branch point.
- **[metrox-android]** Fix `MetroAppComponentFactory` crashing with a `ClassCastException` when Android starts the app with a plain `Application` for a full backup or restore.

### Changes

- Build against Android SDK `37` and AGP `9.1.1`.
- Update Lifecycle dependencies to `2.11.0` and JetBrains Compose to `1.12.2`.
- **[metrox-viewmodel/metrox-viewmodel-compose]** Drop Apple x86_64 targets removed by upstream dependencies. `metrox-viewmodel` drops `iosX64`, `macosX64`, `tvosX64`, and `watchosX64`. `metrox-viewmodel-compose` drops `iosX64` and `macosX64`.
- Update `androidx.annotation` to `1.11.0` and `androidx.core` to `1.19.1`.
- **[compat]** Test against Kotlin `2.5.0-dev-10106`.
- **[FIR]** Report a `@MapKey` on a member with no binding annotation as a dedicated `MAP_KEY_WITHOUT_INTO_MAP` error. If another tool binds the member into a map, lower it with the `diagnostic-level` compiler option or `@Suppress`. Binding declarations like `@Provides` keep the existing error.
- **[FIR/interop]** Report a `@MapKey` on a class with no Metro contribution annotation as a dedicated `MAP_KEY_WITHOUT_CONTRIBUTES_INTO_MAP` error. If another tool binds the class into a map, lower it to a warning with the `diagnostic-level` compiler option.
- **[FIR/IR/IC]** Enable `omit-redundant-mirrors` by default on Kotlin 2.4.0 and newer to omit generated declaration mirrors when compiler metadata and declaration finders provide the same information. It remains disabled by default on older Kotlin versions. Disable it with `compilerOptions.disable("omit-redundant-mirrors")` in the `metro` DSL.
- **[Gradle]** `enableTopLevelFunctionInjection` is **disabled by default** for now on **all** Kotlin versions because it makes incremental builds recompile more files. If you use top-level function injection, enable it with `enableTopLevelFunctionInjection.set(true)` in the `metro` DSL. See [incremental compilation perf docs](docs/performance.md#incremental-compilation).
- Test Android Studio Rabbit 1 (`2026.2.1.8`).
- Test IntelliJ `2026.2.3`.
- Update to androidx.tracing `2.0.4`.
- Test against Kotlin `2.5.0-Beta2`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@agrosner](https://github.com/agrosner)
- [@barq-al-layl](https://github.com/barq-al-layl)
- [@joshfriend](https://github.com/joshfriend)
- [@kevinguitar](https://github.com/kevinguitar)
- [@wbonnefond](https://github.com/wbonnefond)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.4.5
-----

_2026-09-24_

### Fixes

- **[FIR]** Treat `@Multibinds` declarations as accessors to fix a false positive `CONTRIBUTES_TO_COULD_BE_BINDING_CONTAINER` warning.
- **[IR]** Fix a `ClassCastException` during member injection when a class declares an injected method before an injected property.
- **[Gradle]** Restore `ExperimentalMetroGradleApi` to the `gradle-plugin` artifact.

### Changes

- Update a few misc kdocs.
- Use `AnalysisFlags` API to detect IDE mode in newer Kotlin versions.
- **[Gradle]** Move shared graph report models into the `graphs` artifact and make `graph-viewer` an implementation dependency of the Gradle plugin. Model APIs now require opting into `@ExperimentalMetroGraphApi`. Existing model packages and the public experimental `BindingGraph` and `GraphAnalyzer` APIs are preserved.
- **[Gradle]** Graph reports now have tasks for individual compilations, such as `generateMainMetroGraphHtml`. Outputs move to `build/reports/metro/{target}/{compilation}/`. See [migration details](docs/graph-analysis.md#updating-existing-commands).
- Update `androidx.tracing` dependency to `2.0.3`.
- Test against Kotlin `2.5.0-Beta1`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@vRallev](https://github.com/vRallev)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.4.4
-----

_2026-09-16_

### Enhancements

- **[IR]** Reduce repeated work when reporting dependency cycles.
- **[Gradle]** Redesign the graph viewer feature.

### Fixes

- **[IR]** Avoid redundant class factories for contributed implementations when `generateContributionProviders` and `generateClassesInIr` are enabled.
- **[IR]** Support `-Xwarning-level` overrides in fallback diagnostic reporting across all supported Kotlin versions.
- **[compat]** Fix compiler compatibility selection for Beta, RC, and stable Kotlin builds when only dev support exists for their base version. For example, `2.5.0-Beta1` now selects the latest `2.5.0-dev-*` implementation if there is no `2.5.0-*` non-dev build.

### Changes

- **[compat]** Update the latest Kotlin `2.5.0` compat to `2.5.0-dev-7307`.
- **[compat]** Raise `2.5.0-dev-4967` compat to `2.5.0-dev-6460` (pacing with IntelliJ 2026.3 EAPs).

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@kevinguitar](https://github.com/kevinguitar)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.4.3
-----

_2026-09-08_

### Enhancements

- **[FIR]** Warn when a `@ContributesTo` interface only exposes bindings and recommend making it a binding container with `@BindingContainer`. The latter is preferable as it reduces generated code.
- **[FIR]** Warn about array class literals in qualifiers, map keys, and scopes that kotlinc can confuse across modules. For example, `Array<IntArray>::class` can be read as `IntArray::class`.
- **[FIR/IR]** Support `priority` on `@ContributesBinding` and `@ContributesIntoMap`, allowing higher-priority contributions to replace conflicting bindings or map entries without directly referencing the lower-priority implementation.
- **[IR]** Reuse completed member-injector lookups for classes without injectable members.
- **[IR]** Support suspend providers with switching providers.
- **[IR]** Avoid revisiting shared supertypes when resolving generic bindings through diamond inheritance.
- **[IR]** Reduce per-entry memory overhead in more long-lived graph and contribution caches by using scatter maps.
- **[IR]** Reduce repeated work when validating suspend multibindings and reporting suspend-binding errors. Error traces now use cached, deterministic shortest paths to a suspend binding.
- **[IR]** Reduce repeated dependency scans when checking cycles in graphs with large multibindings.
- **[IR]** Avoid initializing the rich terminal renderer for plain compiler diagnostics.
- **[IR/interop]** Support Hilt interop when IR class generation is enabled.
- **[Reports]** Explain binding choices in graph reports. Includes things like selection precedence, contribution filtering, and parent-graph ownership.
- **[Reports]** Count emitted provider inlines in graph reports.
- **[Reports]** Report when deferred access or unavailable values prevent provider inlining.

### Fixes

- **[FIR]** Avoid duplicate BindsMirror constructor generation across FIR generators.
- **[FIR]** Fix a compiler crash when using typealiases as contribution scopes.
- **[FIR]** Fix a compiler crash on zero-parameter member-injection functions.
- **[FIR]** Fix graphs accidentally implementing binding-container interfaces when contributions use different scopes. Basically, checking another scope won't turn a container that supplies bindings into an interface the graph implements.
- **[FIR]** Keep contributed graph accessors when their replacement or its origin is excluded.
- **[FIR]** Avoid annotation-cache races during concurrent IDE analysis.
- **[FIR]** Fix assisted factories whose return types nest or reorder factory type parameters.
- **[FIR/IR/interop]** Fix recognition of `@get:BindsOptionalOf` properties when Dagger interop is enabled.
- **[IR]** Keep dynamic graph arguments aligned when container order changes.
- **[IR]** Prevent dynamic graph class name collisions when a generic binding container is used with different type arguments. Basically, graphs using `Bindings<Int>` and `Bindings<Long>` can coexist in the same file.
- **[IR]** Avoid generated dynamic graph name collisions across sibling files.
- **[IR]** Keep all transitively included binding containers when multiple graphs enter the same include cycle from different containers. Basically, improve compiler caching when containers are used in multiple graphs.
- **[IR]** Resolve graph extension bindings before running parallel graph analysis. This keeps compiler lookups and cache writes on one thread, including for nested extensions and bindings loaded from dependencies.
- **[IR]** Report required dependencies when an earlier parameter has a default value for the same missing type.
- **[IR]** Fix a runtime crash when an assisted-injected class with no assisted parameters is used across modules with IR class generation.
- **[IR]** Restore primitive and string inline provider values from dependency metadata.
- **[IR]** Report an error when an assisted-injected constructor requests a set or eager map backed by suspend providers. Basically, assisted factories now get the same suspend-multibinding checks as ordinary injection.
- **[IR]** Fix a compiler crash when reading `@Binds` declarations from generic binding containers.
- **[IR]** Fix `@Binds` resolution when multiple graphs use the same generic binding container with different type arguments. Each graph now resolves bindings using its own container's type arguments.
- **[IR]** Fix missing bindings for internal contributed objects across modules when `generateContributionProviders`, `generateClassesInIr`, and `contributesAsInject` are enabled together.
- **[IR]** Report duplicate map keys when different key annotations unwrap to the same value, including implicit class keys.
- **[IR]** Apply contribution replacements only in the scopes that declare them.
- **[IR]** Report missing required graph bindings even when an `@OptionalBinding` accessor requests the same type, regardless of declaration order.
- **[IR]** Compare annotation values structurally so hash collisions don't merge distinct bindings.
- **[IR]** Preserve JVM array component types and dimensions in source class-literal qualifiers.
- **[IR]** Resolve JVM binary annotation defaults on Kotlin `2.3.0` and `2.3.10`.
- **[IR/interop]** Fix `Class`-keyed maps wrapped in providers or lazy values when `KClass`/`Class` interop is enabled.
- **[IR/interop]** Fix a runtime `ClassCastException` when a `Class`-keyed map is injected into a provider-created class across modules with `KClass`/`Class` interop enabled.
- **[IR/interop]** Respect `@GraphPrivate` on Dagger `@BindsOptionalOf` declarations inherited by graph extensions, while preserving public declarations for the same key.
- **[IR/interop]** Preserve Kotlin nullability in member-injection metadata when Dagger interop is enabled.

### Changes

- **[IR]** Annotation default matching is limited for KLIB dependencies on Kotlin `2.3.0` and `2.3.10`. We recommend upgrading to Kotlin `2.3.20` or newer.
- Build against Kotlin `2.4.20`. Note the runtime artifacts still target Kotlin `2.3.0` and Metro supports a wide range of compiler versions. See the [compatibility docs](https://zacsweers.github.io/metro/latest/compatibility/) for a full table of compatible versions.
- Update embedded Okio dependency to `3.18.2`.
- Raise Kotlin `2.5.0` support to `2.5.0-dev-4967` for IntelliJ 2026.3 EAPs. This replaces the `2.5.0-dev-498` and `2.5.0-dev-3513` compat modules.
- Test Kotlin `2.5.0-dev-6460`.
- Test Kotlin `2.4.20`.
- Test Kotlin `2.4.20-RC2`.
- Test Kotlin `2.4.20-RC3`.
- Test IntelliJ 2026.2.2.
- Test IntelliJ 2026.3 EAPs (`263.3889.65`).
- Test Android Studio Quail 4.
- Test Android Studio Rabbit canaries (`canary 4`).

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@AlexVanyo](https://github.com/AlexVanyo)
- [@grandstaish](https://github.com/grandstaish)
- [@kevinguitar](https://github.com/kevinguitar)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.4.2
-----

_2026-08-13_

### Fixes

- **[FIR]** Consolidate contribution hint configuration logic to make it less Gradle-specific.
- **[FIR/IR]** Resolve typealiases in `KClass` annotation arguments.
- **[FIR/IR]** Apply contribution exclusions and replacements across `@Origin` chains.
- **[IR]** Fix Kotlin/JS compilation failures caused by colliding generated provider field names for inherited member injections.
- **[IR/interop]** Fix a compiler crash when Dagger interop is enabled and deeply nested classes have long names.
- **[IC]** Regenerate parent graph implementations when graph extension members change during incremental compilation.

### Changes

- Support Kotlin `2.5.0-dev-3513`.
- Test Kotlin `2.4.20-RC`.
- Remove the `watchosArm32` target, which Kotlin no longer supports.
- Update androidx.tracing to `2.0.0` stable. Note that Metro's runtime tracing support is still experimental to incubate a little longer.
- Test Android Studio Quail 3 stable.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@erawhctim](https://github.com/erawhctim)
- [@eygraber](https://github.com/eygraber)
- [@grandstaish](https://github.com/grandstaish)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.4.1
-----

_2026-08-06_

### New

- **[FIR/IR/Circuit]** Generate `CircuitSerializerRegistration` Set contributions for `@CircuitSerializable` `Screen` and `PopResult` types when using Circuit `0.36.0` or newer.

### Fixes

- **[FIR/IR]** Generate contribution hints in FIR alongside IR class generation (Kotlin 2.4.20+), fixing downstream discovery for Metro's built-in contributions on all platforms.
- **[FIR]** Report an error when one annotation class combines multiple qualifier, scope, or map-key markers, such as both `@Qualifier` and `@MapKey`.
- **[IR]** Fix duplicate qualifier annotations on parameters of IR-generated member-injector methods.
- **[IR]** Inject inherited members in superclass-first order when using graph injection methods.
- **[IR]** Report duplicate bindings inherited from a parent graph when they are _only_ requested by a child graph extension.
- **[IR]** Fix `@GraphExtension.Factory` replacements across `additionalScopes` when generating classes in IR.
- **[IR]** Correctly report dependency cycles when the same dependency is requested both directly and through a provider or lazy value.
- **[IR]** Prevent stack overflows in large dependency graphs by checking cycles with heap-backed frames instead of recursive DFS traversal.
- **[IR]** Minimize deferred bindings when breaking overlapping dependency cycles.
- **[IR]** Do not require suspend provider support for caller-supplied suspend function `@Assisted` parameters.
- **[IR]** Fix a stack overflow when a nested graph extension requests a parent-scoped binding with suspend providers enabled.
- **[IR]** Prevent stack overflows while generating deeply nested/complex dependency graph expressions.
- **[IR]** Show shorter, consistent dependency paths in graph errors with improved route caching.
- **[IC]** Fix incremental compilation issue when adding or removing member injections from a superclass.

### Changed

- Mentioned above in the fixes, but worth reiterating! Previously, graph-level member injector functions would incorrectly inject subclasses _before_ ancestor classes. Now it correctly injects ancestors first, matching how `MembersInjector` and constructor-injected classes with member injection work. If you were relying on that behavior by accident, it's going to be different now!

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@scana](https://github.com/scana)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.4.0
-----

_2026-07-30_

### New

#### Experimental support for suspend providers

This release introduces experimental support for suspend providers. This is disabled by default and can be enabled by the `metro.enableSuspendProviders` option. See the [coroutines documentation](https://zacsweers.github.io/metro/latest/coroutines/) for details.

- `@Provides` functions and graph accessors can be `suspend`. Suspension propagates through dependent bindings. Metro reports a dependency trace when a non-suspend path reaches one.
- Inject `suspend () -> T` to defer initialization until invocation, or `SuspendLazy<T>` to also cache the first successful result. `Provider`, function providers, `Lazy`, `SuspendProvider`, suspend functions, and `SuspendLazy` can be nested to any depth in a scalar wrapper stack.
  - When the underlying binding suspends, the wrapper closest to it must also support suspension. Maps can defer initialization of individual values with `Map<K, suspend () -> V>` or `Map<K, SuspendProvider<V>>`.
  - Wrapper layers and supported map values preserve nullable binding types.
- Like ordinary scoped bindings, scoped suspend bindings are single-flight and retry after failures or cancellation. They also run on the coroutine context they were called on, so if this is important then you should use an appropriate `withContext` within your provider body.
- The Gradle plugin automatically adds the new `runtime-coroutines` artifact when suspend providers are enabled. If runtime dependencies are managed manually, add it for scoped suspend bindings, `suspendLazy`, and injection requests containing `SuspendLazy` at any nesting level.
  - `runtime-coroutines` uses kotlinx-coroutines on every platform.
- **Note:** Switching providers do not yet support suspend providers. You can still enable them, just scoped suspend provider fields will not be sharded into nested switching provider classes yet.

#### Other new stuff

- **[FIR/IR/Circuit]** Support sub-circuits (i.e. the new `@SubCircuitInject` annotation).

### Enhancements

- Support private `@Provides` properties on Kotlin `2.4.20-Beta1` and newer.
- **[IR]** Improve IC on Kotlin `2.3.20` by backporting compat support for the compiler's new declaration finder APIs.
- **[IR]** Avoid generating unused provider fields for included graph accessors that can be read directly.
- **[IR]** Avoid linear helper traversal in large switching providers by routing directly to the matching chunk.
- **[runtime]** If the input function to `provider()` is already a `Provider` instance, return it directly rather than needlessly wrap it.
- **[runtime]** Support nullable values in ordinary map multibinding factories, including provider and lazy map value forms.

### Fixes

- **[FIR]** Report a diagnostic when private `@Provides` properties are used without compiler support (i.e. pre-`2.4.20`).
- **[FIR]** Report an error when a map key is applied (via type argument) to a binding without a corresponding `@IntoMap` or `@ContributesIntoMap` annotation.
- **[IR]** Fix stale contribution hints after changing a contribution's scope during incremental compilation. This only affects Kotlin versions prior to `2.3.20`.
- **[IR]** Fix Kotlin/Native compilation failures when generated hidden classes were missing their `Any` supertype.
- **[IR]** Prevent directly provided maps from satisfying suspend-provider-valued map requests unless the provided map uses that exact value type.
- **[IR]** Avoid redundant nested `DoubleCheck.lazy()` calls when materializing `Lazy` graph accessors and binding parameters.
- **[IR]** Correctly adapt function-provider accessors from included graphs when storing them as Metro `Provider` fields.
- **[IR]** Fix graph implementations incorrectly inheriting the containing class of nested `@ContributesTo` interfaces with IR class generation.
- **[IR]** Don't inline `object`, enum, or class-literal provider bindings when they're requested through `Provider`, `Lazy`, or provider-based multibindings.
- **[gradle]** Respect `metro.generateClassesInIr` Gradle and system property overrides instead of replacing them with the Kotlin-version default.
- Improve Kotlin `2.4.20-Beta2` support.

### Changes

- Refreshed [benchmarks](https://zacsweers.github.io/metro/latest/performance/)!
  - They now run against latest Metro, Dagger, and KSP versions.
    - Dagger + KSP have improved significantly 🚀.
  - They now also include Koin.
- Build against Kotlin `2.4.10`. Note the runtime artifacts still target Kotlin `2.3.0` and Metro supports a wide range of compiler versions. See the [compatibility docs](https://zacsweers.github.io/metro/latest/compatibility/) for a full table of compatible versions.
- Test IntelliJ `2026.2` stable.
- Test Android Studio Quail 4 canaries.
- Switch shaded Mordan dependency to just `mordant-core`.
- Update shaded Okio dependency to `3.18.1`.
- Update androidx.tracing to `2.0.0-rc01`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@kevinguitar](https://github.com/kevinguitar)
- [@kyay10](https://github.com/kyay10)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.3.2
-----

_2026-07-13_

### Enhancements

- **[IR]** Improve CLI diagnostic formatting by keeping messages on the compiler severity line.
- **[IR]** Improve CLI diagnostic formatting by preserving generated-code metadata.
- **[IR/Circuit]** Support IR class generation in Kotlin 2.4.20+.

### Fixes

- **[FIR/IR]** Fix generated factories and member injectors that retained source-owned generic type parameter references under Kotlin 2.5.
- **[IR]** Fix generated generic call result and type argument types rejected by Kotlin 2.5's stricter IR validation.

### Changes

- Support Kotlin `2.5.0-dev-498`.
- Support Kotlin `2.4.20-Beta2`.
- Update embedded Wire dependency to `6.4.5`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@kevinguitar](https://github.com/kevinguitar)
- [@kyay10](https://github.com/kyay10)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.3.1
-----

_2026-07-11_

### Fixes

- **[FIR]** Report a diagnostic error when `@DependencyGraph.Factory` is used for a graph extension, instead of crashing.
- **[IR]** Fix `createGraphFactory()` calls for graph factory interfaces compiled in upstream modules with IR-only class generation.
- **[IC]** Fix stale graph callsites after non-assisted constructor parameters change on an assisted-injected type when the Compose compiler plugin is applied.
- **[IR/interop]** Fix graph dependency accessors that return supported `Lazy<T>` or `Provider<T>` wrapper types.
- **[IR/interop]** Fix a crash when member-injecting an unscoped constructor-injected binding as `dagger.Lazy<T>`.

### Changes

- Fold `2.4.20-dev-3583` compat into `2.4.20-dev-6138` as IntelliJ 2026.2 RCs now depend on a newer version.
- Test Kotlin `2.4.10-RC2`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@bnorm](https://github.com/bnorm)
- [@kevinguitar](https://github.com/kevinguitar)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.3.0
-----

_2026-07-01_

### New

- **[IR]** Revamp graph-validation diagnostics with structured output. Taking some inspiration from Rust error messages.
  - Stable diagnostic IDs
  - Compact dependency chains
  - Aligned binding traces
  - Source snippets
  - `help:`/`note:` guidance in messages (replaces the previous `(hint)` sections)
  - Per-diagnostic docs links
  - Diagnostics now wrap to 100 columns and start on their own line after the compiler location prefix
  - **Example plain output**
    ```
    ExampleGraph.kt:9:3: error: 
    [Metro/MissingBinding] No binding found for String
    
      trace (in dev.zacsweers.example.ExampleGraph):
          String is requested at dev.zacsweers.example.ExampleGraph.a
    
      similar bindings:
          - CharSequence (Supertype. Type: Provided) - ExampleGraph.kt:12:3
    
      help: ensure String has an @Inject constructor or is provided by an @Provides or @Binds
            declaration visible to ExampleGraph
      docs: https://zacsweers.github.io/metro/latest/diagnostics/#missingbinding
    ```
  - **Example rich output**
    
    _(note that in rich terminals this would have color and markup too!)_
    ```
    ExampleGraph.kt:9:3: error: 
      ╭─ [Metro/MissingBinding] No binding found for String
      │ → ExampleGraph.kt:9:3
      │
    9 │   val a: String
      │   ⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃⌃
      ╰─
    
      trace (in dev.zacsweers.example.ExampleGraph):
          String is requested at dev.zacsweers.example.ExampleGraph.a
    
      similar bindings:
          • CharSequence (Supertype. Type: Provided) — ExampleGraph.kt:12:3
    
      help: ensure String has an @Inject constructor or is provided by an @Provides or @Binds
            declaration visible to ExampleGraph
      docs: https://zacsweers.github.io/metro/latest/diagnostics/#missingbinding
    ```

- **[runtime/JVM]** Add experimental runtime tracing for generated graph code, backed by AndroidX Tracing 2.x. Enable it with `metro.enableRuntimeTracing`. See the [runtime tracing performance docs](https://zacsweers.github.io/metro/latest/performance/#runtime-tracing) for setup guidance.
  - Metro will add the JVM-only `metro-trace` runtime helper artifact.
  - Graphs must bind an `androidx.tracing.Tracer` instances as a graph input as a parent tracer.
  - This is experimental as AndroidX Tracing 2.x is still actively being developed.
- **[gradle]** Add a `diagnosticsRenderMode` Gradle option (`AUTO`/`PLAIN`/`RICH`) for diagnostic rendering.
  - `AUTO` defaults to rich output and falls back to plain output for non-empty `NO_COLOR`, `--console=plain`, and IDE-invoked builds.
  - The resolved mode is passed as a non-input compiler option, so render-mode changes do not invalidate compilation or poison build caches.
- **[docs]** Add a generated [Diagnostics Reference](https://zacsweers.github.io/metro/latest/diagnostics/) docs page for Metro's common graph validation diagnostics.
- **[FIR/IR]** Add support for parameterless `@Binds` declarations for constructor-injected classes.

### Enhancements

- **[FIR]** Add a diagnostic to report mutable graph accessor properties.
- **[FIR]** Add a diagnostic to report `open` classes annotated with `@BindingContainer`.
- **[FIR]** Add a diagnostic to report scope annotations on graph factory parameters.
- **[IR]** Add cycle-breaking `help:` guidance for dependency cycle errors, suggesting deferred types such as `() -> T` or `Lazy<T>`.
- **[IR/reporting]** Collapse sibling missing-binding errors with identical trace tails to a `... same as for X` continuation, and fully qualify type names only when two distinct types in one diagnostic share a simple name.
- **[docs]** Improve docs around `@GraphPrivate`.

### Fixes

- **[FIR]** Improve diagnostic reporting locations for assisted factory parameter mismatches.
- **[FIR/IR]** Fully qualify generated hint function names so scope classes with the same simple name don't collide.
- **[IR]** Preserve substituted generic type arguments when generating assisted factory delegate parameters and dynamic graph container inputs.
- **[IR]** Forward extension and context receivers when generated binding-container factories invoke the original binding function.
- **[IR]** Fix dispatch receivers for generated graph factory functions and companion/object factory accessors.
- **[IR]** Manage transitive simple class binding containers included by contributed binding containers when they have instance providers.
- **[IR]** Patch declaration parents for generated `@Binds` mirror declarations so copied declarations remain attached to the correct generated class.
- **[IR]** Preserve `@GraphPrivate` on cross-module mirror functions so private multibinding contributions do not leak through chained graph extensions.
- **[IR/Dagger interop]** Report a clear diagnostic when an injected declaration or binding container from an upstream module was not processed by Metro, instead of crashing or reporting a generic compiler error.
- **[IR/Dagger interop]** Fix an IR gen crash when an unscoped parent `@Provides` binding is injected as `dagger.Lazy<T>` from a child graph.
- **[IR/JS]** Fix `Map<K, () -> V>` multibindings accessed through provider-style map factories on Kotlin/JS. Generated maps now store callable function values instead of Metro `Provider` objects.
- **[IR/KLIB]** Fix generated `@Binds` implementations on KLIB backends. Metro now emits concrete identity bodies for inherited `@Binds` members where JS, Native, and Wasm validate abstract members during deserialization.
- **[IR/KLIB]** Keep generated graph and shard backing fields private while preserving generated access through properties. This avoids backing-field visibility validation failures on KLIB backends.
- **[gradle]** Fix multiplatform output collisions in MetroArtifactCopyTask.

### Changes

- Run Metro's functional compiler unit tests on JS.
- Redundant checksum files are no longer published: checksums of `.asc` signature files ([gradle/gradle#20232](https://github.com/gradle/gradle/issues/20232)) and the `sha256`/`sha512`. If you rely on these, let me know.
- Remove `binding-contributions-as-containers` flag, only `binding-contributions-as-containers` is supported going forward.
- **[gradle]** Build against Gradle `9.6.1`.
- Test Kotlin `2.4.10-RC`.
- Test Kotlin `2.4.20-Beta1`.
- Test Android Studio Quail 2 RCs.
- Test Android Studio Quail 3 canaries.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@BraisGabin](https://github.com/BraisGabin)
- [@FletchMcKee](https://github.com/FletchMcKee)
- [@jonamireh](https://github.com/jonamireh)
- [@tikurahul](https://github.com/tikurahul)
- [@ychescale9](https://github.com/ychescale9)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.2.1
-----

_2026-06-11_

### New

- **[IR]** Add support for generating metadata-visible classes entirely in IR, allowing Metro to move much of its current FIR code gen entirely to IR.
  - This is enabled by default (and only possible) on Kotlin `2.4.20-dev-6138` or newer and can be configured via the `generateClassesInIr` option. Do not try to enable this on older versions, your builds will fail and you will be sad.

### Fixes

- **[FIR]** Fix supertype merging not accounting for `replaces` coming from binding container contributions.

### Changes

- **[gradle]** Replace the `rich-diagnostics` compiler option and `metro.richDiagnostics` system property with `diagnostics-render-mode` and `metro.diagnosticsRenderMode`.
- Test Kotlin `2.4.20-dev-6138`.
- Test IntelliJ `2026.2` EAPs.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@hossain-khan](https://github.com/hossain-khan)
- [@kevinguitar](https://github.com/kevinguitar)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.2.0
-----

_2026-06-10_

### New

- **[interop]** This release introduces experimental support for Hilt `@InstallIn` and `@EntryPoint` interop.
  - Enabled with `metro { interop { includeHilt() } }`
  - A `@DependencyGraph(<scope>)` automatically merges every `@InstallIn(<component>) @Module` (as a binding container) and `@InstallIn(<component>) @EntryPoint` (as a supertype) whose `<component>` maps to `<scope>`.
    - The eight standard Android Hilt components map to their canonical scopes out of the box.
    - User-declared `@DefineComponent` interfaces are resolved on demand by looking for an annotation on the same interface whose annotation class is itself annotated with `@Scope` (Hilt's own convention).
  - Both consuming Hilt-generated aggregation deps and also treating `@InstallIn` + `@EntryPoint`/`@Module` as interop are supported.
  - See [the docs](https://zacsweers.github.io/metro/latest/interop/#hilt) for the details and current limitations.

### Enhancements

- **[compat]** Improve IDE kotlinc version resolution. IntelliJ uses custom tags like `2.4.0-ij261-64` that are a little tricky to decipher.
- **[FIR]** Add diagnostic guidance around `inline` `@Provides` declarations. TL;DR, they only make sense for public providers.
- **[FIR/IR]** Inline _constant_ `@Provides` bindings directly into generated graph implementations when possible, avoiding generated factory calls for literals, nulls, object singletons, enum entries, class literals, and `const` property reads. This is enabled by default and can be disabled with the `enable-provider-inlining` compiler flag if you see any issues.
- **[IR]** Add a `member-naming-strategy` compiler option for shortening generated member names in generated code. Accepts `DESCRIPTIVE` (default), `TYPED` (`provider*`/`instance*`/`factory*`), or `MINIMAL` (single collapsed `provider*` naming). See [docs/performance.md](https://zacsweers.github.io/metro/performance/#shortening-generated-member-names) for guidance.
- **[IR]** Lazily compute cached hashCode and toString renders for compiler-internal type keys without delegation.
- **[IR]** Propagate `inline` modifiers from `@Provides` functions to factory `newInstance()` functions.
- **[IR]** Preserve concrete generated provider factory return types where possible instead of widening to `Factory<T>`. In the future, Metro may generate these as value classes and this will allow better compiler optimization in those scenarios.
- **[IR/IC]** Optimize IC tracking by buffering lookup and expect/actual records during IR and flushing them once after graph validation, avoiding per-write synchronization on the hot path. This is enabled by default but can be disabled via the `buffered-ic-tracking` compiler option if it causes any issues.
- **[IR/IC]** Use newer compiler `DeclarationFinder` APIs on Kotlin `2.3.20`+. These have more granular search scopes plus automatic IC tracking.
- **[IR/runtime]** Add internal primitive instance factories and use them where possible for primitive graph inputs and inlined providers.
- **[gradle]** Add a `metroEnv` task that writes human-readable Metro/Kotlin/Gradle environment reports for bug reports.
- **[reporting]** Add compiler stats to reporting.
- **[runtime]** Rework `DoubleCheck` synchronization on JVM and native targets.
  - On JVM, scoped bindings now synchronize on the `DoubleCheck` instance's own monitor (like Dagger) instead of allocating a `ReentrantLock` per instance, which also eliminates the spurious `ReservedStackAccess` JVM warning.
  - On native targets, the previous spinlock impl is replaced with a reentrant init guard whose contended callers park on a process-wide condition variable instead of busy-waiting.
    - On Apple platforms, parked waiters additionally donate their [QoS](https://developer.apple.com/library/archive/documentation/Performance/Conceptual/EnergyGuide-iOS/PrioritizeWorkWithQoS.html) class to the initializing thread to avoid priority inversion.
  - Notes for virtual thread (i.e. Project Loom):
    - JDK 21–23: `synchronized` can pin a virtual thread to its carrier if a scoped provider blocks during its one-time init ([JEP 444](https://openjdk.org/jeps/444)).
    - JDK 24+ removes monitor pinning ([JEP 491](https://openjdk.org/jeps/491)).

### Fixes

- **[FIR]** Loosen `nonPublicContributionSeverity` if `generateContributionProviders` is enabled. Note it will still fire on internal `@ExposeImplBinding`-annotated types.
- **[FIR]** Fix compatibility with IntelliJ `2026.1.3`.
- **[FIR]** Don't merge generated binding containers from `@ContributesInto*` declarations as supertypes when aggregating contributions.
- **[FIR/JS/Wasm]** Fix cross-module contributed graph extension factories on KLIB backends. Nested `@GraphExtension.Factory @ContributesTo(...)` factories are now emitted as contribution hints and promoted as direct supertypes where needed, avoiding unresolved downstream calls such as `createGraph<AppGraph>().createChildGraph()` on JS/Wasm.
- **[IR]** Fix graph extensions inheriting a farther ancestor's contribution-provider binding when a closer parent graph already owns a scoped binding for the same key.
- **[IR]** Fix dynamic graphs (`createDynamicGraph`/`createDynamicGraphFactory`) sharing a single generated impl across call sites in different files. The shared impl was a `private` (on the JVM, package-private) nested class placed under one call site, so call sites in other packages failed at runtime with `IllegalAccessError`, and removing the owning file caused `NoClassDefFoundError`. Generated impls are now cached per-file.
- **[IR]** Fix IR graph nodes eagerly resolving supertypes.
- **[IR]** Don't reserve an `InstanceFactory` field for graph inputs unless it's needed.
- **[interop]** Read `@IntoSet`/`@IntoMap`/`@MapKey` multibinding annotations from external Dagger modules.

### Changes

- Promote `@GraphPrivate` to stable.
- Promote `@DefaultBinding` to stable.
- Promote `generateContributionProviders` (and `@ExposeImplBinding`) to stable.
- **[compat]** Rework compat factory resolution for `dev` compiler versions. Dev builds now only prefer dev-track factories that share the same base version (i.e. the same trunk lineage, like a `2.4.20-dev-*` factory for a `2.4.20-dev-*` compiler). When crossing base versions, lower-base dev factories and stable factories now compete on version and the highest wins, so a `2.4.20-dev-*` compiler picks a `2.4.0` stable factory over a stale `2.4.0-dev-*` one.
- **[gradle]** Add missing experimental annotations to the Gradle plugin's analysis APIs. Sorry these were not meant to be stabilized yet!
- Build against Kotlin `2.4.0`. Note the runtime artifacts still target Kotlin `2.3.0` and Metro supports a wide range of compiler versions. See the [compatibility docs](https://zacsweers.github.io/metro/latest/compatibility/) for a full table of compatible versions.
- No longer test most Kotlin `2.4.0` pre-release builds. Kotlin `2.4.0-dev-2124` _is_ still tested because this appears to be roughly where IntelliJ platform 2026.1.x branched from.
- Test Android Studio Quail 1 stable (`2026.1.1.8`).
- Test Android Studio Quail 2 canaries (`2026.1.2.4`).
- Test IntelliJ `2026.1.2`.
- Test IntelliJ `2026.1.3`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@eygraber](https://github.com/eygraber)
- [@jonamireh](https://github.com/jonamireh)
- [@kevinguitar](https://github.com/kevinguitar)
- [@SimonMarquis](https://github.com/SimonMarquis)
- [@shenghaiyang](https://github.com/shenghaiyang)
- [@WhosNickDoglio](https://github.com/WhosNickDoglio)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

Go Knicks!

1.1.1
-----

_2026-05-14_

### Changes

- Update runtime artifacts' language and API version to 2.3.0. This was supposed to be in 1.1.0 but accidentally omitted, sorry!

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.1.0
-----

_2026-05-13_

This release is identical to [1.0.1](https://github.com/ZacSweers/metro/releases/tag/1.0.1) but removes support for Kotlin `2.2.20` and `2.2.21`.

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.0.1
-----

_2026-05-13_

### New

- **[FIR]** Add a diagnostic warning that `@Module.subcomponents` is ignored by Metro (when Dagger interop is enabled).
- **[FIR]** Add a diagnostic error for annotating `@AssistedInject` types with `@Contributes*` annotations, as they are not compatible.

### Enhancements

- **[FIR]** Resolve copied typerefs (if necessary) in FIR code gen. This _appears_ to help avoid some IDE FIR issues.
- **[FIR]** Make `renderAnnotationArgument()` more lenient.
- **[FIR]** Handle `FirNamedArgumentExpression` in `renderAnnotationArgument()`.
- **[FIR/tracing]** Tracing now also covers the FIR phase. Each FIR session and each IR module fragment writes its own `.perfetto-trace` file. All files from a single compilation share an id prefix and use the naming `<id>-<phase>-<moduleName>.perfetto-trace` (e.g. `260505-133503-fir-commonMain.perfetto-trace`, `260505-133503-ir-main.perfetto-trace`).
- **[FIR/IR]** Pure binding contributions (`@ContributesBinding`/`@ContributesIntoSet`/`@ContributesIntoMap` without `@ContributesTo`) are now routed through as binding containers instead of being merged into graphs as supertypes. This avoids one synthetic supertype per contributing class on the merged graph. This is the default behavior now. If you have any issues, you can temporarily disable via `metro.compilerOptions.disable("binding-contributions-as-containers")` to restore the supertype-merge behavior.
- **[IR]** Make `SwitchingProvider.invoke()` faster by hoisting the `id` field into a local before the `when`, allowing the JVM backend to lower it to `tableswitch` (O(1)) instead of a chain of integer compares.
- **[IR]** Empty `Set` multibindings accessed through a provider now emit `SetFactory.empty()` (a singleton) rather than allocating a builder and an empty backing set on every graph init.
- **[IR]** Improve validation trace locations for providers generated by `generateContributionProviders`.
- **[IR]** Annotate generated provider factory classes' mirror functions with `@ComptimeOnly`.
- **[IR]** Mark generated `@Binds` getters as `OPEN` rather than leaving them `ABSTRACT`.
- **[IR]** Make a number of compiler internals lazier, cached, or faster. Improves top-line compiler IR performance traces ~5–15%.
    - **[IR]** Do not process platform type supertypes.
    - **[IR]** Compare `IrTypeKey` instances structurally instead of by rendered strings.
    - **[IR/graph]** Pre-size internal hash collections to avoid resizing during validation.
    - **[IR/graph]** Faster compilation for modules with many `@Binds`/`@ContributesBinding` declarations by batching incremental-compilation lookup tracking per graph rather than per-callable.
    - **[IR/graph]** Small additional compile-time win from using cheaper short-lived working sets during binding-graph population.
    - **[IR/graph]** Significantly faster binding-graph validation on projects with deep or wide dependency graphs (the graph seal drops ~60% in benchmarks).
    - **[IR/graph]** When populating bindings from roots, track a `processedKeys` set so duplicate queue entries don't re-walk dependency lists. This avoids unnecessary extra iterations when doing an initial reachability walk.
    - **[IR/graph]** Merge two annotation walks in supertype collecting into a single pass with a per-annotation-class meta-annotation cache, so `@Qualifier`/`@Scope`-style annotations appearing across many supertypes are meta-walked once instead of N times.
- **[IR]** Add (advanced use only) support for chunking supertype merging in graphs. This is only for extraordinarily large graphs that may contribute more supertypes than fit in a JVM class. See [performance docs](https://zacsweers.github.io/metro/latest/performance#scaling-to-very-large-graphs)
- **[IR/reports]** Improve readability of Kotlin IR dumps in reporting.
- **[IR/tracing]** Add a lot more tracing spans for more granular tracing.
- **[IR/tracing]** Don't delete previous traces on new compilations. Now traces are just added to the designated directory each compilation when enabled.
- **[IR/runtime]** For multibound maps/sets with exactly one element, Metro now generates optimized IR that uses optimized `SingletonSet`/`SingletonMap` implementations at runtime and skips the unnecessary throwaway builder allocation. Note that, when using interop, the generated code for Dagger's internal set/map factories still generates the necessary builder intermediary.
- **[runtime/internal]** Some runtime internal APIs now use `@JvmStatic`/`@JsStatic` or value classes where possible. Should be no difference to consumers.

### Fixes

- **[IR]** Fix `Map<K, () -> V>` multibindings on Kotlin/JS. `Provider` does not extend `() -> T` on JS, so when such a map was consumed via `Provider<Map<K, () -> V>>` the values were Metro `Provider` instances and weren't callable as JS functions, surfacing at runtime as `TypeError: ... is not a function`. Metro now uses a JS-only runtime `MapFunctionFactory` for these cases that stores correct `() -> V` lambdas.
- **[IR]** Fix member injection `Invalid type arg` error when class has more generic type parameters than its parent.
- **[IR]** Avoid generating nested `@GraphExtension` impl class file names that exceed the 255-byte per-segment filesystem limit. Deeply chained extensions now fall back to a stable hashed simple name once their projected basename would cross the threshold, and a warning is emitted at chain depths of 10+.
- **[IR/circuit]** Fix Kotlin/Wasm `call_ref` precise-type mismatches in generated Circuit factories. Some platforms silently tolerated these IR-level type ambiguities, but Kotlin/Wasm rejects them at load-time.
    - Insert implicit casts when a generated `Presenter.Factory`/`Ui.Factory` dispatches its `screen: Screen` parameter to an underlying assisted factory or `@Inject @Composable` function that expects a more specific `Screen` subtype.
    - Use the substituted return type when invoking the backing `Provider<T>` for non-wrapped injected dependencies. Without this, the IR call's type was the unsubstituted `T`.
- **[IR/circuit]** Propagate qualifier annotations from `@CircuitInject` declarations to the generated factory classes.

### Changes

- Metro now uses... Metro! The Metro compiler now uses proper DI internally, bootstrapping itself. This isn't really anything library consumers have to think about, I just think it's neat.
- Metro now runs IC integration tests on all major platforms it targets.
- Test Kotlin `2.4.0-RC` builds.
- Test Kotlin `2.4.20` dev builds.
- Test Android Studio Panda 4 Patch 1 (`2025.3.4.7`).
- Test Android Studio Quail 1 Canary 4 (`2026.1.1.4`).
- Update shaded Wire version to `6.3.0`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@aitorvs](https://github.com/aitorvs)
- [@hossain-khan](https://github.com/hossain-khan)
- [@VirtualParticle](https://github.com/VirtualParticle)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.0.0
-----

_2026-04-27_

This is the first stable release of Metro!

This means that its _runtime_ APIs (`runtime`, `metrox` artifacts, Gradle plugin, etc) are now API stable unless annotated with an experimental annotation.

**See the [announcement post](https://www.zacsweers.dev/metro-is-stable/)!**

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

_Changes since RC4_

### New

- **[runtime]** Add an optional `@Origin.context` property, allowing generators to attach extra context to an origin if they want.

### Enhancements

- **[IR]** When a missing binding is a generated contribution provider for an unexposed impl class, include a hint about that in the `MissingBinding` error message.

### Fixes

- **[FIR]** Fix diagnostic reporting for injection sites referring to contribution classes is not annotated `@ExposeImplBinding` and `generateContributionProviders` is enabled. Previously it didn't report on all cases.
- **[IR]** When reporting binding errors with `generateContributionProviders` enabled, if the referenced declaration is a `@Contributes*` binding then report the original declaration rather than the (source-less) generated declaration.

### Changes

- **[compiler]** Test Kotlin `2.3.21`.
- **[ide]** Test IntelliJ `2026.1.1`.
- **[ide]** Test Android Studio Panda 4.
- **[ide]** Test Android Studio Quail canaries.
- Update shaded androidx.tracing version to `2.0.0-alpha07`.

1.0.0-RC4
---------

_2026-04-24_

This is the fourth release candidate for Metro 1.0!

This means that its _runtime_ APIs (`runtime`, `metrox` artifacts, Gradle plugin, etc) will be API stable unless annotated with an experimental annotation.

_Changes since RC3_

### Fixes

- **[FIR]** Avoid duplicate contributed graph supertypes when merging contributions by checking against explicitly declared supertypes.
- **[IR]** Fix default value transformation for function types when `enableFunctionProviders` is enabled.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@vRallev](https://github.com/vRallev)

1.0.0-RC3
---------

_2026-04-23_

This is the third release candidate for Metro 1.0!

This means that its _runtime_ APIs (`runtime`, `metrox` artifacts, Gradle plugin, etc) will be API stable unless annotated with an experimental annotation.

_Changes since RC2_

### `enableFunctionProviders` enabled by default

This release promotes `enableFunctionProviders` (i.e. `() -> T` syntax for providers) to stable, enables it by default, and marks usage of Metro's native `Provider` as a warning.

This may require some migration in existing codebases. To help with this, there's a [new section in docs](https://zacsweers.github.io/metro/latest/adoption/#migrating-providert-to-function-syntax) with information as well as a helper script: adoption docs guidance here too.

### New

- Add a new `desugaredProviderSeverity` option (default: `WARN`) that reports a diagnostic when `Provider<T>` is used instead of the preferred `() -> T` form. Set this to `NONE` to disable the warning during migration, or `ERROR` to enforce the new style. Automatically treated as `NONE` when `enableFunctionProviders` is disabled.
- **[FIR]** Add diagnostic checks against providing intrinsic types (`Provider`, `Lazy`, etc.) from `@Provides` declarations.
- **[Gradle]** Introduce a new `compilerOptions {}` DSL for free Metro compiler options and flags.
- **[Gradle]** Add `IDE_WARN` and `IDE_ERROR` members to `DiagnosticSeverity` to allow configuring some diagnostics to _only_ run in IDE sessions. Useful for diagnostics you only want to surface to readers in the IDE without emitting compiler warnings in real (CLI) compilations.

### Enhancements

- **[FIR]** Add a new diagnostic for ambiguous inject constructors. Namely, cases where a class is annotated with `@Inject`, defines a secondary constructor but no primary constructor. This is ambiguous, metro now asks you to pick a lane.
- **[FIR]** Add a new diagnostic for check against `private` contributions.
- **[FIR]** When rendering diagnostics in the IDE, use short names for classes since they are shown in context already.
- **[JVM/JS]** Generate `@JvmStatic` and `@JsStatic` annotations onto static-ish functions for better staticization on those platforms.
- **[docs]** Migrate doc site to Zensical. Works the same, fresh-ish coat of paint!

### Fixes

- **[FIR]** Fix not recognizing `FirDeclarationOrigin.Precompiled` origins when checking resolved default binding types. Previously we only considered `FirDeclarationOrigin.Library`, but incremental compilation uses `FirDeclarationOrigin.Precompiled` to differentiate. This would result in misreads of default binding types in some cases during IC.
- **[FIR]** When merging `@ContributesTo` types to graph supertypes, add the original interface as well. This ensures they are visible in ObjC exports, as the metro-generated contribution interfaces are normally excluded.
- **[IR]** Fix secondary inject constructors support when `generateContributionProviders` is enabled.
- **[IR]** Fix implicit class key lookup for map keys on source-declared `@Binds` declarations.
- **[IR]** Fix `implementsProviderType()` check in the compiler to only exactly match `Function0` types when `enableFunctionProviders` is enabled.
- **[IR]** Set `thisGraphInstance` field types as the graph impl type to avoid a Wasm issue.
- **[interop]** Fix `@ContributesSubcomponent.Factory` interop with square/anvil.
- **[interop]** Fix `@MergeSubcomponent.Factory` interop with zacsweers/anvil (anvil-ksp).
- **[docs]** Fix source links in Dokka API docs.
- **[docs]** Don't publish `**.internal.**` APIs in Dokka API docs.

### Changes

- `enableFunctionProviders` (i.e. `() -> T` syntax for providers) is now enabled by default. Previously this required opting in. The function-syntax form is now the **recommended** way to declare provider dependencies; `Provider<T>` is still supported but treated as a desugared alternative and a **warning** by default, similar to if you were to use `Function0` instead of `() -> T` syntax for functions. See the [metro-intrinsics](https://zacsweers.github.io/metro/latest/metro-intrinsics/) docs for more details.
- **[IR]** Remove deprecated `indexInOldValueParameters` use in IR for better `2.4.0`+ support.
- **[Gradle]** Promote `enableFunctionProviders` to stable.
- **[Gradle]** Remove deprecated `useAssistedParamNamesAsIdentifiers` property.
- **[Gradle]** Remove `deduplicateInjectedParams` property.
- **[Gradle]** Remove `enableKlibParamsCheck` property, use the new `compilerOptions` API.
- **[Gradle]** Remove `enableFullBindingGraphValidation` property, use the new `compilerOptions` API.
- **[Gradle]** Remove `enableGraphImplClassAsReturnType` property, use the new `compilerOptions` API.
- **[Gradle]** Remove `shrinkUnusedBindings` property, use the new `compilerOptions` API.
- **[metrox-android]** Change `MetroAppComponentProviders` accessor multibindings to expose function types instead of `Provider` types.
- **[metrox-viewmodel]** Change `MetroViewModelFactory` and `MetroViewModelMultibindings` accessor multibindings to expose function types instead of `Provider` types.
- Support Kotlin `2.4.0-Beta2`.
- Update embedded androidx.tracing to `2.0.0-alpha06`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@anddani](https://github.com/anddani)
- [@jonamireh](https://github.com/jonamireh)

1.0.0-RC2
---------

_2026-04-15_

This is the second release candidate for Metro 1.0!

This means that its _runtime_ APIs (`runtime`, `metrox` artifacts, Gradle plugin, etc) will be API stable unless annotated with an experimental annotation.

_Changes since RC1_

### Fixes

- **[FIR/IR]** Propagate `@HiddenFromObjC` annotations to more generated Metro classes' member declarations. This is a workaround to help avoid some gaps in K/N klib deserialization of generated files.
- **[IR]** Fix implicit bound type cache collisions.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@Daiji256](https://github.com/Daiji256)
- [@vRallev](https://github.com/vRallev)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

1.0.0-RC1
---------

_2026-04-13_

This is the first release candidate for Metro 1.0!

This means that its _runtime_ APIs (`runtime`, `metrox` artifacts, Gradle plugin, etc) will be API stable unless annotated with an experimental annotation.

### Enhancements

- **[FIR]** Detect and report circuit factory class name collisions from overloads of conflicting `@CircuitInject`-annotated functions.

### Fixes

- **[FIR]** Fix missing contribution hints for assisted factories.
- **[FIR]** Fix not propagating map keys and qualifiers if they're on the bound type arg rather than the class when `generateContributionProviders` is enabled.
- **[FIR]** Gracefully handle unresolved generic supertype type args.
- **[FIR]** Disable contribution providers on private constructors.
- **[FIR]** Fix cross-module resolution of `@DefaultBinding`.
- **[FIR]** Fix another eager `allSessions` lookup to avoid lockups in the IDE.
- **[FIR/IR]** Ensure qualifier annotations on explicit binding params are propagated to generated providers when `generateContributionProviders` is enabled.
- **[FIR/IR/Circuit]** Check for `@CircuitInject` on non-`@Inject`-annotated classes + improve diagnostic messaging.
- **[IR]** Check for matching parameter's default value first when copying default value expressions. Previously, if multiple parameters with the same type had default values, only one would be used.

### Changes

- Mark generated Circuit factories as `@Deprecated(HIDDEN)` + disable them in IDE as they're not necessary there.
- Add back deprecated `macosX64()`, `tvosX64()`, and `watchosX64()` targets for now due to [KT-78660 (comment)](https://youtrack.jetbrains.com/issue/KT-78660#focus=Comments-27-13603171.0-0).
- Test Android Studio Panda 3 stable.
- Test Android Studio Panda 4 canaries.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@asapha](https://github.com/asapha)
- [@heorhiipopov](https://github.com/heorhiipopov)
- [@kevinguitar](https://github.com/kevinguitar)
- [@LionZXY](https://github.com/LionZXY)
- [@Sultan1993](https://github.com/Sultan1993)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

0.13.2
------

_2026-04-06_

This is another small bugfix release for some issues with the new experimental Circuit code gen and `generateContributionProviders` features. Apologies for the churn! This should be the last of it, and is only necessary if you wanted to try out those new features.

### Fixes

- **[FIR/Circuit]** Add a diagnostic check for explicit return types for `@CircuitInject` presenter functions.

### Fixes

- **[FIR]** Fix map key generation for `generateContributionProviders` when the map key uses implicit class keys.
- **[FIR/Circuit]** Assume implicit return types for `@CircuitInject` functions are UI types.

0.13.1
------

_2026-04-06_

This is a small bugfix release for some issues with the new experimental Circuit code gen and `generateContributionProviders` features.

### Enhancements

- Add a `@ExposeImplBinding` annotation to disable `generateContributionProviders` behavior on a per-class basis.
- **[FIR]** Warn if injecting an impl type when `generateContributionProviders` and the class isn't annotated `@ExposeImplBinding`.

### Fixes

- **[FIR]** Fix Circuit code gen not reporting contribution hints for downstream compilations.
- **[FIR]** Don't generate contribution classes for `@ContributesTo`-annotated classes when `generateContributionProviders` is enabled.
- **[FIR]** Don't generate contribution classes for `@AssistedFactory`-annotated classes when `generateContributionProviders` is enabled.
- **[FIR]** Better ensure `enableCircuitCodegen` and `generateContributionProviders` work together when both enabled.
- **[IR]** Fix default parameter expressions not being copied when `generateContributionProviders` is enabled. This specifically affected scoped or private bindings.
- **[IR]** Fix qualifier annotations not being copied when `generateContributionProviders` is enabled.
- **[IR]** Don't link expect/actual declarations if the callee is a synthetic declaration. This avoids some non-obvious IC failures with `generateContributionProviders`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@kevinguitar](https://github.com/kevinguitar)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

0.13.0
------

_2026-04-04_

### New

#### Circuit codegen

Metro now includes experimental built-in support for [Circuit](https://slackhq.github.io/circuit/), a Compose-first architecture for building kotlin apps. See the [docs](https://zacsweers.github.io/metro/latest/circuit/) for more details.

In the long term, this will eventually move out to a separate plugin that can gracefully participate with Metro's code gen APIs. This is initially implemented within Metro to ease development.

#### `generateContributionProviders`

This release introduces a new `generateContributionProviders` API (Kotlin 2.3.20+) to optimize behavior with contributed APIs.

Up to now, Metro's aggregation APIs (i.e. `@Contributes*` binding annotations) have worked similar to Anvil, where the ultimately just generate `@Binds` declarations as simple shorthands for the consuming graphs. This comes with the caveat that the injected class _must_ be publicly visible if it's used outside of that module.

Now, if you enable the new `generateContributionProviders` feature, Metro will instead generate top-level `@Provides` declarations that mirror the injected class's inputs but only return its _bound type_. This means the annotated class can remain `internal`, which both helps encapsulation and incremental compilation.

```kotlin
interface Base

@ContributesBinding(AppScope::class)
@Inject
internal class Impl : Base

// Works across modules!
@DependencyGraph(AppScope::class)
interface AppGraph {
  val base: Base
}
```

The tradeoff is that `Impl` is no longer available directly on the graph. If you had any explicit code usages of `Impl`, you would have to remove those too in favor of purely the bound type.

#### [**[MEEP-1776]**](https://github.com/ZacSweers/metro/discussions/1776) `@DefaultBinding`

This release introduces a new `@DefaultBinding` annotation that allows for setting a default binding on _supertypes_ of contributed classes. This is useful for common base classes with generics that would otherwise require repetitive (or error-prone) explicit `binding<T>()` declarations in subtypes.

```kotlin
@DefaultBinding<BaseFactory<*>>
interface BaseFactory<T : BaseFactory<T>>

@ContributesIntoSet(AppScope::class) // now implicitly contributed as BaseFactory<*>
@Inject
class HomeFactory(...) : BaseFactory<HomeFactory>
```

### Enhancements

- **[IR]** Use more unique diagnostic names in IR diagnostics (previously just used `METRO_ERROR` for a general catch-all in a lot of places).

### Fixes

- **[IR]** Consider Anvil's `rank` parameter when processing contributed binding containers.
- **[IR]** When reporting qualifier mismatches, if a qualifier is absent on one declaration then the message will now say "absent" rather than the vague "null".

### Changes

- Support Kotlin `2.4.0-Beta1`.
- Removed `@Assisted.value`. See the [docs](https://zacsweers.github.io/metro/latest/injection-types/#assisted-injection) on why in case you missed this! TL;DR, Metro matches by parameter names going forward.
- Remove deprecated compiler options and Gradle extension properties.
    - `chunkFieldInits`
    - `transformProvidersToPrivate`
    - `publicProviderSeverity` (use `publicScopedProviderSeverity`)
    - `assistedIdentifierSeverity`
    - `generateThrowsAnnotation`

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@vRallev](https://github.com/vRallev)

### [Consider sponsoring Metro's development](https://www.zacsweers.dev/sponsoring-metro/)

0.12.1
------

_2026-03-30_

### Enhancements

- Support top-level FIR gen (contribution hints, function inject, etc) in Kotlin/JS on `2.3.21`+ and `2.4.0-Beta2`+.
- Support generic (top-level) function injection.

### Fixes

- **[FIR]** Make `allSessions` lookup lazy to avoid lockups in the IDE.
- **[IR]** Exclude generated data class `copy` functions from `@Includes` accessor candidates.
- **[IR]** Exclude destructuring component functions from `@Includes` accessor candidates.

### Changes

- Update shaded `androidx.tracing` to 2.0.0-alpha04.
- Update shaded Wire dependency to 6.2.0.
- Test Kotlin `2.4.0-Beta1`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@KevinGuitar](https://github.com/KevinGuitar)

0.12.0
------

_2026-03-24_

### New

#### [**[MEEP-2014]**](https://github.com/ZacSweers/metro/discussions/2014) Implicit class (map) keys

`MapKey.implicitClassKey` is a new API to allow for class-based map keys to have their class parameters inferred on classes and `@Binds` declarations.

This means that instead of redeclaring the annotated class in the key, for example `@ViewModelKey`, you can now omit it and it will be inferred.

```kotlin
@ViewModelKey // <-- implicitly HomeViewModel::class
@ContributesIntoMap(AppScope::class)
class HomeViewModel : ViewModel()
```

For classes, the implicit type is the annotated class. For `@Binds` declarations, the receiver or single parameter are the implicit type.

You may still specify an explicit type. The compiler will warn you if you specify a redundant one. If you need to suppress this diagnostic temporarily to ease migration, you can add `-Xwarning-level=MAP_KEY_REDUNDANT_IMPLICIT_CLASS_KEY:disabled` to your compiler arguments.

The compiler will also error if you attempt to do this on `@Provides` declarations, as those cannot be inferred.

Metro's first-party class-based map keys (like `@ClassKey`, `@ViewModelKey`, etc.) now support this. Custom map keys can opt-in to this by setting `MapKey.implicitClassKey` to true. See its doc for more details.

```kotlin
@MapKey(implicitClassKey = true)
annotation class ViewModelKey(val value: KClass<out ViewModel> = Nothing::class)
```

#### Misc

- **[metrox-viewmodel]** Add `mingwX64` target.

### Enhancements

- **[FIR]** Add diagnostic to ensure map key annotations support `FUNCTION` targets if they have a `@Target` annotation.
- **[FIR]** Improve annotation argument matching to only use fully resolved names or none at all. This helps avoid situations in the past with interop where an argument at the same index and type but different name could incorrectly be used.

### Fixes

- **[IR]** Fix `IllegalArgumentException` thrown when there are multiple top-level functions with the same name but only one is annotated with `@Inject`.
- **[IR]** Only store a given binding container's own provider factories in metro metadata. This resolves a bug where we could end up duplicate-processing upstream providers in dynamic factories.
- **[IR]** Fix a severity conversion compat function call for Kotlin 2.3.20+.
- **[IR]** Ensure stable sort of output `SuspiciousUnusedMultibinding` locations.
- **[IR]** Don't skip dynamic keys inherited from parent graphs when working with dynamic graphs.
- **[IR]** Propagate `@OptionalBinding` annotations to generated static factory creators if present.
- **[IR]** Preserve nullability when remapping parameters with generic layers.
- **[Runtime]** `IntoSet` and `IntoMap` no longer have a `Target` of `AnnotationTarget.CLASS`

### Changes

- The Metro compiler now requires JVM 21+. Note that the runtime JVM artifacts still target 11 unless otherwise documented.
- The Metro Gradle plugin now requires JVM 21+.
- The Metro Gradle plugin now requires Gradle 9+. Note that if you do not use Kotlin Gradle DSL, it may work on older versions but YMMV.
- The Metro Gradle plugin now targets Kotlin `2.2`.
- `@Assisted.value` is formally deprecated now. See the [docs](https://zacsweers.github.io/metro/latest/injection-types/#assisted-injection) on why in case you missed this! TL;DR, Metro matches by parameter names going forward.
- Metro's main branch now builds with Kotlin `2.3.20` but still targets Kotlin 2.2 for its runtime artifacts and supports 2.2.20 all to 2.4.0 dev builds in its compiler.
- Remove deprecated `macosX64`, `tvosX64`, and `watchosX64` targets.
- Update Kotlin 2.4 compat support from `2.4.0-dev-539` to `2.4.0-dev-2124`. This should support the upcoming IntelliJ 2026.1 release as well as the upcoming Kotlin `2.4.0-Beta1`.
- Test IntelliJ `2026.1 RC`.
- Update shaded Wire dependency to `6.1.0`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@Asapha](https://github.com/Asapha)
- [@ChristianKatzmann](https://github.com/ChristianKatzmann)
- [@grandstaish](https://github.com/grandstaish)
- [@jonamireh](https://github.com/jonamireh)
- [@kevinguitar](https://github.com/kevinguitar)
- [@svenjacobs](https://github.com/svenjacobs)
- [@vRallev](https://github.com/vRallev)

0.11.4
------

_2026-03-17_

### Fixes

- **[IR]**: Fix codegen error when a scoped binding in a separate compilation has a default value in its `@Inject` constructor.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@ChristianKatzmann](https://github.com/ChristianKatzmann)

0.11.3
------

_2026-03-16_

### Enhancements

- **[IR]**: When reporting suspicious unused multibindings, include a hint about their use in graph extensions if applicable.
- **[interop]**: Support `@ContributesBinding(..., multibinding = true)` interop with kotlin-inject-anvil.

### Fixes

- **[FIR]**: Don't use a memoizing sequence for all `FirSession` instances as it seems that the IDE will mutate the underlying source lists in some cases.
- **[FIR]**: Providers can now return instances of classes nested in the same container class.
- **[IR]**: Fix `Map<Class<*>, V>` map key interop in constructor injection paths when `enableKClassToClassMapKeyInterop` is enabled.
- **[IR]**: Fix codegen error when a scoped binding in a child graph supersedes the same-typed scoped binding from a parent graph and is used in a grandchild graph's multibinding. Basically, if graph A provides `Logger` and graph `B` also provides `Logger` (overriding `A`'s), graph `C` would incorrectly try to get it from `A` instead of `B`.
- **[IR]**: Fix duplicate binding error in multibindings when multiple contributed containers include the same shared multibinding-contributing container.
- **[IR]**: Fix `NoSuchFieldError` at runtime when sharded graphs access `@Includes` dependency properties.
- **[IR]**: Check parent classes for `@Origin` annotations when performing IR-based contribution merging.
- **[IR]**: Fix graph extensions inheriting stale bindings from ancestor graphs when a nearer parent already superseded them (e.g., a child's `@Binds` overriding a grandparent's `@Provides` of the same type).
- **[metrox-viewmodel-compose]**: Pass `CreationExtras` to the `createViewModel` lambda for `assistedMetroViewModel` when using `ManualViewModelAssistedFactory`.

### Changes

- Test Kotlin 2.3.20.
  - Note that all the 2.3.20 pre-releases were tested up to this release but are no longer tested after this release.
- Test Android Studio Panda 2
- Test Android Studio Panda 3 canaries
- Update shaded `androidx.tracing` to `2.0.0-alpha03`.
- Update shaded Wire dep to `6.0.0`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@hossain-khan](https://github.com/hossain-khan)
- [@hvisser](https://github.com/hvisser)
- [@jonamireh](https://github.com/jonamireh)
- [@scottjasso](https://github.com/scottjasso)
- [@tcmulcahy](https://github.com/tcmulcahy)
- [@vRallev](https://github.com/vRallev)

0.11.2
------

_2026-03-02_

### New

#### **`Class`/`KClass` map key interop**

This release introduces a special-cased opt-in `java.lang.Class` and `kotlin.reflect.KClass` interop on JVM/android compilations. While these types are not intrinsics of each other in regular code, they _are_ in annotations and are often used in `Map` multibindings. Metro can support these if you enable the `enableKClassToClassMapKeyInterop` option. When enabled, `java.lang.Class` and `kotlin.reflect.KClass` are treated as interchangeable in map key types, matching Kotlin's own annotation compilation behavior. This only applies to map keys because these are the only scenario where annotation arguments are materialized into non-annotation code (i.e. `@ClassKey(Foo::class) -> Map<Class<*>, V>`).

This is disabled by default (even if other framework interops like `includeDagger` are enabled) because this is purely for annotations interop and potentially comes at some runtime overhead cost to interop since `KClass` types are still used under the hood and must be mapped in some cases. It's recommended to migrate these to `KClass` and call `.java` where necessary if possible.

### Enhancements

- **[FIR]**: Report adhoc graph extension factories as these are unsupported in Metro (but apparently supported in Dagger!)
- **[FIR]**: Report a diagnostic error for usage of Dagger's `@LazyClassKey` as this is unsupported in Metro.
- **[IR]**: Report warning diagnostics for unused synthetic multibindings, as it's often a sign that the user accidentally bound them to the wrong supertype.
    ```
    warning: [Metro/SuspiciousUnusedMultibinding] Synthetic multibinding kotlin.collections.Map<kotlin.reflect.KClass<*>, BaseViewModel> is unused but has 4 source binding(s). Did you possibly bind them to the wrong type?

      SuspiciousUnusedMultibinding.kt:36:1
        HomeViewmodel contributes a binding of BaseViewModel
                                               ~~~~~~~~~~~~~
      SuspiciousUnusedMultibinding.kt:31:1
        AccountViewModel contributes a binding of BaseViewModel
                                                  ~~~~~~~~~~~~~
      SuspiciousUnusedMultibinding.kt:26:1
        SettingsViewModel contributes a binding of BaseViewModel
                                                   ~~~~~~~~~~~~~
      ...and 1 more

    Similar multibindings:
    - Map<KClass<*>, ViewModel>
    ```
- **[Gradle]**: Add IDE support docs link to `@RequiresIdeSupport` opt-in message.

### Fixes

- **[IR]**: Fix a code gen bug where `@Provides` graph parameters wouldn't correctly be used by scoped bindings directly held in that graph.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@inorichi](https://github.com/inorichi)
- [@jonapoul](https://github.com/jonapoul)

0.11.1
------

_2026-02-25_

### Enhancements

- **[Runtime]**: Give unique `outputModuleName` names to all JS/wasm artifacts.
- **[IR]**: Improve context hint for unreadable IR declarations when reporting errors.

### Fixes

- **[Runtime]**: Only propagate the minimum supported stdlib version (`2.2.20`) in runtime artifacts for JVM and native. Web artifacts unfortunately must target `2.3.0` since that's what Metro compiles against (star [KT-84582](https://youtrack.jetbrains.com/issue/KT-84582/coreLibrariesVersion-isnt-really-compatible-with-JS-or-WASM)).
- **[FIR]**: Don't run `BindingContainerCallableChecker` and `MultibindsChecker` diagnostics on value parameters.
- **[FIR]**: Fix parsing of enum arguments in qualifier annotations. We made a previous change for `0.11.0` to better handle top-level constants but this solution accidentally regressed enum constants support.
- **[IR]**: Fix root graph accessors with `@OptionalBinding` accidentally reporting missing bindings.
- **[IC]**: Workaround a kotlinc IC issue when `generateAssistedFactories` is enabled.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@hrach](https://github.com/hrach)
- [@JonasAtAmo](https://github.com/JonasAtAmo)
- [@segunfamisa](https://github.com/segunfamisa)

0.11.0
------

_2026-02-25_

### New

Metro now has an informal proposal system inspired by Kotlin KEEPs called [MEEPs](https://github.com/ZacSweers/metro/discussions/categories/meeps)! Importantly, the `P` in MEEP stands for _proposal_, not _process_. It's an informal system for myself and future maintainers to seek broader community input on newer, splashier features and changes to Metro going forward.

#### [**[MEEP-1826]**](https://github.com/ZacSweers/metro/discussions/1826) `@Assisted` parameters now rely on matching parameter names.

Historically, Dagger/Guice's `@Assisted` parameters allowed specifying a custom identifier via `@Assisted("some string")`, and Metro matched this behavior. However, this is a vestige of Java support, which did not include parameter names in bytecode until Java 8's `-parameters` flag.

Since Metro is in an all-Kotlin world and parameter names are a first-class citizen in Kotlin APIs, Metro is now leveraging that and phasing out support for implicit type matching and custom identifiers.

This means that `@Assisted` parameter names in assisted-inject constructors/top-level-functions _must_ match their analogous parameters in `@AssistedFactory` creators. No more matching by types, no more disambiguating with `@Assisted("customIdentifier")`.

```kotlin
// Before: Using type matching or custom identifiers
@AssistedInject
class Taco(
  @Assisted("name") val name: String,
  @Assisted("type") val type: String,
  @Assisted val spiciness: Int,
  val tortilla: Tortilla
) {
  @AssistedFactory
  interface Factory {
    fun create(
      @Assisted("name") name: String,
      @Assisted("type") type: String,
      @Assisted spiciness: Int
    ): TacoFactory
  }
}

// After: Using parameter name matching
@AssistedInject
class Taco(
  @Assisted val name: String,
  @Assisted val type: String,
  @Assisted val spiciness: Int,
  val tortilla: Tortilla
) {
  @AssistedFactory
  interface Factory {
    // Parameter names must match the constructor exactly
    fun create(name: String, type: String, spiciness: Int): TacoFactory
  }
}
```

To ease migration to this, this will be rolled out in phases.

1. Starting with this release, `@Assisted.value` is soft-deprecated. This is controlled by the `assistedIdentifierSeverity` Gradle DSL option, which is set to `WARN` by default in this release. This control allows for easy disabling or promotion to error.
2. In a future release, `assistedIdentifierSeverity` will be removed and `@Assisted.value` will be formally deprecated.
3. In a future release after that, `@Assisted.value` will be fully deleted and legacy behavior will be unsupported with Metro's first-party annotation.

Note that _interop_ annotations are not affected by this change, and any previous Dagger/Guice interop `@Assisted` annotation's custom identifiers will still be respected.

If you want to completely restore the legacy behavior, you can disable this new mode via `useAssistedParamNamesAsIdentifiers` Gradle DSL option. Note, however, that this option will eventually be removed.

#### [**[MEEP-1770]**](https://github.com/ZacSweers/metro/discussions/1770) Allow use of `() -> T` as `Provider` types.

Metro's primary provider type remains `Provider`, but as of this release there are a couple of important changes in this space to allow more idiomatic use.

1. `Provider` now implements `() -> T` on supported platfroms (all but Kotlin/JS).
2. There is a new `enableFunctionProviders` option to allow use of Kotlin's `() -> T` higher order functions. This is disabled by default, but will possibly be promoted to the default behavior in the future. Please share feedback in the linked MEEP.
    - This is inspired by kotlin-inject's support of the same feature, albeit with adjustments to work within Metro's existing `Provider` system.
    - On Kotlin/JS, the underlying `Function0` type will be wrapped/unwrapped like other `Provider` interop scenarios do. This limitation is because JS does not allow extending function types.

This now allows you to write code like this.

```kotlin
@DependencyGraph
interface AppGraph {
  val stringProvider: () -> String

  @Provides fun provideString(): String = "Hello, world!"
}

fun main() {
  val provider = createGraph<AppGraph>().stringProvider
  println(provider())
}
```

The primary caveat of this new feature is that, if enabled, it essentially prohibits using function types as regular bindings in your graph. If you rely on this behavior, you may need to migrate to something more strongly typed.

#### [**[MEEP-1769]**](https://github.com/ZacSweers/metro/discussions/1769) Introduce `@GraphPrivate` API.

Up to now, all bindings in graphs are implicitly available to all graph extensions.

Indicates this `@Provides` or `@Binds` declaration shall be _private_ to the graph it's provided in. This means the following:
- This binding **may not** be exposed directly via accessor.
- This binding **will not** be exposed directly to extensions of this graph.

This is a mechanism to enforce that annotated bindings cannot be directly leaked. It _may_ be depended on by any bindings _within_ this graph as an implementation detail or encapsulation.

This is useful for a few situations.
- Users may want certain bindings to stay confined to a given graph, such as a base `HttpClient`.
- Users may want to omit certain contributions to multibindings from leaking to extensions.
- Sometimes the same type may exist in multiple graph scopes, requiring use of qualifiers like `@ForScope` to disambiguate which one you need. By marking each provision in a graph as private, you can trust that parent graph instances are not being accidentally leaked to your extension's scope.

```kotlin
@DependencyGraph(AppScope::class)
interface AppGraph {
  @GraphPrivate
  @Provides
  @SingleIn(AppScope::class)
  fun provideCoroutineScope(): CoroutineScope = ...

  // Error
  val coroutineScope: CoroutineScope

  val loggedInGraph: LoggedInGraph
}

@GraphExtension
interface LoggedInGraph {
  // Error, no longer implicitly visible
  val coroutineScope: CoroutineScope
}
```

This feature is **experimental**, please share any feedback on the original MEEP.

#### Misc new stuff

- **[Runtime]**: Make `Provider` implement `() -> T` on applicable platforms (everything but Kotlin/JS).
- **[Runtime]**: Add new `@ExperimentalMetroApi` experimental annotation to better indicate which APIs are experimental and likely to change.
- **[Gradle]**: Add new `@RequiresIdeSupport` experimental annotation to better indicate which APIs require IDE support.
- **[Gradle]**: Add new `@ExperimentalMetroGradleApi` experimental annotation to better indicate which APIs are experimental and likely to change.
- **[Gradle]**: Add new `@DangerousMetroGradleApi` experimental annotation with `ERROR` severity to better propagate severity of certain APIs.
- **[FIR/Gradle]**: Add new `publicScopedProviderSeverity` property with a more narrow focus. The previous `publicProviderSeverity` is now deprecated and just calls through to this.

### Enhancements

- **[FIR]**: Disallow `_` assisted context parameter names in top-level function injection.
- **[FIR/IR]**: When generating class and provider factories now, the compiler dedupes non-assisted, non-optional injections of the same type key (i.e. type ± qualifier). This shrinks generated code size in (uncommon) scenarios where you inject the same type multiple types.
- **[IR]**: Significantly rework the IR pipeline.

Previously, Metro's IR would run in two passes:

1. Collect contribution data and transform `MetroContribution` interfaces.
2. Run all other transformations.

Now, Metro runs in a single pass. Most of Metro's core transformations are run in the first full pass, collects any _seen_ dependency graphs along the way, then they are processed at the end (rather than visit the whole IR tree a second time).

- **[Gradle]**: Allow `DiagnosticSeverity` metro extension properties to be configurable as `metro.*` gradle properties of the same name.
- **[Runtime]**: Remove atomicfu dependency from Metro's core runtime artifact. The base concurrency primitives are now built on `ReentrantLock` (JVM), a port of the stdlib's Lazy spinlock on (Native), and no-op on web targets.

### Fixes

- **[FIR]**: Improve optional binding member injections detection.
- **[FIR]**: Add `@HiddenFromObjC` to generated top-level composable classes for native compilations.
- **[FIR]**: Fix evaluation of top-level constants used in annotations like `@Assisted` or `@Named`.
- **[FIR/IR]**: Support generic `@BindingContainer` classes included via `@Includes` with concrete type arguments (e.g., `@Includes TypedBindings<Int>`). Type parameters are now properly propagated to generated factory classes and substituted during binding resolution.
- **[IR]**: Fix propagation of `Map` graph inputs down to graph extensions.
- **[IR]**: Guard against identity mappings (T -> T) to prevent infinite recursion when remapping generic types.
- **[IR]**: Fix directly providing a scoped `Map` instance not getting reused at injection sites.
- **[IR]**: Fix graph extensions not being able to replace `@Binds`-provided bindings from parent graphs.
- **[IR]**: Fix dynamic binding containers not being propagated to graph extensions in some cases.
- **[IC]**: Fix an IC edge case where generated assisted factory impl classes sometimes missed changes to injected constructor parameters in the target class.
- **[FIR/IR/Reports]**: Restructure reports to use hierarchical nesting instead of top-level concatenated names. This fixes 'file name too long' exceptions when generating reports for deeply nested graphs. For example, the report file `reports/keys-populated-test_Graph_ChildGraph.txt` will now be generated as `reports/keys-populated/test/Graph/ChildGraph.txt`
- **[IR/Sharding]**: Fix an issue where assisted inject classes are skipped while computing shard dependencies, which causes a failure while generating graph property accessors.
- **[IR/Sharding/Reports]**: Fix an edge case where assisted inject classes are not on the graph but are still included in list of bindings to be validated for sharding diagnostics.

### Changes

- `enableGraphSharding` is now enabled by default. Note this only kicks in (by default) for graphs with 2000+ bindings by default.
- `unusedGraphInputsSeverity` is now enabled to `WARN` severity by default.
- Mentioned in enhancements, but worth reiterating that the underlying concurrency primitives have changed in the runtime but should be an improvement as they now use more modern reentrant locks.
- Add Amper setup to installation docs (requires [AMPER-5095](https://youtrack.jetbrains.com/issue/AMPER-5095)).
- Test Kotlin `2.3.20-RC`.
- Test `Android Studio 2025.3.1.8 Panda 1 Patch 1`.
- Set minimum Gradle version to `8.8` via Gradle's not-so-obvious `GRADLE_PLUGIN_API_VERSION_ATTRIBUTE` API.
- Freshen up the doc site navigation to better organize with tabs.
- **[Gradle]**: Annotate `forceEnableFirInIde` and `compilerVersion` with `@DangerousMetroGradleApi`.
- **[Gradle]**: Annotate `generateAssistedFactories`, `enableTopLevelFunctionInjection` with `@RequiresIdeSupport`.
- **[Gradle]**: Annotate `generateContributionHintsInFir`, `supportedHintContributionPlatforms`, `enableKlibParamsCheck`, `patchKlibParams`, with `@ExperimentalMetroGradleApi`.
- **[Gradle]**: Annotate `enableFullBindingGraphValidation`, `shrinkUnusedBindings`, with `@DelicateMetroGradleApi`.
- **[Gradle]**: Deprecate `chunkFieldInits`, this will always be enabled in the future.
- **[Gradle]**: Deprecate `publicProviderSeverity`, this now just calls through to `publicScopedProviderSeverity`.
- **[Gradle]**: Promote `transformProvidersToPrivate` deprecation level to `ERROR`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@Egorand](https://github.com/Egorand)
- [@heorhiipopov](https://github.com/heorhiipopov)
- [@JoelWilcox](https://github.com/JoelWilcox)
- [@inorichi](https://github.com/inorichi)
- [@japplin](https://github.com/japplin)
- [@jonapoul](https://github.com/jonapoul)
- [@vRallev](https://github.com/vRallev)

0.10.4
------

_2026-02-13_

### Enhancements

- **[FIR]**: Add suspicious scope diagnostics for cases where a developer might accidentally try to contribute to a concrete `@Scope` class or graph-like class, as that's not usually what you want!
- **[FIR]**: Add a diagnostic error for function member injection parameters with default values as they are not currently supported.
- **[IR]**: Extend conflicting overrides diagnostic in synthetic graphs (graph extension impls, dynamic graphs) to also validate compatible annotations. This catches scenarios where you may accidentally contribute something like a `fun dependency(): Dependency` accessor _and_ `@Provides fun dependency(): Dependency` provider elsewhere, which previously resulted in undefined runtime behavior.
- **[IR]**: When reporting conflicting override types in synthetic graphs, underline the type and include the source location (when possible) to better indicate the issue.
- **[IR]**: Add a graph validation failure hint to report when a direct Map binding exists that cannot satisfy a Provider/Lazy map.
    - For example, the below snippet
      ```kotlin
      @DependencyGraph
      interface ExampleGraph {
        val mapSize: Int

        @Provides fun provideInt(map: Map<String, Provider<String>>): Int = map.size

        @DependencyGraph.Factory
        interface Factory {
          fun create(@Provides map: Map<String, String>): ExampleGraph
        }
      }
      ```

      Now yields this error trace

      ```
      error: [Metro/MissingBinding] Cannot find an @Inject constructor or @Provides-annotated function/property for: kotlin.collections.Map<kotlin.String, kotlin.String>

          kotlin.collections.Map<kotlin.String, kotlin.String> is injected at
              [ExampleGraph] ExampleGraph.provideInt(…, map)
          kotlin.Int is requested at
              [ExampleGraph] ExampleGraph.mapSize

      (Hint)
      A directly-provided 'Map<String, String>' binding exists, but direct Map bindings cannot satisfy 'Map<String, Provider<String>>' requests.

          IncompatibleMapValueType.kt:15:16
              @Provides map: kotlin.collections.Map<kotlin.String, kotlin.String>
                             ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~

      Provider/Lazy-wrapped map values (e.g., Map<K, Provider<V>>) only work with a Map **multibinding** created with `@IntoMap` or `@Multibinds`.
      ```

### Fixes

- **[IR]**: Gracefully handle skipping code gen for absent member-injected properties/single-arg setters.
- **[IR]**: Decompose `Map` graph factory inputs correctly so they can properly satisfy map requests on the graph.
- **[IR]**: Validate directly-provided map inputs from map-requesting injection sites.
- **[IR/Native]**: Fix mirror parameter check for providers in `object` classes in non-jvm compilations.

### Changes

- Deprecate the `generateThrowsAnnotations` option and make it no-op. This was only in place when debugging a past kotlin/native issue.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@scana](https://github.com/scana)

0.10.3
------

_2026-02-09_

### New

- Metro now has experimental support for Kotlin 2.4.0. At the time of writing, this is only really helpful if you are testing IDE support in IntelliJ 2026.1 EAPs.
- Metro's compiler now embeds `androidx.tracing` and can produce perfetto traces of its IR transformations.
- **[FIR]**: Metro now does early detection of whether or not it's running in the IDE or CLI. If it's in the IDE, Metro will disable any FIR generators that do not generate user-visible code.

### Enhancements

- **[FIR]**: When reporting diagnostics about types that are aliases, include the aliased type in the message. This is helpful for messages like below
    ```kotlin
    typealias UserId = String
    interface Bindings {
      // error: Binds receiver type `kotlin.String` is the same type and qualifier as the bound type `UserId (typealias to kotlin.String)`.
      @Binds fun String.bind(): UserId
    }
    ```
- **[FIR]**: Add full integration tests for FIR-based IDE features.
    - This is really only in the changelog because getting Android Studio to not show its blocking analytics consent dialog on CI might be the most difficult technical problem this project has faced so far and what's a changelog for if not the occasional itsfinallyover.gif bragging rights.
- **[IR]**: Use `androidx.collection` primitive and scatter collections in a few more places to further help improve memory performance.
- **[IR]**: Don't attempt to generate a graph impl if validation at any level in processing fails, as this could result in obscure extra errors getting reported after the relevant initial error.

### Fixes

- **[IR]**: Avoid `IllegalStateException: No value parameter found` issues when reconstructing dependency cycle stacks to report cycle errors.
- **[IR]**: Fix a scenario where bindings available in both graphs and their extensions didn't properly consolidate to one binding.
- **[Gradle]**: Make the `metrox-android` artifact single-variant (release only).

### Changes

- **[FIR/IR]** Add aliases for a bunch of "known" mappings for Kotlin IDE plugin versions to Kotlin versions. This is still best-effort but should hopefully be more robust, especially in situations like Android Studio canaries (which do not report real Kotlin versions). Please star this issue: https://issuetracker.google.com/issues/474940910
- **[FIR]**: One downside of the above is that it revealed that Android Studio Otter 3 is effectively running on Kotlin 2.2.0, which is just a bit too far back to still support. However, now that Studio is switching to monthly releases it should track upstream IJ changes much quicker and Studio Panda is in RC1 now.
    - Previously, an incompatible version could cause the IDE file analysis to hang or error out if IDE support was enabled. Now, Metro's IDE support will gracefully degrade on incompatible IDE versions. This includes Android Studio Otter and IntelliJ `2025.2.x` as of this version. Android Studio Panda and IntelliJ 2025.3 are tested and working though!
        ```
        2026-02-08 01:14:27,225 [  56672]   INFO - STDERR - [METRO] Skipping enabling Metro extensions in IDE. Detected Kotlin version '2.2.255-dev-255' is not supported for IDE use (CLI_ONLY).
        ```
- **[IR]**: Rework assisted inject bindings to be encapsulated by their consuming assisted factory bindings in graph validation.
    - This ensures these classes can't accidentally participate in `SwitchingProvider`s or valid cycle breaking with `DelegateFactory`, as both of those require `Provider` types and assisted-inject types' factories don't implement `Provider`.
- **[Gradle]**: Avoid deprecated `KotlinCompilation.implementationConfigurationName` API.
- `enableTopLevelFunctionInjection`, `generateContributionHintsInFir`, and `supportedHintContributionPlatforms` will error if enabled on Kotlin/JS with JS incremental compilation enabled as it turns out this does not yet support generating top-level declarations from compiler plugins with incremental compilation enabled.
    - Please star https://youtrack.jetbrains.com/issue/KT-82395 and https://youtrack.jetbrains.com/issue/KT-82989.
- Fold `2.3.20-dev-7791` compat into `2.3.20-Beta2` compat, meaning the former is no longer tested on CI.
- Fold `2.3.20-dev-5437` compat into `2.3.20-dev-5706` compat. This is to help Metro's main branch stay stable as the `5437` artifact came from a dev maven repo with ephemeral artifacts.
- Test Kotlin `2.3.20-Beta2`.
- Test Kotlin `2.3.10`.
- Test Kotlin `2.4.0-dev-539`.
- Drop testing of Kotlin `2.3.10-RC`.
- Metro now _compiles_ against Kotlin `2.3.0`. This allows it to test `2.4.0` builds, but is still compatible down to Kotlin `2.2.20`. Metro's runtime artifacts also explicitly have their language version still set to `2.2` (and `2.0` for the Gradle plugin).

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@kevinguitar](https://github.com/kevinguitar)
- [@DaniilPavlenko](https://github.com/DaniilPavlenko)
- [@heorhiipopov](https://github.com/heorhiipopov)
- [@C2H6O](https://github.com/C2H6O)

0.10.2
------

_2026-01-28_

### Enhancements

- **[FIR]** Add a diagnostic warning for `@IntoSet` callables returning collections, as these probably intended to use `@ElementsIntoSet`.
- **[IR]** Automatically patch [#1556](https://github.com/ZacSweers/metro/issues/1556) issues between Kotlin versions `[2.3.0 - 2.3.20-Beta2)` for any klib-using compilation or JVM compilation that enables the `-Xannotations-in-metadata` compiler option (which isn't enabled by default). This auto-patching is best effort and a fix in kotlinx is targeting `2.3.20-Beta2`. If you have any issues, it can be disabled via the `patchKlibParams` Gradle DSL property.

### Fixes

- **[IR]** Don't try class binding lookups for nullable types. These must always be explicitly provided.
- **[IR]** Disambiguate return-type overloads of generated `@Binds` functions for `@Contributes` annotations that contribute multiple interfaces of the same simple name but different package name.
- **[IR]** Skip assisted parameters when validating parameter type matching on native compilations.

0.10.1
------

_2026-01-23_

### Enhancements

- **[IR]** Add a dedicated `UNUSED_GRAPH_INPUT` diagnostic for `unusedGraphInputsSeverity` option.
- **[IR]** Reduce memory usage when processing long graph extension chains. This is a combination of a few things:
    - Using a (shaded) `ScatterMap` implementation from `androidx.collections`
    - Relinquishing binding lookup caches after graph validation completes
    - Caching IrBinding instances
    - Route almost all bindings through `BindingLookup` for lazy lookups rather than eagerly adding to the binding graph.
- **[IR]** Don't report subtypes of `Any` in similar binding hints.
- **[IR]** Don't report multibinding elements in similar binding hints (only report the multibinding itself if relevant).
- **[Graph Reporting]** Since all bindings are lazily retrieved from `BindingLookup` now, this will also cut down graph analysis report sizes, as they should now be almost entirely free of unused bindings.

### Fixes

- **[IR]** Fix exclusions not inherited from parent graphs.
- **[IR]** When reporting unused graph inputs on graph extensions, report the diagnostic on the original source declaration if possible.
- **[IR/Native]** Fix parameter type equality check in native compilations in constructor-injected class factories.
- **[IR/Compat]** Fix compatibiltiy for source-less diagnostics in Kotlin `2.3.20-Beta1`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@JoelWilcox](https://github.com/JoelWilcox)
- [@japplin](https://github.com/japplin)
- [@kevinguitar](https://github.com/kevinguitar)
- [@jonamireh](https://github.com/jonamireh)
- [@zsmb13](https://github.com/zsmb13)

0.10.0
------

_2026-01-19_

### Behavior Changes

- Enable `contributesAsInject` by default. See its docs for more details, but in short this means that `@Inject` is now optional on `@ContributesBinding`, `@ContributesIntoSet`, and `@ContributesIntoMap` annotated declarations.
  ```kotlin
  @ContributesBinding(AppScope::class)
  // @Inject // <-- now implicit!
  class TacoImpl(...) : Taco
  ```
- **[Gradle / FIR]** Enable FIR hint generation by default on Kotlin `2.3.20-Beta1` or later.
    - By extension, this resolves Metro's most subscribed issue ([#460](https://github.com/ZacSweers/metro/issues/460)) by enabling cross-module contribution/aggregation features in non-jvm/android compilations 🎉.
    - Note that there is a separate known kotlinc issue around qualifier annotations that affects native builds and is targeted for `2.3.20-Beta2`. Follow [#1556](https://github.com/ZacSweers/metro/issues/1556) for updates.
- **[Gradle / FIR]** Enable top-level function injection by default on Kotlin `2.3.20-Beta1` or later.
- **[Gradle / FIR]** Disable automatic transformation of providers to private + deprecate the option, as this results in less efficient code generation and somewhat unclear error messages. It's recommended to write a lint check in another static analysis tool if you want this, for example [this implementation from slack-lints](https://github.com/slackhq/slack-lints/blob/main/slack-lint-checks/src/main/java/slack/lint/DoNotCallProvidersDetector.kt).
  - Metro _may_ add an option for the inverse in the future. i.e., allow writing a private provider in source but then transform it to `internal` at compile-time.

### New

- Support `Map<K, Lazy<V>>` and `Map<K, Provider<Lazy<V>>` multibindings expressions.
- **[FIR/IR]** Report diagnostics for unmatched exclusions and replacements during contribution merging. These are written to `reportsDestination` if enabled, and should be used for debugging only.
- **[IR / Gradle]** Add new experimental `enableSwitchingProviders` option. If enabled, this changes code generation to use "switching providers" to defer classloading until a giving binding is actually requested.
  - This is analogous to Dagger's `fastInit` feature.
  - You should really only use this if you've benchmarked it and measured a meaningful difference, as it comes with the same tradeoffs (always holding a graph instance ref, etc.)
- **[IR / Gradle]** Add an `unusedGraphInputsSeverity` option to report diagnostics for unused _direct_ graph inputs. This includes any `@Provides` or `@Includes` parameters to graph factories or managed binding containers declared via the `@DependencyGraph.includes` annotation.
    - This is in addition to the existing `reportsDestination`-only diagnostic for unused bindings, but limited to bindings that we _know_ are not reused elsewhere and can thus safely soft-enforce at compile-time.
    - This matches a similar feature in Dagger.

### Enhancements

- **[IR]** Restructure graph validation and generation to be separate phases, allowing for whole-graph validation before any code gen runs and better optimizing shared bindings across graph extension hierarchies.
- **[IR]** Improve member injection error trace in graph validation.
    - Previously it would show something like this
      ```
      dev.zacsweers.metro.MembersInjector<test.FeatureScreen> is requested at
          [test.FeatureGraph] test.FeatureGraph#inject()
      ```
    - Now it will specify the injected type is being injected instead
      ```
      test.Dependency is requested at
          [test.FeatureGraph] test.FeatureScreen.dependency
      test.FeatureScreen is injected at
          [test.FeatureGraph] test.FeatureGraph#inject()
      ```
    - It now also reports the location at the exact member injection callable declaration, rather than the graph.
- **[IR]** Validate parameter type keys on native builds to help clarify encounters with [KT-83427](https://youtrack.jetbrains.com/issue/KT-83427). Example below:
    ```
    e: Mirror/create function parameter type mismatch:
      - Source:         com.example.navigation.NavigationProviders.navigationSerializationModule
      - Mirror param:   @com.example.app.navigation.NavigationSerializers kotlin.collections.Set<kotlinx.serialization.modules.SerializersModule>
      - create() param: kotlin.collections.Set<kotlinx.serialization.modules.SerializersModule>

    This is a known bug in the Kotlin compiler, follow https://github.com/ZacSweers/metro/issues/1556
    ```
- **[IR]** Avoid generating unnecessary `Provider` refcounts for bindings only used by graph injector functions.
- **[IR]** When reporting graph failures in dynamic graphs, report the original call location in error reporting.
- **[IR]** Optimize equals/hashCode in type keys. Benchmarks show a ~2% macro improvement.
- **[IR/Sharding]** Rebalance shard groups after computing shard bindings.
- **[Gradle]** Generalize support for sourcing default values from gradle/system properties + document.

### Fixes

- **[FIR]** Ensure hint functions generated by FIR hint generation match the visibility of the source contributor.
- **[FIR/IR]** Always check for `@Inject`-annotated constructor even if class is annotated. This is important for the `contributesAsInject` feature, as it would previously always use the primary constructor in these cases.
- **[FIR/IR]** Don't clear reports dir between FIR and IR compiler phases.
- **[IR]** Never eagerly init graph extension impls (scoped or not).
- **[IR]** Don't cache creator-less scoped graph extension impls in their parent graphs. This was initially implemented this way due to a misunderstanding to how Dagger generated subcomponents! Getters for graph extensions now always return new instances.
- **[IR]** Check for `open` or `final` modality on classes first before searching for injectable constructors.
- **[IR]** Mark all supertypes' member injections as dependencies of subtypes' member injections. That's a wordier way of saying that member-injecting a class `Dog` that extends `Animal` also depends on member-injected dependencies of `Animal`.
- **[IR]** Don't process companion objects of graphs or binding containers independently of their parent classes.
- **[IR/Native]** Work around `Abstract function '___' is not implemented in non-abstract class 'Impl'` info warnings from native compilations.
- **[IR/Dynamic Graphs]** Always check if a key is replaced by a dynamic type key when building binding graphs. Previously, some bindings would be added even if a dynamic key was available, resulting in unexpected `DuplicateBinding` errors.
- **[IC]** Record lookups of contributed classes when looking up hints from IR. Previously Metro only recorded a lookup of the generated hint function, which appears to not be enough for Kotlin 2.3.20.
- **[IC]** Link IR-generated hint function files back to source class via expect-actual tracker to link their compilations. This fixes an edge case where simply changing a contribution scope (or removing it) could leave behind a stale hint file that downstream compilations would incidentally read.

### Misc Changes

- **[IR]** Already mentioned above, but worth calling out again — creator-less scoped graph extensions _are no longer cached_ in their parent graphs. Accessors to this will always get new instances now.
- **[IR]** Report log files reported from within graph generation now use snake-cased fully-qualified names of the impl graph as the file name suffix.
- **[IR]** Do not report similar bindings when a missing binding has type `kotlin.Any`. In practice this reported all available bindings.
- **[interop-dagger]** Update to Dagger `2.58`.
- **[Docs]** Publish kdocs for guice/jakarta/javax interop and metrox artifacts to doc site.
- **[Docs]** Expand IDE support docs.
- **[Docs]** Update `adoption.md` docs about subcomponents interop.
- Test Kotlin `2.3.10-RC`.
- Test Kotlin `2.3.20-Beta1`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@neworld](https://github.com/neworld)
- [@JoelWilcox](https://github.com/JoelWilcox)
- [@C2H6O](https://github.com/C2H6O)

0.9.4
-----

_2026-01-09_

### Enhancements

- [IR] Support generation of scalar multibinding sets that use `@ElementsIntoSet` source bindings. Previously these would always use a `SetFactory` under the hood.
- [IR] Refactor multibinding getter logic to align with all other binding field/getter logic, allowing more precise generation of multibindings based on different contextual needs (scalar, `Provider`, etc representations).

### Fixes

- [IR] Fix accidental potential for runtime eager calls to non-initialized bindings in some multi-level multibinding scenarios.
- [IR] Always use a provider field if multiple provider and scalar refs are found. Previously we would possibly use just a scalar getter field wrapped in `InstanceFactory` for provider refs.
- [IR / Dagger Interop] Ensure `@BindsOptionalOf` bindings that are satisfied by scoped bindings use the scoped instance.
- [IR / Reports] Don't de-dupe alias/memberinject bindings in graph metadata reports if one is already present.

### Changes

- Remove `-checkdiscard` rules from embedded proguard rules.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@C2H6O](https://github.com/C2H6O)
- [@chrisbanes](https://github.com/chrisbanes)

0.9.3
-----

_2026-01-02_

Happy new year!

### Enhancements

- [FIR] Add diagnostic for multiple graph-like annotations on a single declaration.
- [IR] Stub `@Binds` expressions in origin points rather than graphs. This reduces unnecessary extra generated functions.
- [IR] Generate reusable getters for scalar-only dependencies that are used multiple times. This helps avoid `MethodTooLargeException` errors in the JVM.
- [IR] Detect suspicious member injections from inherited inject functions too.
- [IR] Don't try to validate graphs if `QualifierOverrideMismatch` errors were reported prior to graph validation. This helps reduce noise in failure cases, as it would otherwise also likely report `MissingBinding` errors caused by the source of the `QualifierOverrideMismatch` error.

### Fixes

- [FIR, Anvil Interop] Fix rank-based binding replacements getting dropped for multi-contribution classes in root graphs when contributions are from external modules.
- [FIR] Named annotation arguments in different order from declared parameters getting silently skipped.
- [FIR] Fix `Map<K, Provider<V>>` parameters to `@Provides` functions mistakenly unwrapping the Provider value type.
- [FIR] Disallow star projections in `@ElementsIntoSet` binding types.
- [FIR] Require exactly one generic type argument `@ElementsIntoSet` binding types.
- [IR, Anvil Interop] Fix rank-based binding replacements getting dropped for multi-contribution classes in graph extensions when contributions are from external modules.
- [IR] Prohibit duplicate map keys.
- [IR] Fix propagation of scoped multibinding sources to graph extensions.
- [IR] Don't eagerly validate duplicate bindings (only report them if used).
- [IC] Fix member injection metadata not always being written and causing IC issues with member inject function transformation.
- [Gradle] Report all tested Kotlin versions when emitting compatibility warnings.

### Changes

- Generated graph extension impls are now static nested classes rather inner classes. This should be a non-functional change.
- `DelegateFactory` property fields are now initialized in topological order rather just always first. This should be a non-functional change.
- [FIR] Change `SUSPICIOUS_MEMBER_INJECT_FUNCTION` diagnostic to be a warning instead of an error.
- Remove testing of 2.3.0 pre-releases. IntelliJ stable currently builds off Kotlin `2.3.2x` and Android Studio stable currently points to Kotlin `2.2.2x`.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@JoelWilcox](https://github.com/JoelWilcox)
- [@japplin](https://github.com/japplin)
- [@vRallev](https://github.com/vRallev)

0.9.2
-----

_2025-12-18_

### New

- [Gradle DSL + FIR] Configurable `nonPublicContributionSeverity` diagnostic that allows for configuring non-public contributions to warn or error. See its kdoc for full details.

### Enhancements

- [IR] Avoid deeply nested IR call chains for generated SetFactory/MapFactory multibindings that can cause `StackOverflowError`s in large graphs at compile-time.
- [IR] Short-circuit `visitCall` expressions in Metro IR transformation.
- [IR] Include fully qualified names of scopes when reporting incompatible scope binding errors.

### Fixes
- [IR] Don't apply `replaces` effect from excluded contributions in cross-module scenarios.
- [IR] Fix binding replacements getting dropped in classes with multiple contributions in graph extensions.
- [IR] Fix dynamic graph bindings not being propagated to graph extensions.
- [IR] Fix detection of `internal` contributions from non-friend compilations in IR contribution merging.
- [IR] Fix detection of `internal` contributions from friend compilations in IR contribution merging. Not a typo, turns out both scenarios were misbehaving in different ways.

### Contributors

Special thanks to the following contributors for contributing to this release!

- [@JoelWilcox](https://github.com/JoelWilcox)
- [@ansman](https://github.com/ansman)
- [@jingibus](https://github.com/jingibus)
- [@mateherber-jt](https://github.com/mateherber-jt)
- [@vRallev](https://github.com/vRallev)

0.9.1
-----

_2025-12-16_

This is a bufix release to fix compatibility with kotlinc `2.3.0`. There was a bug in Metro's compatibility layer that caused it to not realize it could use the `2.3.0-x` compatibility code with Kotlin `2.3.0` final. This release is otherwise identical to `0.9.0`.

This release also remains backward-compatible all the way to Kotlin `2.2.20` (including all the 2.3.0 preview releases) and forward compatible to `2.3.20` dev builds. See the [compatibility docs](https://zacsweers.github.io/metro/latest/compatibility/) for a full table of compatible versions.

0.9.0
-----

_2025-12-15_

This release significantly improves the runtime performance of Metro-generated graphs, bringing them to parity with Dagger components' typical runtime performance (without fastInit enabled).

- 🚀 Improves graph init runtime performance in large graphs by **30–40%**
- 🤏 Reduces generated graph code size by **60–70%** (even higher if you heavily use multibindings)
- [docs] Add runtime benchmarks to performance docs: https://zacsweers.github.io/metro/latest/performance#runtime-performance
- [docs] Refresh build performance docs: https://zacsweers.github.io/metro/latest/performance#build-performance
- [docs] Add a new quick start doc: Last bit: Metro now has a quick start doc! https://zacsweers.github.io/metro/latest/quickstart/
- **Behavior change**: When using top-level function injection, the generated class now has the same name as the function. Previously it was suffixed with `Class`.
- **New**: Experimental support for sharding large graphs. For extremely large dependency graphs on the JVM, their generated implementations could exceed the JVM class size limit. To avoid this, Metro now supports sharding within graphs (as needed) to distribute initialization code across multiple inner _shard_ classes. This is currently disabled by default but can be enabled via the `enableGraphSharding` Gradle DSL property.
- **New**: Support `@Provides` properties with `@JvmField` annotations.
- **Enhancement**: Avoid unnecessary intermediate `Provider` instance allocations during graph expression gen. This means that when a direct type is requested in code gen, Metro will skip instantiating the intermediate `MetroFactory` instance if possible, avoiding unnecessary allocations.
- **Enhancement**: Don't always generate accessors for multibinding contributors. This is no longer necessary now that we also avoid provider instance allocations, and should significantly reduce generated method counts if using a lot of multibindings.
- **Enhancement**: Include graph roots in `Provider` refcounting. Previously, when detecting if `Provider` instance were used multiple times, Metro only checked for usages from other bindings.
- **Enhancement**: For multibindings that would use `Provider` elements/values, mark their sources as provider-accessed in refcounting.
- **Enhancement**: Don't generate provider fields for graph self instances unless necessary.
- **Enhancement**: Improve accuracy of diagnostic location when reporting graph validation issues from binding callable declarations.
- **Enhancement**: Validate bindings from interop with Dagger `@BindsOptionalOf` lazily.
- **Enhancement**: [graph analysis] Title graph edges with semantically meaningful descriptions of the edge type. They should read a bit more like plain English.
- **Enhancement**: [graph analysis] Better handle visualizing bound instance inputs.
- **Enhancement**: [graph analysis] Better visualize member injection from graph injectors.
- **Enhancement**: [metrox-viewmodel] Allow viewmodel map keys on callable and type targets.
- **Fix**: Ensure IC lookups are recorded for all merged contributions.
- **Fix**: Fix `newInstance()` args not stripping `Lazy` in top-level function inject classes.
- **Fix**: Allow `Any` to be a `binding<...>()` type if no explicit supertypes are declared.
- **Fix**: Mark `MembersInjected` bindings as deferrable in graph metadata reporting.
- **Fix**: Use eager graphs for dominator tree analysis.
- **Fix**: Don't apply `replaces` effect from excluded contributions (regular and binding containers).
- **Fix**: Improve error messaging and hints when invisible map keys are detected.

Special thanks to the following contributors for contributing to this release!

- [@ansman](https://github.com/ansman)
- [@bherbst](https://github.com/bherbst)
- [@hossain-khan](https://github.com/hossain-khan)
- [@izantech](https://github.com/izantech)
- [@jingibus](https://github.com/jingibus)
- [@jonamireh](https://github.com/jonamireh)
- [@jonhan](https://github.com/jonhan)
- [@kevinguitar](https://github.com/kevinguitar)
- [@mateherber-jt](https://github.com/mateherber-jt)
- [@neworld](https://github.com/neworld)
- [@ritesh-singh](https://github.com/ritesh-singh)
- [@zsmb13](https://github.com/zsmb13)

0.8.2
-----

_2025-12-04_

- **Fix**: Avoid JDK 21 `List.removeFirst()` call in the compiler artifact. That said, Metro's compiler may move to JDK 21+ in the future (note this is separate from the runtime JVM targets).
- **Fix**: Fix accidental `androidx.test` transitive dependency in `metrox-viewmodel-compose` artifact.

0.8.1
-----

_2025-12-03_

- **New**: Experimental support for Kotlin `2.3.20` dev builds. See the [compatibility docs](https://zacsweers.github.io/metro/latest/compatibility/) for tested versions.
- **Fix**: Follow chained alias bindings when ref-counting used bindings in property collection.
- **Fix**: Fix `@ViewModelAssistedFactoryKey` KClass key type to use `out ViewModel` instead.

Special thanks to [@ansman](https://github.com/ansman) and [@jisungbin](https://github.com/jisungbin) for contributing to this release!

0.8.0
-----

_2025-12-01_

- **New**: New `dev.zacsweers.metro:metrox-android` artifact for Android `AppComponentFactory` support. See the [docs](https://zacsweers.github.io/metro/latest/metrox-android) for more information.
- **New**: New `dev.zacsweers.metro:metrox-viewmodel` and `metrox-viewmodel-compose` artifacts for AndroidX `ViewModel` support. See the [docs](https://zacsweers.github.io/metro/latest/metrox-viewmodel) ([compose docs](https://zacsweers.github.io/metro/latest/metrox-viewmodel-compose) ) for more information.
    - > Should I use this?

      - Well, that's up to you! This artifact is mostly for projects coming from heavy use of more vanilla Android architecture components or `hiltViewModel()` use. Modern Android apps should use higher level architectures like Circuit* (Disclosure: I am one of the authors of Circuit, and I'm a big fan of it!), Voyager, etc. that abstract away `ViewModel` management.

- **New**: Add `generateMetroGraphMetadata` Gradle task that writes a merged JSON dump of all binding graphs in the project. This can be chained from the `GenerateGraphMetadataTask` for further processing.
- **New**: Add `analyzeMetroGraph` Gradle task that performs comprehensive graph analysis including fan-in/fan-out, betweenness centrality, dominator analysis, and longest path detection.
- **New**: Add `generateMetroGraphHtml` Gradle task that generates interactive HTML visualizations of dependency graphs using ECharts. Features include force/circular layouts, filtering by package/scope/synthetic bindings, metrics heatmaps, and longest path highlighting. See the [graph analysis docs](https://zacsweers.github.io/metro/latest/graph-analysis) for more information.
- **New**: Add `MetroArtifacts` Gradle API for accessing Metro reports and graph metadata directories.
- **New**: Add `supportedHintContributionPlatforms` Gradle DSL property to manually override supported hint contribution generation on different platforms. By default this computes default supported platforms based on the platform and Kotlin tooling version.
- **API Change**: Rename `generateJvmContributionHintsInFir` Gradle DSL property to `generateContributionHintsInFir`. Note this property/mode still doesn't really work and is highly experimental at the moment.
- **Behavior Change**: Add `@DelicateMetroGradleApi` annotations to relevant Gradle extension APIs.
- **Behavior Change**: The `generateContributionHints` property now computes defaults per platform and per Kotlin compilation as a `convention` and can be overridden.
- **Behavior Change**: All non-final classes with member injections or that extend classes with member injections must now be annotated with `@HasMemberInjections`. This is enforced with a new diagnostic check.
- **Enhancement**: Lazily validate multibindings. Previously, multibindings were validated eagerly even if they were unused in a graph.
- **Enhancement**: Report all duplicate bindings errors during graph construction rather than failing at first.
- **Enhancement**: Support `FirFunctionCall` evaluation in annotation arguments during FIR.
- **Enhancement**: Order before the Compose compiler on Kotlin 2.3.0+.
- **Enhancement**: Only print Metro Gradle version configuration mismatch warnings once rather than per-compilation.
- **Enhancement**: Report Metro Gradle configuration issues to Gradle's `Problems` API.
  - While this is nice for the IDE integration/Develocity integration, it's wholly hidden away from CLI users. So, Metro will still print these warnings to console too.
- **Fix**: Support member injection of classes that have no member injections but do extend superclasses with member injections.
- **Fix**: Catch more `IrErrorType` error types cases and report context/advice where possible.
- **Fix**: Dedupe binding containers contributed to both parent and child graphs.
- **Fix**: Fix support for Anvil's `exclude` argument in dependency graph annotations when Anvil interop is enabled.
- **Fix**: Fix colliding reports destinations in KMP projects by disambiguating with the target path as another subdir indirection.
- **Fix**: Fix qualifiers not being propagated to generated `MembersInjector` classes for multibindings.
- **Fix**: Remove misleading "doesn't appear to be visible to this compilation" hint, as this hint was misreporting.
- **Fix**: Fix not reserving properties multibinding contributors that are behind aliases.
- **Fix**: Stub hint function bodies if FIR-generated.
- **Fix**: Hide FIR-generated hint functions.
- **Fix**: Full support injected Java fields from Dagger-processed Java supertypes.
- **Fix**: Use correct type args for empty map provider return types.
- **Fix**: Add Dagger's internal `SetFactory`, `MapFactory` and `MapProviderFactory` to known Dagger ClassIds in `Provider` interop.
- **Removed**: Removed deprecated `enableScopedInjectClassHints` Gradle DSL property.
- **Removed**: Removed deprecated `enableStrictValidation` Gradle DSL property.
- **Removed**: Removed deprecated `contributesGraphExtension` Gradle DSL property.
- **Removed**: Removed deprecated `contributesGraphExtensionFactory` Gradle DSL property.
- **Removed**: Removed deprecated `optionalDependencyBehavior` Gradle DSL property.
- **Removed**: Removed deprecated `OptionalDependencyBehavior` Gradle plugin class.
- **Removed**: Removed deprecated `includeAnvil` Gradle DSL function.
- **Removed**: Removed deprecated `ContributesGraphExtension` annotation.
- **Removed**: Removed deprecated `OptionalDependency` annotation.

Special thanks to the following contributors for contributing to this release!

- [@yschimke](https://github.com/yschimke)
- [@jonapoul](https://github.com/jonapoul)
- [@kevinguitar](https://github.com/kevinguitar)
- [@jonamireh](https://github.com/jonamireh)
- [@zsmb13](https://github.com/zsmb13)
- [@bjdodson](https://github.com/bjdodson)
- [@consp1racy](https://github.com/consp1racy)

0.7.7
-----

_2025-11-19_

- Add `MetroCompilerPluginRegistrar.pluginId` for forward compatibility with Kotlin `2.3.0`'s new API.

0.7.6
-----

_2025-11-17_

- **Fix**: Record IC lookups for merged supertypes to graph extensions.
- **Fix**: Optimize `checkScope()` diagnostics in errors by checking if roots are empty first.
- **Fix**: Fix diagnostic when an `@Multibinds`-annotated Map uses an enum as a key.
- **Fix**: Fix Dagger interop error messages when validating `@Module`s with constructor-injected fields to match errors for `@BindingContainer`s.
- **Fix**: Catch `IrErrorType` error types earlier when generating missing binding hints.
- **Fix**: Fix IC edge case when restoring a deleted contributed binding container.
- Update shaded Okio to `3.16.3`.
- Build against Gradle `9.2.1`.

Special thanks to [@jonamireh](https://github.com/jonamireh), [@neworld](https://github.com/neworld), and [@JoelWilcox](https://github.com/JoelWilcox) for contributing to this release!

0.7.5
-----

_2025-11-07_

- **New**: Add Guice interop. This is largely focused on Guice's `Provider` type, annotations, and existing interop with jakarta.inject annotations.
    ```kotlin
    metro {
      includeGuice()
    }
    ```
- **Enhancement**: Improve IR caching layer with supertype caching.
- **Enhancement**: Add diagnostic to check for `Array` properties in map key annotations that unwrap values.
- **Enhancement**: Add diagnostic to check multibinds map keys are valid (primitives, strings, `KClass`, annotation classes, not arrays).
- **Enhancement**: Improve multibinding star project checks.
- **Enhancement**: Nudge `@Binds` functions toward `private` visibility like `@Provides` functions now that it's fully supported.
- **Fix**: Don't treat `l` as an illegal char in name allocating. This was supposed to be `;`.
- **Fix**: Ensure all reserved properties by child graphs get properties in parents. Previously, there were some cases for bindings that were unused in the parent and otherwise did not meet the criteria for having a backing property would get missed in binding property collection.
- **Fix**: Fix compiler crash when injecting a target type with star generics.
- **Fix**: Fix `ClassCastException` when accessing a `Provider` contributed from a `dagger.Module`.
- Split `javax` and `jakarta` interop APIs into separate artifacts from dagger for reuse.

Special thanks to [@jonamireh](https://github.com/jonamireh) for contributing to this release!

0.7.4
-----

_2025-11-04_

- **Fix**: Support more than 32 parameters to Graph factories.
- **Fix**: Support more than 32 accessors in Graphs.
- **Fix**: Transform `INSTANCE` access types for `GraphDependency` bindings.
- **Fix**: Fix ordering of setter member injection parameters when reading injectors across modules.
- [change] When generating reports, create directory structures matching packages rather than generating all to one top-level dir.

Special thanks to [@jonamireh](https://github.com/jonamireh), [@kevinguitar](https://github.com/kevinguitar), and [@JoelWilcox](https://github.com/JoelWilcox) for contributing to this release!

0.7.3
-----

_2025-11-02_

- **New**: Support interop with Dagger/Anvil-generated member injector classes.
- **Enhancement**: Skip reading members when loading externally compiled member injector classes. Parameters are now computed from their static `inject*` functions.
- **Enhancement**: Improve logic for avoiding reserved keywords or illegal character for names in more platforms.
- **Enhancement**: Inline empty multibinding expressions in code gen.
- **Enhancement**: Better detect static-ish functions in generated Kotlin factories from Dagger/Anvil interop.
- **Enhancement**: Cache members injector binding lookups.
- **Enhancement**: Don't double-lookup members injectors already computed from roots.
- **Enhancement**: Support Kotlin `2.3.0-Beta2`.
- **Enhancement**: Test against Kotlin `2.2.21`.
- **Enhancement**: Improve generated graph impl declaration checks.
- **Fix**: Work around "LookupSymbols are not yet converted to ProgramSymbols" issue ([KT-80412](https://youtrack.jetbrains.com/issue/KT-80412)) in incremental compilation by avoiding using `$$` prefixes in generated class names.
- **Fix**: Fix interop support for two layers of `Provider` interop in map multibindings (i.e. `Provider<Map<Key, Provider<Value>>`).
- Deprecate `includeAnvil()` Gradle DSL function in favor of more specific `includeAnvilForDagger()` and `includeAnvilForKotlinInject()` functions.
- Move interop annotations controls to compiler. For Gradle users, there's mostly no change (other than the above). For users of any other build system, this makes it a bit easier to reuse the interop annotations logic.
- [docs] Add compatibility docs: https://zacsweers.github.io/metro/latest/compatibility/. Metro supports a moving range of Kotlin versions, this page captures the tested versions for each release.
- [docs] Add stability docs: https://zacsweers.github.io/metro/latest/stability/

Special thanks to [@jonamireh](https://github.com/jonamireh), [@hossain-khan](https://github.com/hossain-khan), and [@l2hyunwoo](https://github.com/l2hyunwoo) for contributing to this release!

0.7.2
-----

_2025-10-22_

- **Fix**: Fix eager initialization of some bindings going into multibindings.
- **Fix**: Fix injection of `Lazy`-wrapped multibindings.

0.7.1
-----

_2025-10-21_

**🚨 This release has a severe bug in multibinding code gen, please use 0.7.2 instead!**

- **New**: Add missing dependency hints for missing bindings errors
    ```
    [Metro/MissingBinding] Cannot find an @Inject constructor or @Provides-annotated function/property for: FooImpl

        FooImpl is injected at
            [AppGraph] Bindings.bind: FooImpl
        Base is requested at
            [AppGraph] AppGraph.base

    (Hint)
    'FooImpl' doesn't appear to be visible to this compilation. This can happen when a binding references a type from an 'implementation' dependency that isn't exposed to the consuming graph's module.
    Possible fixes:
    - Mark the module containing 'FooImpl' as an 'api' dependency in the module that defines 'Bindings' (which is requesting it).
    - Add the module containing 'FooImpl' as an explicit dependency to the module that defines 'AppGraph'.
    ```

- **Enhancement**: Improve code generation around multibinding collection builders and contributors, using more lazy getters in graph code gen.
- **Enhancement**: Short-circuit empty map providers to `emptyMap()`.
- **Enhancement**: Support default values for assisted parameter arguments in top-level function injection.
- **Enhancement**: Allow using `@Contributes*` annotations on assisted factories with `contributesAsInject` enabled.
- **Enhancement**: Allow `@OptionalBinding` annotation to be customizable/replaceable.
- **Change**: Deprecate `@OptionalDependency` in favor of `@OptionalBinding`. Same behavior, just a slightly more consistent name.
- **Fix**: Compute `Optional` instance lazily when requested as a `Provider<Optional<T>>` and the underlying optional is not empty. Only applies to `@BindsOptionalOf` interop.
- **Fix**: Don't generate duplicate `init()` functions when chunking initializers if graphs already have an explicit `init()` function.
- **Fix**: Fix support for assisted inject with no assisted params.
- **Fix**: Detect platform types in just the `kotlin` package. Previously it missed any that didn't have multiple package segments.
- **Fix**: Align unused context parameter special names on Kotlin 2.3.x.
- Remove `2.3.0-dev-7984` compat (superseded by `2.3.0-Beta1`).

Special thanks to [@Lavmee](https://github.com/Lavmee), [@kevinguitar](https://github.com/kevinguitar), and [@jackwilsdon](https://github.com/jackwilsdon) for contributing to this release!

0.7.0
-----

_2025-10-17_

### Dynamic Graphs

Dynamic graphs are a powerful new feature of the Metro compiler that allows for dynamically replacing bindings in a given graph. To use them, you can pass in a vararg set of _binding containers_ to the `createDynamicGraph()` and `createDynamicGraphFactory()` intrinsics.

```kotlin
@DependencyGraph
interface AppGraph {
  val message: String

  @Provides fun provideMessage(): String = "real"
}

class AppTest {
  val testGraph = createDynamicGraph<AppGraph>(FakeBindings)

  @Test
  fun test() {
    assertEquals("fake", testGraph.message)
  }

  @BindingContainer
  object FakeBindings {
    @Provides fun provideMessage(): String = "fake"
  }
}
```

This is particularly useful for tests. See their docs for more information: [Dynamic Graphs](https://zacsweers.github.io/metro/latest/dependency-graphs/#dynamic-graphs).

This API is experimental and may change in the future, please report any issues you encounter!

### Implicit `@Inject` behavior on (most) `@Contributes*`-annotated types

Up to this point, Metro has always required you to use `@Inject` on most `@Contributes*` annotated types. However, this can feel a bit repetitive and tedious. In this release, there is a new `contributesAsInject` option that can be enabled that will treat all `@Contributes*` annotated types as `@Inject` by default. You can still use `@Inject` on classes to be explicit, and if you have multiple constructors you must still use `@Inject` on the constructor you want to be used.

_The only exception to this is `@ContributesTo`, which isn't applicable to injected types._

This is disabled by default to start but will likely become the default in a future release.

```kotlin
@ContributesBinding(AppScope::class)
// @Inject // <-- now implicit!
class TacoImpl(...) : Taco
```

### Other Changes

- **Behavior change**: Remove `assistedInjectMigrationSeverity` DSL. You must now move fully to using `@AssistedInject` annotations for assisted types.
- **New**: Allow exposing assisted-injected classes on a graph with qualifier annotations via `@Provides` declarations. This means you could, for example, write a provider like so:
    ```kotlin
    @Provides @Named("qualified")
    fun provideTaco(factory: Taco.Factory): Taco = factory.create("spicy")
    ```
- **New**: Add diagnostic disallowing qualifier annotations directly on `@AssistedInject`-annotated classes.
- **New**: Add `wasmWasi` targets to Metro's runtime.
- **New**: Add diagnostic to report positional arguments use in custom interop annotations. See the [interop docs](https://zacsweers.github.io/metro/latest/interop#diagnostics) for more information. This is disabled by default but can be configured via the `interopAnnotationsNamedArgSeverity` option.
- **New**: Support context parameters on top-level injected functions. See the [docs](https://zacsweers.github.io/metro/latest/injection-types/#context-parameters) for more information.
- **New**: Improve diagnostic checks around binding container arguments to annotations and graph creators.
- **New**: Add a diagnostic to warn on suspicious injection of unqualified object classes.
- **Enhancement**: Add diagnostic for providing a constructor-injected class with a different scope than the class (if the class has a scope).
- **Enhancement**: Allow replacing/excluding binding containers by `@Origin` annotations.
- **Fix**: Don't use interoped annotation arguments at matching indices if their name does not match the requested name.
- **Fix**: Trace all member injection dependencies from supertypes in graph reachability computation.
- **Fix**: Use compat `getContainingClassSymbol()` (fixes Kotlin 2.3.0-x compatibility).
- **Fix**: Better escape field names to be valid in JVM.
- **Fix**: Don't double-invoke `Optional` binding fields.
- **Fix**: Don't report duplicate bindings if injectors for both a parent and child class are present on a graph.
- **Fix**: Look up correct target class ID for computed member injectors in `BindingLookup`.
- **Fix**: Don't allow binding containers to be `inner` classes.
- **Fix**: Don't allow binding containers to be local classes.
- **Fix**: Don't allow binding containers to be anonymous objects.
- **Fix**: Fix wrong parent graph name in `IncompatiblyScopedBindings` hint.
- **Fix**: Fix replacements for regular contributed types not getting processed in graph extensions.
- **Fix**: Don't re-process contribution merging for generated graph extension impls during graph node creation.
- **Fix**: Don't reserve provider fields for custom wrapper types like interoped `Optional` types, avoiding accidental eager initialization in cycles.
- Change the warning key for redundant provides to more specific `REDUNDANT_PROVIDES`.

Special thanks to [@erawhctim](https://github.com/erawhctim) and [@CharlieTap](https://github.com/CharlieTap) for contributing to this release!

0.6.10
------

_2025-10-11_

### Optional Dependency Behaviors

Graph accessors can now expose optional dependencies, just use `@OptionalDependency` on the accessor. Note that the accessor _must_ declare a default body that Metro will use if the dependency is absent.

```kotlin
@DependencyGraph
interface AppGraph {
  @OptionalDependency
  val message: String
    get() = "Absent!"
}
```

There are a couple of optional configuration for Metro's optional dependency support that can be configured via the `optionalDependencyBehavior` Gradle DSL:

- `DISABLED` - Disallows optional dependencies entirely.
- `REQUIRE_OPTIONAL_DEPENDENCY` - Requires optional dependency _parameters_ to also be annotated with `@OptionalDependency`. This may be preferable for consistency with accessors and/or explicitness.
- `DEFAULT` - The default behavior as described above — accessors must be annotated with `@OptionalDependency` with default bodies and parameters just use default value expressions.

### Other changes

- **New**: Add interop for Dagger `@BindsOptionalOf`. Note this is currently only limited to `java.util.Optional`.
- **Enhancement**: Improve error messages for unexpected `IrErrorType` encounters.
- **Enhancement**: Add configurable `statementsPerInitFun` to option to control the number of statements per init function. Only for advanced/debugging use.
- **Fix**: Allow `@Includes` types themselves (i.e., not their accessors) to be dependencies in generated graphs.
- **Fix**: Allow multiple graph extension factory accessors of the same factory type on parent graphs.
- **Fix**: Report all missing `@Provides` body diagnostics rather than returning early.
- **Fix**: Allow `open` members from abstract graph class superclasses to be accessors.
- **Fix**: When detecting default function/property getter bodies in graph accessors, check for `open` modality as well.
- **Fix**: Don't duplicate includes accessor keys across multiple parent context levels.
- **Fix**: Fix not respecting ref counting when allocating provider fields for constructor-injected class providers. This should reduce generated graph code size quite a bit.

Special thanks to [@ChristianKatzmann](https://github.com/ChristianKatzmann) for contributing to this release!

0.6.9
-----

_2025-10-07_

This release introduces new experimental support for multiple compiler and IDE versions. The primary goal of this is to better support running Metro's FIR extensions across different IntelliJ Kotlin Plugin versions and make IDE support more robust, and general compiler compatibility falls out of that more or less for free. This is experimental and only going to target _forward_ compatibility.

- **New**: Report more IR errors up to a maximum. The default is `20`, but is configurable via the `maxIrErrors` Gradle DSL option. If you want to restore the previous "fail-fast" behavior, you can set this value to `1`.
- **New**: Generate specific containing names in Kotlin 2.3.0+ when generating top-level functions for hint gen.
- **Behavior change**: Assisted-inject types can only be directly exposed on a graph if qualified.
- **Behavior change**: Update the Gradle plugin to target Kotlin 2.0, which requires Gradle `8.11` or later.
- **Enhancement**: Improve compatibility across 2.2.20 and 2.3.0+ releases. This release _should_ be compatible with both!
- **Enhancement**: Add diagnostic for directly injecting unqualified assisted-injected classes rather than using their factories.
- **Enhancement**: Add diagnostic mixing `Provider` and `Lazy` types for `Provider<Lazy<T>>` injections.
- **Enhancement**: Add diagnostics for custom map keys.
- **Enhancement**: Fully allow exposing `Provider<Lazy<T>>` accessor types.
- **Enhancement**: Significantly improve duplicate binding error message rendering.
- **Enhancement**: Inline internal `trace` functions to reduce overhead.
- **Enhancement**: Don't always generate fields for `MembersInjector` bindings.
- **Enhancement**: Improve formatting of long cycles in `DependencyCycle` error messages.
- **Enhancement**: Improve formatting of aliases in `DependencyCycle` error messages. Aliases are now indicated with `~~>` arrows instead of `-->`.
- **Enhancement**: Improve formatting of member declarations in error messages for better IDE linking (if in the IDE terminal/console output) by using `.` separators instead of `#`.
- **Fix**: Avoid obscure `UnsupportedOperationException` failures when reporting missing bindings.
- **Fix**: Only generate assisted factories if `@AssistedInject` annotations are used on the target class.
- **Fix**: Remove `PsiElement` shading workaround when reporting diagnostics.
- **Fix**: Treat `MembersInjector` types as implicitly deferrable in binding graph validation.
- **Fix**: Report cycles in form of `binding --> dependency` rather than the reverse for better readability.

Special thanks to [@kevinguitar](https://github.com/kevinguitar), [@hossain-khan](https://github.com/hossain-khan), and [@vRallev](https://github.com/vRallev) for contributing to this release!

0.6.8
-----

_2025-09-26_

- **Fix**: Preserve original nullability when canonicalizing generic types.

0.6.7
-----

_2025-09-25_

### New `@AssistedInject` annotation

Assisted-injected classes must now use `@AssistedInject` instead of `@Inject`.

This is for multiple reasons:
  - It's more explicit at the source declaration site that this uses assisted injection and cannot be requested directly on the DI graph. This is particularly useful for scenarios where there no assisted parameters but you still want to use assisted injection.
  - This will allow adding more granular checks at compile-time to validate use-sites.
  - This will allow providing assisted types directly on the graph.
  - Will simplify some of Metro's internal logic.

Note that not all internal changes are implemented yet to allow for a migration period. In this release, use of `@Inject` with `@Assisted` parameters is a compiler _warning_ and will become an error in the future. This diagnostic is configurable via the `assistedInjectMigrationSeverity` Gradle DSL option.

### Other changes

- **New**: Support for interop with externally generated Dagger modules.
- **Enhancement**: Always check for available assisted factories when reporting `InvalidBinding` errors about misused assisted injects.
- **Enhancement**: Always specifically report mismatched assisted parameter mismatches.
- **Enhancement**: Validate `Lazy` assisted factory injections in more places.
- **Enhancement**: Allow private `@Binds` properties.
- **Enhancement**: Better canonicalize flexible mutability from Dagger interop in collections and flexible nullability.
- **Enhancement**: Better canonicalize flexible nullability from Dagger interop in generic type arguments.
- **Enhancement**: Simplify assisted factory impl class generation by moving it entirely to IR.
- **Enhancement**: Allow qualifier narrowing but not widening on graph accessor types. Essentially, you can have a base interface with an unqualified accessor and then override that to add a qualifier in a subtype, but not the other way around.
- **Fix**: Register `MetroDiagnostics` in FIR.
- **Fix**: Use correct severity when reporting warnings to `MessageCollector` from newer IR diagnostics factories.
- **Fix**: When transforming FIR override statuses, check all supertypes and not just immediate supertype.
- **Fix**: Carry qualifiers over from Dagger inject constructors when interoping with dagger factories.
- If Dagger runtime interop is enabled, do not run status transformation on `@Provides` declarations in dagger modules.

Special thanks to [@kevinguitar](https://github.com/kevinguitar), [@ChristianKatzmann](https://github.com/ChristianKatzmann), and [@hossain-khan](https://github.com/hossain-khan) for contributing to this release!

0.6.6
-----

_2025-09-11_

- **Enhancement:** Optimize annotation lookups in some places in IR.
- **Fix:** If a graph declares an overridable declaration that matches one of a contributed supertype, transform it to add the requisite `override` modifier.
    - All that is to say, this code now works
      ```kotlin
      @ContributesTo(AppScope::class)
      interface StringRequester {
        val string: String
      }

      @DependencyGraph(AppScope::class)
      interface AppGraph {
        val string: String // <-- previously failed to compile due to missing override
      }
      ```
- Update to Kotlin `2.2.20`. This release requires `2.2.20` or later. See the compatibility [docs](https://zacsweers.github.io/metro/latest/compatibility).

Special thanks to [@kevinguitar](https://github.com/kevinguitar) for contributing to this release!

0.6.5
-----

_2025-09-11_

* **New**: Add `@Origin` annotation for custom code generators to link origin classes. See the [docs](https://zacsweers.github.io/metro/latest/generating-metro-code.html#origin-annotations).
* **Fix**: Fix wrong `IrType` for default value expressions wrapped in `Provider`.

Special thanks to [@ChristianKatzmann](https://github.com/ChristianKatzmann), [@KevinGuitar](https://github.com/KevinGuitar), and [@hossain-khan](https://github.com/hossain-khan) for contributing to this release!

0.6.4
-----

_2025-09-01_

* **Enhancement**: Transform and collect contribution data in a single pass during IR.
* **Fix**: Ensure contributed binding containers' included containers are available in root dependency graphs.
* **Fix**: Make `@Includes` parameter keys available to extensions.
* **Fix**: Fix an edge case where an included binding container that's transitively included by another container is seen to have zero bindings.
* **Fix**: Report diagnostic errors to check that binding containers don't extend other binding containers.
* **Fix**: Report diagnostic errors if accessors or injectors have conflicting qualifiers in overridden functions.
* **Fix**: Report diagnostic errors if an injector function does not return `Unit`.

Special thanks to [@joelwilcox](https://github.com/joelwilcox), [@vRallev](https://github.com/vRallev), [@kevinguitar](https://github.com/kevinguitar), and [@erawhctim](https://github.com/erawhctim) for contributing to this release!

0.6.3
-----

_2025-08-23_

* **Enhancement**: Allow `@Includes` parameters that are binding containers to transitively include other binding containers.
* **Fix**: Ensure provider fields for graph instances when needed by extensions.

Special thanks to [@hossain-khan](https://github.com/hossain-khan), [@vRallev](https://github.com/vRallev), and [@erawhctim](https://github.com/erawhctim) for contributing to this release!

0.6.2
-----

_2025-08-22_

* **Enhancement**: Add diagnostic for contributed binding containers with no (visible) no-arg constructor.
* **Enhancement**: Add hint for missing bindings if the binding appears to be contributed by an `internal` type in another, non-friend module.
* **Fix**: Don't allocate new fields for deferred bindings reserved by extension graphs.
* **Fix**: Allow graph extensions to expose their own factories if inherited from parents.

Special thanks to [@KevinGuitar](https://github.com/KevinGuitar), [@hossain-khan](https://github.com/@hossain-khan) and [@ChrisBanes](https://github.com/ChrisBanes) for contributing to this release!

0.6.1
-----

_2025-08-20_

* **New**: Add a diagnostic to report parent keys used by graph extensions `parent-keys-used-*.txt`.
* **Enhancement**: Graph extensions are now generated as `inner` classes, reducing much of the necessary generated code in parent graphs and allowing them to access parent binding fields directly.
* **Enhancement**: Allow graph extensions to depend on other graph extensions within the context of their parent graph.
* **Enhancement**: Add a diagnostic for graph factories with vararg parameters.
* **Enhancement**: Allow graph extension factories to participate in the binding graph, which then allows injecting or binding them like any other dependency.
* **Enhancement**: Improve error message location accuracy for missing bindings when reporting from a `@Binds` declaration.
* **Fix**: Don't override graph extension factories' default functions.
* **Fix**: Fix Kotlin internal error overriding Metro error when there's a missing factory for a Java `@Inject` class.
* [Docs] The project website is now versioned. This means you can read the documentation at different versions:
  * Latest release: https://zacsweers.github.io/metro/latest/
  * Snapshots (example): https://zacsweers.github.io/metro/0.7.0-SNAPSHOT/
  * Past release (example): https://zacsweers.github.io/metro/0.6.0/
* Deprecate the `enableStrictValidation` Gradle property in favor of `enableFullBindingGraphValidation`, which aligns with [Dagger's (better) name for the same functionality](https://dagger.dev/dev-guide/compiler-options#full-binding-graph-validation).
* Update Wire to `5.3.11`.

Special thanks to [@hossain-khan](https://github.com/hossain-khan) and [@JoelWilcox](https://github.com/JoelWilcox) for contributing to this release!

0.6.0
-----

_2025-08-15_

### Graph extensions are no longer detached.

**TL;DR: Metro graph extensions are now wired similar to Dagger subcomponents and use a new `@GraphExtension` annotation. `@Extends` and `isExtendable` are now deleted, `@ContributesGraphExtension` and `enableScopedInjectClassHints()` are deprecated.**

Up to this point, Metro's graph extensions have been _detached_. This meant that extensions could simply depend on a parent graph via `@Extends` and parent graphs had to mark themselves as extendable via `isExtendable = true`. This approach mirrored kotlin-inject's approach and was convenient in its flexibility. However, it's proven too problematic in practice for a few reasons:

1. Parent graphs have to generate a bunch of extra code for extensions. Namely, scoped providers and any instances of containers/parents they are holding on to need accessors. It also generates extra metadata (metro serializes its own metadata to its types) for separate graphs to read.
2. Because of the above, parent graphs had to opt-in to extension via `isExtendable = true`.
3. Up to this point, parent graphs always held scoped providers for all `@Provides` bindings in it or containers, _even if they do not use them_.
4. Similar to #3, we've had to add support for automatic discovery of scoped constructor-injected classes (via `enableScopedInjectClassHints()`) to ensure they are also held at the appropriate scope.
5. This has ended up causing a lot of headaches because eager validation complicates these in scenarios where you have multiple graphs that may not actually use that class anywhere (and thus not provide some of its dependencies)
6. Because every graph must expose every available binding to unknown extensions, every graph in a chain is often bloated with bindings it doesn't use.

Metro _could_ optimize the `@ContributesGraphExtension` cases where Metro's compiler has a view of the entire graph chain, but that would frankly leave Metro with a lot of edge cases to deal with and users with needing to know about two different ways to extend graphs. We opted against that, and instead are now going to process graph extensions in a similar way to Dagger's **subcomponents**.

This will allow Metro to

1. Fully optimize the whole graph chain.
2. Automatically scope bindings in parents (no need to expose accessors for scoped bindings unused in parents).
3. Only generate _exactly_ the bindings that are used in each graph with lazy validation of bindings.

#### `@GraphExtension`

`@GraphExtension` is a new annotation to denote a graph that is an extension. This is analogous to Dagger's `@Subcomponent` and dagger interop treats it as such.

To connect an extension to a parent graph, you can do one of multiple ways:

- Declare an accessor on the parent graph directly.

```kotlin
@GraphExtension
interface LoggedInGraph

@DependencyGraph
interface AppGraph {
  val loggedInGraph: LoggedInGraph
}
```

- (If the extension has a creator) declare the creator on the parent graph directly.

```kotlin
@GraphExtension
interface LoggedInGraph {
  @GraphExtension.Factory
  interface Factory {
    fun createLoggedInGraph(): LoggedInGraph
  }
}

@DependencyGraph
interface AppGraph {
  val loggedInGraphFactory: LoggedInGraph.Factory
}
```

- (If the extension has a creator) make the parent graph implement the creator.

```kotlin
@GraphExtension
interface LoggedInGraph {
  @GraphExtension.Factory
  interface Factory {
    fun createLoggedInGraph(): LoggedInGraph
  }
}

@DependencyGraph
interface AppGraph : LoggedInGraph.Factory
```

- Contribute the factory to the parent graph via `@ContributesTo`.

```kotlin
@GraphExtension(LoggedInScope::class)
interface LoggedInGraph {
  @ContributesTo(AppScope::class)
  @GraphExtension.Factory
  interface Factory {
    fun createLoggedInGraph(): LoggedInGraph
  }
}

@DependencyGraph(AppScope::class)
interface AppGraph
```

#### Migration

The following APIs have been removed or deprecated:

- `@Extends`. Migrate to `@GraphExtension`, remove this parameter, and expose the factory in the parent graph API as documented above.
- `isExtendable` is removed from `@DependencyGraph` and `@ContributesGraphExtension`.
- `@ContributesGraphExtension` is now deprecated and treated like `@GraphExtension`.
- `@ContributesGraphExtension.Factory` is deprecated with **error** severity and requires migration to the new `@ContributesTo` pattern.
- `enableScopedInjectClassHints()` is now deprecated and does nothing. It will be removed in the future.
- Graph extensions may no longer have multiple direct parents.

To create graph extensions, you now _must_ do so via a parent graph (using one of the above connecting mechanisms).

### Other changes

- **Breaking change**: Rename `custom-graph` compiler option to `custom-dependency-graph`.
- **Breaking change**: Rename `custom-dependency-graph-factory` compiler option to `custom-dependency-graph-factory`.
- **Breaking change**: Rename `MetroPluginExtension.graph` gradle extension property to `MetroPluginExtension.dependencyGraph`.
- **Breaking change**: Rename `MetroPluginExtension.graphFactory` gradle extension property to `MetroPluginExtension.dependencyGraphFactory`.
- **Behavior change**: `@Provides` and `@Binds` bindings are now only validated if they are used by the _owning_ graph. Previously, they were always validated.
    - If you want to keep the previous behavior, you can enable the `enableStrictValidation()` option.
- **Behavior change**: `chunkFieldInits()` is now enabled by default.
- **Behavior change**: When adding bindings from extended parent graphs, ignore any that are provided directly in the child graph. Previously, Metro only ignored the binding if the binding was itself a graph type.
- **New**: Add diagnostic reports for (valid) cycles. This means if you have a cycle in your graph and enable a `reportsDestination`, Metro will generate files with a list of all the keys in that cycle.
- **Enhancement**: In tracing logs, include the graph name in the "Transform dependency graph" sections.
- **Enhancement**: Allow contributing annotations on assisted-injected classes.
- **Enhancement**: Improve dagger interop with `dagger.Lazy` types by allowing `Provider` subtypes to be wrapped too.
- **Enhancement**: Support `rank` interop on Anvil annotations in contributed graph extensions.
- **Enhancement**: Support `ignoreQualifier` interop on Anvil annotations in contributed graph extensions.
- **Enhancement**: Only process contributions to the consuming graph's scopes when processing `rank` replacements in FIR.
- **Enhancement**: Improve error message for invalid assisted inject bindings to injected target.
- **Enhancement**: Report similar bindings in missing binding errors where the similar binding doesn't have a qualifier but the requested binding does. Previously we only reported if the similar binding had a qualifier and the requested binding didn't.
- **Fix**: Don't link expect/actual declarations if they're in the same file.
- **Fix**: Don't copy map keys over into generated `@Binds` contributions unless it's an `@IntoMap` binding.
- **Fix**: Fall back to annotation sources if needed when reporting errors with bound types in FIR.
- **Fix**: Use `MapProviderFactory.builder().build()` for Dagger interop on `Map<Key, Provider<Value>>` types as there is no `MapProviderFactory.empty()`.
- **Fix**: Don't assume `@ContributesGraphExtension` to have aggregation scopes during graph generation.
- **Fix**: When extending graphs, ignore bindings of the same type as the inheriting graph.
- **Fix**: Propagate parent graph empty `@Multibinds` declarations to extensions.
- **Fix**: Propagate managed binding containers to extension graphs.
- **Fix**: Propagate transitively included binding containers contributed to contributed graphs (sorry, word soup).
- **Fix**: Make generated multibinding element IDs stable across compilations.
- **Fix**: Handle location-less declarations when reporting invalid assisted inject bindings.
- **Fix**: Don't chunk parent graph validation statements as these must be in the original constructor body.
- **Fix**: Fix wrong receiver context for chunked field initializers.
- **Fix**: Fix support for generic private injected constructors.
- [internal change] Simplify metadata and just use accessor annotations.
- [internal change] Graph extension impls are now generated as nested classes within the generated metro graph that they are contributed to.
- Update to Kotlin `2.2.10`.

Special thanks to [@hossain-khan](https://github.com/hossain-khan), [@Egorand](https://github.com/Egorand), [@kevinguitar](https://github.com/kevinguitar), [@jonapoul](https://github.com/jonapoul), and [@martinbonnin](https://github.com/martinbonnin) for contributing to this release!

0.5.5
-----

_2025-08-02_

- **Fix**: Fix Wire shading in native targets.

0.5.4
-----

_2025-08-01_

- **Enhancement**: Support `excludes`, `bindingContainers`, and `additionalScopes` in `@ContributesGraphExtension`.
- **Enhancement**: Allow binding containers and regular contributed classes to replace each other in contribution merging.
- **Enhancement**: Allow `@ElementsIntoSet` on properties.
- **Enhancement**: Don't run FIR extensions on Java sources.
- **Fix**: Report incompatible scopes in nested contributed graphs to `MessageCollector` until Kotlin 2.2.20.
- **Fix**: Report binding issues from externally contributed graphs to `MessageCollector` until Kotlin 2.2.20.
- **Fix**: Preserve nullability when remapping type parameters.
- **Fix**: Don't double-add `@ContributesTo` contributions while merging contributed graphs.
- **Fix**: Check `rawStatus` for overrides when merging contributed supertypes.
- **Fix**: Correctly extract the element type when creating implicit `Set` multibindings from `@ElementsIntoSet` contributors.
- **Fix**: Check `additionalScopes` when merging binding containers too.
- **Fix**: Don't fail if multiple contributing annotations on binding containers match the target scope when aggregating them.
- **Fix**: Dedupe binding containers during graph node generation.
- **Fix**: Add a checker for `@Provides` constructor parameters in binding containers.
- **Fix**: Fix reading repeated external contributed annotations.
- **Fix**: Filter by matching scopes when merging contributed types with repeated annotations.

Special thanks to [@hossain-khan](https://github.com/hossain-khan), [@gabrielittner](https://github.com/gabrielittner), [@kevinguitar](https://github.com/kevinguitar), [@JoelWilcox](https://github.com/JoelWilcox), and [@martinbonnin](https://github.com/martinbonnin) for contributing to this release!

0.5.3
-----

_2025-07-28_

- **Behavior change:** The `enableScopedInjectClassHints` option is no longer enabled by default. This option is tricky to get right and will be iterated on further in [#764](https://github.com/ZacSweers/metro/issues/764).
- **Enhancement:** Generate synthetic `$$BindsMirror` classes to...
    - support full IC compatibility with changing annotations and return types on `@Binds` and `@Multibinds` declarations
    - allow these declarations to be `private`
- **Enhancement:** Allow `@Binds` and `@Multibinds` functions to be private.
- **Enhancement:** Allow "static graphs" via companions implementing the graph interface itself.
- **Enhancement:** Allow graphs to aggregate `internal` contributions from other compilations IFF those compilations are marked as friend paths. This mainly allows for test graphs to consume contributions from their corresponding main source sets.
- **Enhancement:** Allow `internal` graphs to extend `internal` contributed interfaces from other compilations IFF those compilations are marked as friend paths.
- **Fix:** Sort soft edges before hard edges within (valid) cycles. Previously we would just apply a standard topological sort here, but in this scenario we want to add extra weight to ready-up nodes that depend directly on the deferred type being used to break the cycle first.
- **Fix:** When recording IC lookups of overridable declarations, only record the original declaration and not fake overrides.
- **Fix:** Record IC lookups to `@Multibinds` declarations.
- **Fix:** Write `@Multibinds` information to metro metadata.
- **Fix:** Always write metro metadata to `@BindingContainer` classes, even if empty.
- **Fix:** When `@Includes`-ing other graphs, link against the original interface accessor rather than the generated `$$MetroGraph` accessor.
- **Fix:** Disambiguate contributed nullable bindings from non-nullable bindings.
- **Fix:** When computing `@Includes` graph dependencies from accessors, only consider directly included graphs and not transitively included graphs.
- **Fix:** Expose `@Includes` graph dependencies as synthetic `_metroAccessor` types for extended graphs rather than exposing the included graph directly.
- **Fix:** Prohibit calling `.asContribution()` on `@ContributesGraphExtension`-annotated types. `@ContributesGraphExtension`-annotated types cannot be validated at compile-time with this function as their generated class is definitionally contextual and the compiler cannot infer that from callsites of this function alone.
- **Fix:** Only process `@DependencyGraph` types in FIR supertype generation. Contributed graph extension supertypes are merged only in IR.
- **Fix:** Generate `$$MetroContribution` binds functions before aggregating contributions.
- **Fix:** Don't short-circuit class visiting in contribution visiting in IR.
- **Fix:** Propagate property annotations for `@Provides`-properties, previously only the accessor function annotations were being included.
- **Fix:** Propagate class annotations for `@Inject`-annotated constructors to factory class mirror functions, previously only the constructor's annotations were being included.
- **Fix:** Fix dispatch receiver for `DelegateFactory` fields when `chunkFieldInits` is enabled.
- **Fix:** Fix compilation error for members-injected classes with no direct, but only inherited `@Inject` attributes.
- **Fix:** Always look up member injectors of ancestor classes of classes member-injected by graphs (sorry, word soup I know).
- **Fix:** Ensure `$$MetroContribution` interfaces are not generated for binding containers by ensuring binding container annotations are readable during their generation.
- Change to `UnsupportedOperationException` for compiler intrinsic stubs, matching what the stdlib does.
- Add a `ViewModel` assisted injection example to `compose-navigation-app` sample.
- Small improvements to the doc site (404 page, favicon, etc.)

Special thanks to [@hossain-khan](https://github.com/hossain-khan), [@bnorm](https://github.com/bnorm), [@yschimke](https://github.com/yschimke), [@kevinguitar](https://github.com/kevinguitar), and [@JoelWilcox](https://github.com/JoelWilcox) for contributing to this release!

0.5.2
-----

_2025-07-21_

- **Enhancement**: De-dupe contributions before processing in contributed graphs.
- **Fix**: Don't extend contributed binding container classes in generated contributed graphs.
- Small doc fixes.

Special thanks to [@bnorm](https://github.com/bnorm) and [@alexvanyo](https://github.com/alexvanyo) for contributing to this release!

0.5.1
-----

_2025-07-18_

- **Breaking change:** Rename the `generateHintProperties` Gradle DSL property to `generateContributionHints`.
- **Enhancement:** Chunk field initializers and constructor statements across multiple init functions to avoid `MethodTooLargeException` in large graphs. This is currently experimental and gated behind the `chunkFieldInits()` Gradle DSL.
- **Enhancement:** Mark generated factories and member injectors' constructors as `private`, matching the same [change in Dagger 2.57](https://github.com/google/dagger/releases/tag/dagger-2.57).
- **Enhancement:** Add a new Metro option `warnOnInjectAnnotationPlacement` to disable suggestion to lift @Inject to class when there is only one constructor, the warning applies to constructors with params too.
- **Fix:** Fix `@Contributes*.replaces` not working if the contributed type is in the same compilation but a different file.
- **Fix:** Fix generated `MembersInjector.create()` return types' generic argument to use the target class.
- **Fix:** Don't generated nested MetroContribution classes for binding containers.
- **Fix:** Fix contributing binding containers across compilations.

Special thanks to [@kevinguitar](https://github.com/kevinguitar) and [@ChristianKatzmann](https://github.com/ChristianKatzmann) for contributing to this release!

0.5.0
-----

_2025-07-14_

- **New:** Experimental support for "binding containers" via `@BindingContainer`. See [their docs](https://zacsweers.github.io/metro/dependency-graphs#binding-containers) for more details.
- **New:** Add `keys-scopedProviderFields-*.txt` and `keys-providerFields-*.txt` reports to see generated field reports for graphs.
- **Enhancement:** Remove `Any` constraint from `binding<T>()`, allowing bindings to satisfy nullable variants.
- **Enhancement:** Add diagnostic to check for scoped `@Binds` declarations. These are simple pipes and should not have scope annotations.
- **Enhancement:** Move graph dependency cycle checks to earlier in validation.
- **Enhancement:** When using Dagger interop, default `allowEmpty` to true when using Dagger's `@Multibinds` annotation.
- **Enhancement:** Make Dagger interop providers/lazy instances a `dagger.internal.Provider` internally for better compatibility with Dagger internals. Some dagger-generated code assumes this type at runtime.
- **Enhancement:** Support javax/jakarta `Provider` types as multibinding Map value types when Dagger interop is enabled.
- **Enhancement:** Completely skip processing local and enum classes as they're irrelevant to Metro's compiler.
- **Enhancement:** When reporting `@Binds` declarations in binding stacks, report the original declaration rather than inherited fake overrides.
- **Enhancement:** Add interop support for kotlin-inject's `@AssistedFactory` annotations.
- **Enhancement:** Add diagnostic to check for graph classes directly extending other graph classes. You should use `@Extends`.
- **Enhancement:** Add diagnostic to check for `@Assisted` parameters in provides functions.
- **Enhancement:** Add diagnostic to check duplicate `@Provides` declaration names in the same class.
- **Fix:** Within (valid) cycles, topographically sort bindings within the cycle. Previously these would fall back to a deterministic-but-wrong alphabetical sort.
- **Fix:** Handle enum entry arguments to qualifier, scope, and map key annotations.
- **Fix:** Report the original location of declarations in fake overrides in error reporting.
- **Fix:** Handle default values on provides parameters with absent bindings during graph population.
- **Fix:** Don't try to read private accessors of `@Includes` parameters.
- **Fix:** Don't quietly stub accessors for missing `Binding.Provided` bindings.
- **Fix:** Check constructor-annotated injections when discovering scoped classes in parent graphs.
- **Fix:** Fix `BaseDoubleCheck.isInitialized()`.
- **Fix:** Gracefully fall back to `MessageCollector` for graph seal and contributed graph errors on sourceless declarations.
- **Fix:** Fix supporting overloads of binds functions from parent graphs or external supertypes.
- **Fix:** Fix generating binding functions with names that contain dashes.
- **Fix:** Treat interop'd Dagger/Anvil/KI components as implicitly extendable.
- **Fix:** Record lookups of `@Binds` declarations for IC.
- **Fix:** Record lookups of generated class factories and their constructor signatures for IC.

Special thanks to [@kevinguitar](https://github.com/kevinguitar), [@gabrielittner](https://github.com/gabrielittner), [@chrisbanes](https://github.com/chrisbanes), [@yschimke](https://github.com/yschimke), and [@ajarl](https://github.com/ajarl) for contributing to this release!

0.4.0
-----

_2025-06-23_

- **New:** Injected constructors may now be private. This can be useful for scenarios where you want `@Inject`-annotated constructors to only be invokable by Metro's generated code.
- **New:** If reporting is enabled, write unused bindings diagnostics to `keys-unused-*.txt`.
- **New:** Support for generic assisted injection.
- **New:** Support for generic member injection.
- **New:** Add diagnostic to prohibit type parameters on injected member functions.
- **Enhancement:** Enable child graphs to depend on parent-scoped dependencies that are unused and not referenced in the parent scope. This involves generating hints for scoped `@Inject` classes and is gated on a new Metro option `enableScopedInjectClassHints`, which is enabled by default.
- **Enhancement:** Check for context parameters in top-level function injection checker.
- **Enhancement:** Store member injection info in metro metadata to slightly optimize member injection code gen.
- **Enhancement:** Avoid writing providers fields in graphs for unused bindings.
- **Enhancement:** Improve missing binding trace originating from root member injectors.
- **Fix:** Fix support for generic injected constructor parameters.
- **Fix:** Fix support for repeated contributes annotations by moving contribution binding function generation to IR.
- **Fix:** Ensure scope/qualifier annotation changes on constructor-injected classes dirty consuming graphs in incremental compilation.
- **Fix:** Report member injection dependencies when looking up constructor-injected classes during graph population.
- **Fix:** Disable IR hint generation on JS targets too, as these now have the same limitation as native/Wasm targets in Kotlin 2.2. Pending upstream support for generating top-level FIR declarations in [KT-75865](https://youtrack.jetbrains.com/issue/KT-75865).
- **Fix:** Ensure private provider function annotations are propagated across compilation boundaries.
- **Fix:** Substitute copied FIR type parameter symbols with symbols from their target functions.
- **Fix:** Improved support for generic member injection.
- **Fix:** Propagate qualifiers on graph member injector functions.
- **Fix:** Fix support for requesting `MembersInjector` types.
- [internal] Report IR errors through `IrDiagnosticReporter`.
- [internal] Significantly refactor + simplify IR parameter handling.
- Fix publishing Apple native targets in snapshots.
- Update to Kotlin `2.2.0`.
- Update Gradle plugin to target Kotlin language version to `1.9` (requires Gradle 8.3+).

Special thanks to [@kevinguitar](https://github.com/kevinguitar), [@gabrielittner](https://github.com/gabrielittner), and [@JoelWilcox](https://github.com/JoelWilcox) for contributing to this release!

0.3.8
-----

_2025-06-16_

- **Enhancement:** Disambiguate `MetroContribution` class names based on scope to better support IC when changing scopes.
- **Enhancement:** Minimize deferred types when breaking cycles.
- **Fix:** Disallow injection of `Lazy<T>` where `T` is an `@AssistedFactory`-annotated class.
- **Fix:** Don't short-circuit assisted injection validation if only an accessor exists.
- **Fix:** Allow cycles of assisted factories to their target classes.
- Update shaded okio to `3.13.0`.
- Update atomicfu to `0.28.0`.

Special thanks to [@kevinguitar](https://github.com/kevinguitar), [@bnorm](https://github.com/bnorm), and [@JoelWilcox](https://github.com/JoelWilcox) for contributing to this release!

0.3.7
-----

_2025-06-08_

- **Fix:** Record lookups of generated static member inject functions for IC.
- **Fix:** Dedupe merged overrides of `@Includes` accessors.

Special thanks to [@kevinguitar](https://github.com/kevinguitar) for contributing to this release!

0.3.6
-----

_2025-06-06_

- **New:** Add new `Provider.map`, `Provider.flatMap`, `Provider.zip`, and `Provider.memoize` utility APIs.
- **Enhancement:** Improve graph validation performance by avoiding unnecessary intermediate sorts (again).
- **Enhancement:** Fail eagerly with a clear error message if `languageVersion` is too old.
- **Enhancement:** Validate improperly depending on assisted-injected classes directly at compile-time.
- **Fix:** Support constructing nested function return types for provider functions.
- **Fix:** Propagate `@Include` bindings from parent graphs to extension graphs.
- **Fix:** Reparent copied lambda default values in IR.
- [internal] Make internal renderings of `IrType` more deterministic.

Special thanks to [@kevinguitar](https://github.com/kevinguitar) for contributing to this release!

0.3.5
-----

_2025-05-31_

- **New:** Implement top-level function injection checkers.
- **Change:** Disallow top-level function injections to be scoped.
- **Fix:** Support type parameters with `where` bounds.
- **Fix:** Support injected class type parameters with any bounds.
- **Fix:** Support generic graph factory interfaces.
- **Fix:** In the presence of multiple contributing annotations to the same scope, ensure only hint function/file is generated.
- **Fix:** Improve shading to avoid packaging in stdlib and other dependency classes.
- **Fix:** Revert [#483](https://github.com/ZacSweers/metro/pull/483) as it broke some cases we haven't been able to debug yet.

Special thanks to [@gabrielittner](https://github.com/gabrielittner) and [@kevinguitar](https://github.com/kevinguitar) for contributing to this release!

0.3.4
-----

_2025-05-27_

- **Enhancement:** Use a simple numbered (but deterministic) naming for contributed graph classes to avoid long class names.
- **Enhancement:** Improve graph validation performance by avoiding unnecessary intermediate sorts.
- **Enhancement:** Move binding validation into graph validation step.
- **Enhancement:** Avoid unnecessary BFS graph walk in provider field collection.
- **Fix:** Fix provider field populating missing types that previously seen types dependent on.

Special thanks to [@ChristianKatzmann](https://github.com/ChristianKatzmann) and [@madisp](https://github.com/madisp) for contributing to this release!

0.3.3
-----

_2025-05-26_

- **Enhancement:** Don't unnecessarily wrap `Provider` graph accessors.
- **Enhancement:** Allow multiple contributed graphs to the same parent graph.
- **Fix:** Don't unnecessarily recompute bindings for roots when populating graphs.
- **Fix:** Better handle generic assisted factory interfaces.
- **Fix:** Use fully qualified names when generating hint files to avoid collisions.
- **Fix:** Support provides functions with capitalized names.
- **Fix:** Prohibit consuming `Provider<Lazy<...>>` graph accessors.
- [internal] Migrate to new IR `parameters`/`arguments`/`typeArguments` compiler APIs.

Special thanks to [@gabrielittner](https://github.com/gabrielittner) for contributing to this release!

0.3.2
-----

_2025-05-15_

- **Enhancement**: Optimize supertype lookups in IR.
- **Fix**: Fix generic members inherited from generic supertypes of contributed graphs.
- **Fix**: Fix `@ContributedGraphExtension` that extends the same interface as the parent causes a duplicate binding error.
- **Fix**: Fix contributed binding replacements not being respected in contributed graphs.
- **Fix**: Fix contributed providers not being visible to N+2+ descendant graphs.
- **Fix**: Collect bindings from member injectors as well as exposed accessors when determining scoped provider fields.
- **Fix**: Fix a few `-Xverify-ir` and `-Xverify-ir-visibility` issues + run all tests with these enabled now.

Special thanks to [@bnorm](https://github.com/bnorm), [@gabrielittner](https://github.com/gabrielittner), [@kevinguitar](https://github.com/kevinguitar), and [@JoelWilcox](https://github.com/JoelWilcox) for contributing to this release!

0.3.1
-----

_2025-05-13_

- **Enhancement**: Rewrite graph resolution using topological sorting to vastly improve performance and simplify generation.
- **Enhancement**: Return early once an externally-compiled dependency graph is found.
- **Enhancement**: Simplify multibinding contributor handling in graph resolution by generating synthetic qualifiers for each of them. This allows them to participate in standard graph resolution.
- **Enhancement**: When there are multiple empty `@Multibinds` errors, report them all at once.
- **Enhancement**: Avoid unnecessary `StringBuilder` allocations.
- **Fix**: Don't transform `@Provides` function's to be private if its visibility is already explicitly defined.
- **Fix**: Fix a comparator infinite loop vector.
- **Fix**: Fix `@ElementsIntoSet` multibinding contributions triggering a dependency cycle in some situations.
- **Fix**: Fix assertion error for generated multibinding name hint when using both @Multibinds and @ElementsIntoSet for the same multibinding.
- **Fix**: Fix contributed graph extensions not inheriting empty declared multibindings.
- **Fix**: Ensure we report the `@Multibinds` declaration location in errors if one is available.
- **Fix**: Dedupe overrides by all parameters not just value parameters.
- **Fix**: Dedupe overrides by signature rather than name when generating contributed graphs.
- **Fix**: Fix accidentally adding contributed graphs as child elements of parent graphs twice.
- **Fix**: Fix not deep copying `extensionReceiverParameter` when implementing fake overrides in contributed graphs.
- **Fix**: Report fully qualified qualifier renderings in diagnostics.
- **Fix**: Don't generate provider fields for multibinding elements unnecessarily.
- When debug logging + reports dir is enabled, output a `logTrace.txt` to the reports dir for tracing data.
- Update to Kotlin `2.1.21`.

Special thanks to [@asapha](https://github.com/asapha), [@gabrielittner](https://github.com/gabrielittner), [@jzbrooks](https://github.com/jzbrooks), and [@JoelWilcox](https://github.com/JoelWilcox) for contributing to this release!

0.3.0
-----

_2025-05-05_

- **New**: Add support for `@ContributesGraphExtension`! See the [docs](https://zacsweers.github.io/metro/dependency-graphs#contributed-graph-extensions) for more info.
- **New**: Add a `asContribution()` compiler intrinsic to upcast graphs to expected contribution types. For example: `val contributedInterface = appGraph.asContribution<ContributedInterface>()`. This is validated at compile-time.
- **New**: Automatically transform `@Provides` functions to be `private`. This is enabled by defaults and supersedes the `publicProviderSeverity` when enabled, and can be disabled via the Gradle extension or `transform-providers-to-private` compiler option. Note that properties and providers with any annotations with `KClass` arguments are not supported yet pending upstream kotlinc changes.
- **Enhancement**: Rewrite the internal `BindingGraph` implementation to be more performant, accurate, and testable.
- **Enhancement**: Add diagnostic to check that graph factories don't provide their target graphs as parameters.
- **Enhancement**: Add diagnostic to check that a primary scope is defined if any additionalScopes are also defined on a graph annotation.
- **Enhancement**: Add diagnostic to validate that contributed types do not have narrower visibility that aggregating graphs. i.e. detect if you accidentally try to contribute an `internal` type to a `public` graph.
- **Enhancement**: Optimize supertype lookups when building binding classes by avoiding previously visited classes.
- **Enhancement**: Don't generate hints for contributed types with non-public API visibility.
- **Enhancement**: When reporting duplicate binding errors where one of the bindings is contributed, report the contributing class in the error message.
- **Enhancement**: When reporting scope incompatibility, check any extended parents match the scope and suggest a workaround in the error diagnostic.
- **Enhancement**: Allow AssistedFactory methods to be protected.
- **Fix**: Fix incremental compilation when a parent graph or supertype modifies/removes a provider.
- **Fix**: Fix rank processing error when the outranked binding is contributed using Metro's ContributesBinding annotation.
- **Fix**: Fix `@Provides` graph parameters not getting passed on to extended child graphs.
- **Fix**: Fix qualifiers on bindings not getting seen by extended child graphs.
- **Fix**: Fix qualifiers getting ignored on accessors from `@Includes` dependencies.
- **Fix**: Fix transitive scoped dependencies not always getting initialized first in graph provider fields.
- **Fix**: Fix injected `lateinit var` properties being treated as if they have default values.
- **Fix**: Alias bindings not always having their backing type visited during graph validation.
- **Fix**: Fix race condition in generating parent graphs first even if child graph is encountered first in processing.
- **Fix**: Fallback `AssistedInjectChecker` error report to the declaration source.
- **Fix**: Fix missing parent supertype bindings in graph extensions.
- **Change**: `InstanceFactory` is no longer a value class. This wasn't going to offer much value in practice.
- **Change**: Change debug reports dir to be per-compilation rather than per-platform.

Special thanks to [@gabrielittner](https://github.com/gabrielittner), [@kevinguitar](https://github.com/kevinguitar), [@JoelWilcox](https://github.com/JoelWilcox), and [@japplin](https://github.com/japplin) for contributing to this release!

0.2.0
-----

_2025-04-21_

- **New**: Nullable bindings are now allowed! See the [nullability docs](https://zacsweers.github.io/metro/bindings#nullability) for more info.
- **Enhancement**: Add diagnostics for multibindings with star projections.
- **Enhancement**: Add diagnostic for map multibindings with nullable keys.
- **Fix**: Ensure assisted factories' target bindings' parameters are processed in MetroGraph creation. Previously, these weren't processed and could result in scoped bindings not being cached.
- **Fix**: Fix duplicate field accessors generated for graph supertypes.
- Add [compose navigation sample](https://github.com/ZacSweers/metro/tree/main/samples/compose-navigation-app).

Special thanks to [@bnorm](https://github.com/bnorm) and [@yschimke](https://github.com/yschimke) for contributing to this release!

0.1.3
-----

_2025-04-18_

- **Change**: Multibindings may not be empty by default. To allow an empty multibinding, `@Multibinds(allowEmpty = true)` must be explicitly declared now.
- **New**: Write graph metadata to reports (if enabled).
- **New**: Support configuring debug and reports globally via `metro.debug` and `metro.reportsDestination` Gradle properties (respectively).
- **Enhancement**: Change how aggregation hints are generated to improve incremental compilation. Externally contributed hints are now looked up lazily per-scope instead of all at once.
- **Enhancement**: Optimize empty map multibindings to reuse a singleton instance.
- **Enhancement**: Report error diagnostic if Dagger's `@Reusable` is used on a provider or injected class.
- **Enhancement**: Tweak diagnostic error strings for members so that IDE terminals auto-link them better. i.e., instead of printing `example.AppGraph.provideString`, Metro will print `example.AppGraph#provideString` instead.
- **Enhancement**: Support repeatable @ContributesBinding annotations with different scopes.
- **Fix**: Fix incremental compilation when `@Includes`-annotated graph parameters change accessor signatures.
- **Fix**: Don't allow graph extensions to use the same scope as any extended ancestor graphs.
- **Fix**: Don't allow multiple ancestor graphs of graph extensions to use the same scope.
- **Fix**: Handle scenarios where the compose-compiler plugin runs _before_ Metro's when generating wrapper classes for top-level `@Composable` functions.
- **Fix**: Fix an edge case in graph extensions where child graphs would miss a provided scoped binding in a parent graph that was also exposed as an accessor.
- **Fix**: Fix Dagger interop issue when calling Javax/Jakarta/Dagger providers from Metro factories.
- **Fix**: Fix Dagger interop issue when calling `dagger.Lazy` from Metro factories.
- **Fix**: Preserve the original `Provider` or `Lazy` type used in injected types when generating factory creators.
- Temporarily disable hint generation in Wasm targets to avoid file count mismatches until [KT-75865](https://youtrack.jetbrains.com/issue/KT-75865).
- Add an Android sample: https://github.com/ZacSweers/metro/tree/main/samples/android-app
- Add a multiplatform Circuit sample: https://github.com/ZacSweers/metro/tree/main/samples/circuit-app
- Add samples docs: https://zacsweers.github.io/metro/samples
- Add FAQ docs: https://zacsweers.github.io/metro/faq

Special thanks to [@JoelWilcox](https://github.com/JoelWilcox), [@bnorm](https://github.com/bnorm), and [@japplin](https://github.com/japplin) for contributing to this release!

0.1.2
-----

_2025-04-08_

- **Enhancement**: Implement `createGraph` and `createGraphFactory` FIR checkers for better error diagnostics on erroneous type arguments.
- **Enhancement**: Add `ContributesBinding.rank` interop support with Anvil.
- **Enhancement**: Check Kotlin version compatibility. Use the `metro.version.check=false` Gradle property to disable these warnings if you're feeling adventurous.
- **Fix**: Fix class-private qualifiers on multibinding contributions in other modules not being recognized in downstream graphs.
- **Fix**: Fix member injectors not getting properly visited in graph validation.
- **Fix**: Fix a bug where `Map<Key, Provider<Value>>` multibindings weren't always unwrapped correctly.
- **Fix**: Fix `Map<Key, Provider<Value>>` type keys not correctly interpreting the underlying type key as `Map<Key, Value>`.
- **Change**: Change `InstanceFactory` to a value class.
- **Change**: Make `providerOf` use `InstanceFactory` under the hood.

Special thanks to [@JoelWilcox](https://github.com/JoelWilcox), [@bnorm](https://github.com/bnorm), [@japplin](https://github.com/japplin), [@kevinguitar](https://github.com/kevinguitar), and [@erawhctim](https://github.com/erawhctim) for contributing to this release!

0.1.1
-----

_2025-04-03_

Initial release!

See the announcement blog post: https://www.zacsweers.dev/introducing-metro/
