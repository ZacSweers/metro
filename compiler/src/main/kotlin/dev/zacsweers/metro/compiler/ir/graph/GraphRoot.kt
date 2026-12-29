// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.MetroSimpleFunction
import dev.zacsweers.metro.compiler.ir.rawType
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.types.IrType

internal sealed interface GraphRoot {
  val contextKey: IrContextualTypeKey
  val metroFunction: MetroSimpleFunction
}

internal data class GraphAccessor(
  override val contextKey: IrContextualTypeKey,
  override val metroFunction: MetroSimpleFunction,
  val isAnnotatedOptionalBinding: Boolean,
  val declaringGraph: String? = null,
  val declaringType: String? = null,
  val origin: String? = null,
) : GraphRoot

internal data class InjectorFunction(
  override val contextKey: IrContextualTypeKey,
  override val metroFunction: MetroSimpleFunction,
) : GraphRoot

/**
 * An abstract graph member that returns a class with an `@AssistedInject` constructor. Metro
 * implements it like an `@AssistedFactory` function for that class.
 *
 * The member isn't a binding. It's a root that requests the target's non-assisted dependencies, and
 * its generated body calls the target's factory.
 *
 * Equality is by identity. Each member declaration gets one instance, and the binding graph keys
 * its target binding by that instance.
 */
internal class ImplicitAssistedFactoryMember(
  val metroFunction: MetroSimpleFunction,
  /** The member's return type. Its type arguments resolve a generic target's type parameters. */
  val targetType: IrType,
  /**
   * For each of the target constructor's `@Assisted` parameters, in declaration order, the index of
   * the member parameter that supplies it.
   */
  val argumentIndices: IntArray,
) {
  val targetClass: IrClass
    get() = targetType.rawType()
}
