// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import java.util.Objects
import kotlin.reflect.KClass

/**
 * What a graph must supply to build a binding. Validation compares declarations while it walks the
 * child graph's dependencies. Lowering also compares the values the two graphs resolved for those
 * requests. A child can inherit the same declaration while overriding a dependency.
 */
internal data class BindingSignature(
  val kind: KClass<out IrBinding>,
  val source: Any,
  val dependencies: List<IrContextualTypeKey>,
) {
  sealed interface Resolved {
    data object Absent : Resolved

    /** An instance owned by [owner] and shared with its descendants. */
    data class Shared(val owner: IrTypeKey) : Resolved

    class Built(
      val signature: BindingSignature,
      val dependencySignatures: List<Resolved>,
    ) : Resolved {
      // Cache the hash so comparisons don't repeatedly walk deep dependency trees.
      private val hash = Objects.hash(signature, dependencySignatures)

      override fun hashCode(): Int = hash

      override fun equals(other: Any?): Boolean {
        if (this === other) {
          return true
        }

        if (other !is Built || hash != other.hash) {
          return false
        }

        return signature == other.signature && dependencySignatures == other.dependencySignatures
      }
    }
  }
}

/** A missing signature means the binding needs its own implementation in each graph. */
internal fun IrBinding.signature(): BindingSignature? {
  val source =
    when (this) {
      is IrBinding.ConstructorInjected -> classFactory.factoryClass
      is IrBinding.Provided -> providerFactory.factoryClass
      is IrBinding.Alias -> bindsCallable?.function ?: aliasedType
      is IrBinding.ObjectClass -> type
      // The contributions are the multibinding's dependencies.
      is IrBinding.Multibinding -> typeKey
      is IrBinding.CustomWrapper -> wrapperKey to allowsAbsent
      else -> return null
    }

  return BindingSignature(this::class, source, dependencies)
}
