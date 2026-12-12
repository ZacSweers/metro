// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro

/**
 * This annotation is used on callable declarations in a class to _provide_ instances of a given
 * type to a dependency graph. Any class or interface can define providers, but they will only be
 * included if declared on a [DependencyGraph], one of its supertypes, or an included
 * [BindingContainer].
 *
 * ```
 * @DependencyGraph
 * interface AppGraph : NetworkProviders {
 *   @Provides val string: String get() = "Hello, world!"
 * }
 *
 * // Inherited by AppGraph
 * interface NetworkProviders {
 *   @Provides fun provideHttpClient(): HttpClient = HttpClient()
 * }
 * ```
 *
 * Providers are lazily evaluated.
 *
 * Provider callables _must_ have explicit return types, it is an error to have an implicit return
 * type.
 *
 * Providers can return nullable types. Metro treats nullable and non-nullable types as distinct
 * binding keys. See [this discussion](https://github.com/ZacSweers/metro/discussions/153).
 *
 * Provides can declare dependencies as parameters to their functions.
 *
 * ```
 * interface NetworkProviders {
 *   @Provides fun provideHttpClient(cache: Cache): HttpClient = HttpClient(cache)
 * }
 * ```
 *
 * Dependencies may also be wrapped in [Provider] or [Lazy] as needed and the Metro compiler will
 * automatically manage them during injection.
 *
 * ```
 * interface NetworkProviders {
 *   @Provides fun provideHttpClient(lazyCache: Lazy<Cache>): HttpClient = HttpClient(lazyCache)
 * }
 * ```
 *
 * If a provider is _scoped_, it will be managed by the consuming graph as a lazily-evaluated
 * singleton within that scope.
 *
 * ```
 * @DependencyGraph(AppScope::class)
 * interface AppGraph {
 *   @SingleIn(AppScope::class)
 *   @Provides
 *   fun provideHttpClient(): HttpClient = HttpClient()
 * }
 * ```
 *
 * If a provider is _qualified_, simply annotate the callable declaration with that qualifier.
 *
 * ```
 * @DependencyGraph
 * interface AppGraph {
 *   @ForScope(AppScope::class)
 *   @Provides
 *   fun provideHttpClient(): HttpClient = HttpClient()
 * }
 * ```
 *
 * Providers may be defined in a `companion object`, allowing for better staticization and slightly
 * more efficient generated code.
 *
 * ```
 * interface NetworkProviders {
 *   companion object {
 *     @Provides
 *     fun provideHttpClient(): HttpClient = HttpClient()
 *   }
 * }
 * ```
 *
 * Provider functions may be _private_. Metro records their locations in metadata so downstream
 * compilations in other modules can still use the bindings. See
 * [this issue](https://github.com/ZacSweers/metro/issues/53) for background.
 *
 * The Gradle plugin enables private provider properties by default on Kotlin `2.4.20-Beta1` and
 * newer.
 *
 * ```
 * @DependencyGraph
 * interface AppGraph {
 *   @Provides
 *   private fun provideHttpClient(): HttpClient = HttpClient()
 * }
 * ```
 *
 * To nudge or enforce private scoped providers, you can control the diagnostic severity in the
 * Metro Gradle DSL.
 *
 * ```
 * metro {
 *   publicScopedProviderSeverity.set(DiagnosticSeverity.WARN) // NONE (default), WARN, or ERROR
 * }
 * ```
 *
 * Provider functions can declare type parameters when derived bindings are enabled. See the
 * [derived bindings docs](https://zacsweers.github.io/metro/latest/derived-bindings/).
 *
 * ## DependencyGraph.Factory
 *
 * If a parameter on a [dependency graph factory][DependencyGraph.Factory] is annotated with this,
 * that instance is added as an instance binding to the graph.
 *
 * For example:
 * ```kotlin
 * @DependencyGraph.Factory
 * interface Factory {
 *   fun newMyGraph(
 *     @Provides foo: Foo,
 *     @Provides @Blue bar: Bar
 *   ): MyGraph
 * }
 * ```
 *
 * will allow clients of the factory to pass their own instances of `Foo` and `Bar`, and those
 * instances can be injected within the graph as `Foo` or `@Blue Bar`, respectively.
 */
@Target(
  AnnotationTarget.FUNCTION,
  AnnotationTarget.FIELD,
  AnnotationTarget.PROPERTY,
  AnnotationTarget.PROPERTY_GETTER,
  AnnotationTarget.VALUE_PARAMETER,
)
public annotation class Provides
