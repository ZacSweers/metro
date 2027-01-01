// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro

import kotlin.annotation.AnnotationTarget.CLASS
import kotlin.annotation.AnnotationTarget.FUNCTION
import kotlin.reflect.KClass

/**
 * Contributes an [IntoMap] binding of the annotated type to the given [scope] as a [binding] (if
 * specified) or single declared supertype. A [MapKey] _must_ be declared either on the annotated
 * class or on the [binding].
 *
 * ```
 * // Implicit supertype is Base
 * @ClassKey(Impl::class)
 * @ContributesIntoMap(AppScope::class)
 * @Inject
 * class Impl : Base
 * ```
 *
 * Use [binding] to specify an explicit bound type if an implicit one is not possible.
 *
 * ```
 * // Explicit supertype is Base
 * @ClassKey(Impl::class)
 * @ContributesIntoMap(AppScope::class, binding = binding<Base>())
 * @Inject
 * class Impl : Base, AnotherBase
 * ```
 *
 * [binding]'s type argument can also be annotated with a [MapKey].
 *
 * ```
 * // Explicit supertype is Base
 * @ContributesIntoMap(AppScope::class, binding = binding<@ClassKey(Impl::class) Base>())
 * @Inject
 * class Impl : Base, AnotherBase
 * ```
 *
 * This annotation is _repeatable_, allowing for contributions with different scopes, bound types,
 * or map keys.
 *
 * If this declaration is scoped, the [Scope] annotation will be propagated to the generated
 * [IntoMap] declaration.
 *
 * If this declaration is qualified, the [Qualifier] annotation will be propagated to the generated
 * [IntoMap] declaration.
 *
 * ## Top-level functions
 *
 * You can also use `@ContributesIntoMap` on injected top-level functions if
 * `enableTopLevelFunctionInjection` is on. Metro generates each annotated function as a map
 * multibinding contributor. The function's return type is the multibound value type by default.
 *
 * ```
 * @StringKey("network")
 * @ContributesIntoMap(AppScope::class)
 * @Inject
 * fun providePlugin(client: Client): Plugin = NetworkPlugin(client)
 * ```
 *
 * `providePlugin` supplies the `"network"` entry in `Map<String, Plugin>` in `AppScope`. Use
 * [binding] to specify a supertype.
 *
 * Put the [MapKey] on the function or the [binding] type argument. For [ClassKey] and other keys
 * that normally infer a class, specify the class explicitly.
 *
 * If you enable suspend providers, `providePlugin` can be a `suspend` function. In that case,
 * request `Map<String, suspend () -> Plugin>` from the graph.
 *
 * @property scope The scope this binding contributes to.
 * @property binding The explicit bound type for this contribution, if not using the implicit
 *   supertype or return type.
 * @property replaces List of other contributing classes that this binding should replace in the
 *   scope.
 * @property priority The priority of this binding relative to other contributions for the same
 *   qualified map and map-key value. The highest-priority contribution is used. Contributions with
 *   the same priority remain duplicate map entries. Defaults to [Int.MIN_VALUE].
 */
@Target(CLASS, FUNCTION)
@Repeatable
public annotation class ContributesIntoMap(
  val scope: KClass<*>,
  val binding: binding<*> = binding<Nothing>(),
  val replaces: Array<KClass<*>> = [],
  val priority: Int = Int.MIN_VALUE,
)
