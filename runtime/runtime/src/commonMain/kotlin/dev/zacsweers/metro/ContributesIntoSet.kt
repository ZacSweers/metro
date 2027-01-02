// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro

import kotlin.annotation.AnnotationTarget.CLASS
import kotlin.annotation.AnnotationTarget.FUNCTION
import kotlin.reflect.KClass

/**
 * Contributes an [IntoSet] binding of the annotated type to the given [scope] as a [binding] (if
 * specified) or single declared supertype.
 *
 * ```
 * // Implicit supertype is Base
 * @ContributesIntoSet(AppScope::class)
 * @Inject
 * class Impl : Base
 * ```
 *
 * Use [binding] to specify an explicit bound type if an implicit one is not possible.
 *
 * ```
 * // Explicit supertype is Base
 * @ContributesIntoSet(AppScope::class, binding = binding<Base>())
 * @Inject
 * class Impl : Base, AnotherBase
 * ```
 *
 * This annotation is _repeatable_, allowing for contributions to multiple scopes, as multiple bound
 * types, or both.
 *
 * If this declaration is scoped, the [Scope] annotation will be propagated to the generated
 * [IntoSet] declaration.
 *
 * If this declaration is qualified, the [Qualifier] annotation will be propagated to the generated
 * [IntoSet] declaration.
 *
 * ## Top-level functions
 *
 * You can also use `@ContributesIntoSet` on injected top-level functions if
 * `enableTopLevelFunctionInjection` is on. Metro generates each annotated function as a
 * multibinding contributor. The function's return type is the multibound type by default.
 *
 * ```
 * @ContributesIntoSet(AppScope::class)
 * @Inject
 * fun providePlugin(client: Client): Plugin = NetworkPlugin(client)
 * ```
 *
 * `providePlugin` contributes to `Set<Plugin>` in `AppScope`. Use [binding] to specify a supertype.
 *
 * @property scope The scope this binding contributes to.
 * @property binding The explicit bound type for this contribution, if not using the implicit
 *   supertype or return type.
 * @property replaces List of other contributing classes that this binding should replace in the
 *   scope.
 */
@Target(CLASS, FUNCTION)
@Repeatable
public annotation class ContributesIntoSet(
  val scope: KClass<*>,
  val binding: binding<*> = binding<Nothing>(),
  val replaces: Array<KClass<*>> = [],
)
