// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.circuit

import dev.zacsweers.metro.compiler.ClassIds
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

/** How the generated factory instantiates its target. */
internal enum class InstantiationType {
  /** Call a top-level composable function. */
  FUNCTION,

  /** Instantiate a Presenter or Ui class directly. */
  CLASS,

  /**
   * Delegate to the nested assisted factory. An ordinary dependency can also be named `factory`.
   */
  ASSISTED_FACTORY;

  companion object {
    fun forClass(isAssistedFactory: Boolean): InstantiationType {
      return if (isAssistedFactory) {
        ASSISTED_FACTORY
      } else {
        CLASS
      }
    }
  }
}

/** Describes the source declaration and screen for a factory generated in FIR or IR. */
internal sealed interface CircuitFactoryTarget<out ClassSymbol : Any, out FunctionSymbol : Any> {
  /** The class ID for @Origin. Top-level functions have no origin class. */
  val originClassId: ClassId?
  val codegenTarget: CircuitCodegenTarget
  /** The ClassId of the factory to generate. */
  val factoryClassId: ClassId
  val screenType: ClassId
  /** The scope ClassId from @CircuitInject. */
  val scopeClassId: ClassId
  /** The annotated class, or null for a function. FIR uses it for deferred parameter resolution. */
  val classSymbol: ClassSymbol?
  val factoryType: FactoryType?
  val instantiationType: InstantiationType
  /** The original function symbol. Only set for function-based factories. */
  val originalFunctionSymbol: FunctionSymbol?
  /** One entry per source parameter, including arguments supplied by Circuit. */
  val parameterSources: List<CircuitParameterSource>
}

/** Where a generated factory gets an argument for the source constructor or function. */
internal enum class CircuitParameterSource(val runtimeName: Name? = null) {
  SCREEN(CircuitNames.screen),
  NAVIGATOR(CircuitNames.navigator),
  UI_STATE(CircuitNames.state),
  MODIFIER(CircuitNames.modifier),
  DIRECT,
  PROVIDER;

  /** Only injected dependencies appear in the factory's constructor. */
  inline fun <T> factoryParameterType(type: T, wrap: (T) -> T): T? =
    when (this) {
      DIRECT -> type
      PROVIDER -> wrap(type)
      else -> null
    }
}

/**
 * FIR and IR must agree on the factory's fields and how to read them in `create()`. Screens and UI
 * states can be subtypes. Navigator and Modifier require exact matches. CircuitContext is reserved
 * for the factory itself.
 */
internal inline fun CircuitFactoryTarget<*, *>.parameterSource(
  classId: ClassId?,
  classIds: ClassIds,
  hasStarArgument: Boolean,
  isOrImplements: (ClassId) -> Boolean,
): CircuitParameterSource {
  // Star-projected wrappers request an exact binding for the whole type.
  if (!hasStarArgument && classId in classIds.circuitWrapperTypes) {
    return CircuitParameterSource.DIRECT
  }

  val isCircuit = codegenTarget == CircuitCodegenTarget.CIRCUIT
  val providesNavigator = isCircuit && factoryType == FactoryType.PRESENTER
  if (providesNavigator && classId == CircuitClassIds.Navigator) {
    return CircuitParameterSource.NAVIGATOR
  }

  // SubCircuit supplies a screen to class targets and state and modifier to UI functions.
  val providesScreen = isCircuit || instantiationType == InstantiationType.CLASS
  val supportsUiParameters = isCircuit || instantiationType == InstantiationType.FUNCTION
  val providesUiParameters = supportsUiParameters && factoryType == FactoryType.UI
  if (providesUiParameters && classId == CircuitClassIds.Modifier) {
    return CircuitParameterSource.MODIFIER
  }

  if (providesScreen && isOrImplements(codegenTarget.screenClassId)) {
    return CircuitParameterSource.SCREEN
  }

  if (providesUiParameters && isOrImplements(codegenTarget.uiStateClassId)) {
    return CircuitParameterSource.UI_STATE
  }

  // Plain values and maps are resolved once per successful create() call.
  return CircuitParameterSource.PROVIDER
}
