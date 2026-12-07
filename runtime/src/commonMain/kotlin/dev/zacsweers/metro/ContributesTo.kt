// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro

import kotlin.annotation.AnnotationTarget.CLASS
import kotlin.reflect.KClass

/**
 * Contributes the annotated interface or [BindingContainer] to the given [scope]. The downstream
 * merged graph of the same scope will extend the interface or include the container's bindings.
 *
 * ```
 * @ContributesTo(AppScope::class)
 * interface SomeDependencies {
 *   val httpClient: HttpClient
 * }
 *
 * // Later graph will extend it automatically
 * @DependencyGraph(AppScope::class)
 * interface AppGraph
 * ```
 *
 * @property scope The scope this declaration contributes to.
 * @property replaces List of contributions that this declaration replaces in the scope.
 */
@Target(CLASS)
@Repeatable
public annotation class ContributesTo(val scope: KClass<*>, val replaces: Array<KClass<*>> = [])
