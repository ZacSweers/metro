// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId

internal class BindingContainer(
  val isGraph: Boolean,
  val canBeManaged: Boolean,
  val ir: IrClass,
  val includes: Set<ClassId>,
  /** Mapping of provider factories by their [CallableId]. */
  val providerFactories: Map<CallableId, ProviderFactory>,
  val bindsMirror: BindsMirror?,
  /**
   * Each generic input has its own receiver. Shared transitive declarations keep their class ID.
   */
  private val specializedType: IrType? = null,
) {
  val typeKey by irLazy { IrTypeKey(specializedType ?: ir.defaultType) }

  private val classId = ir.classIdOrFail

  fun isEmpty() =
    includes.isEmpty() && providerFactories.isEmpty() && (bindsMirror?.isEmpty() ?: true)

  /**
   * Creates a copy of this container with type-substituted provider factories. Used when a generic
   * binding container is included with concrete type arguments (e.g., `@Includes
   * TypedBindings<String>`).
   */
  context(_: IrMetroContext)
  fun withTypeSubstitution(type: IrType): BindingContainer {
    val remapper = ir.deepRemapperFor(type)
    val remappedFactories = providerFactories.mapValues { (_, factory) ->
      // All specializations share the same companion and static providers.
      if (!factory.requiresDispatchReceiver) {
        return@mapValues factory
      }

      when (factory) {
        is ProviderFactory.Metro -> factory.withRemappedTypes(remapper)
        is ProviderFactory.Dagger -> factory.withRemappedTypes(remapper)
      }
    }
    val remappedBindsMirror = bindsMirror?.let { mirror ->
      BindsMirror(
        ir = mirror.ir,
        bindsCallables = mirror.bindsCallables.mapTo(mutableSetOf()) { it.remapTypes(remapper) },
        multibindsCallables =
          mirror.multibindsCallables.mapTo(mutableSetOf()) { it.remapTypes(remapper) },
        optionalKeys = mirror.optionalKeys.mapTo(mutableSetOf()) { it.remapTypes(remapper) },
      )
    }
    return BindingContainer(
      isGraph = isGraph,
      canBeManaged = canBeManaged,
      ir = ir,
      includes = includes,
      providerFactories = remappedFactories,
      bindsMirror = remappedBindsMirror,
      specializedType = type,
    )
  }

  override fun equals(other: Any?): Boolean {
    if (other !is BindingContainer) {
      return false
    }

    return classId == other.classId && specializedType == other.specializedType
  }

  override fun hashCode(): Int = specializedType?.hashCode() ?: classId.hashCode()

  override fun toString(): String = classId.asString()
}
