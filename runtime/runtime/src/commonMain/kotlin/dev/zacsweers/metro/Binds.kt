// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro

/**
 * Binds a given type as a type-assignable return type. This is commonly used to bind implementation
 * types to supertypes or to bind them into multibindings.
 * - [Binds]-annotated callable declarations must be abstract unless they are extensions with a body
 *   that returns `this`. They will never be called at runtime and are solely a signal for the
 *   compiler plugin.
 * - [Binds]-annotated callable declarations may declare the source binding as their extension
 *   receiver type.
 *
 * ```
 * interface Base
 * class Impl : Base
 *
 * // In a graph
 * @Binds val Impl.bind: Base
 *
 * // Or bind into a multibinding
 * @Binds @IntoSet val Impl.bind: Base
 * ```
 *
 * [Binds] functions can declare type parameters when derived bindings are enabled. See the
 * [derived bindings docs](https://zacsweers.github.io/metro/latest/derived-bindings/).
 */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY_GETTER, AnnotationTarget.PROPERTY)
public annotation class Binds
