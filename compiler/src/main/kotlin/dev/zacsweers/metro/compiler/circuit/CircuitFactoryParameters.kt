// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.circuit

import dev.zacsweers.metro.compiler.ClassIds
import dev.zacsweers.metro.compiler.MetroIds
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

/** Circuit requires explicit injection even when contributions imply injection elsewhere. */
internal val ClassIds.circuitInjectAnnotations: Set<ClassId>
  get() = allInjectAnnotations

internal val ClassIds.circuitWrapperTypes: Set<ClassId>
  get() = buildSet {
    addAll(MetroIds.ClassIds.commonMetroProviders)
    addAll(providerTypes)
    addAll(lazyTypes)
    addAll(suspendProviderModelingTypes)
    addAll(suspendLazyTypes)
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
internal inline fun CircuitCodegenTarget.parameterSource(
  factoryType: FactoryType,
  instantiationType: InstantiationType,
  classId: ClassId?,
  wrapperTypes: Set<ClassId>,
  hasStarArgument: Boolean,
  isOrImplements: (ClassId) -> Boolean,
): CircuitParameterSource {
  // Star-projected wrappers request an exact binding for the whole type.
  if (!hasStarArgument && classId in wrapperTypes) {
    return CircuitParameterSource.DIRECT
  }

  val isCircuit = this == CircuitCodegenTarget.CIRCUIT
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

  if (providesScreen && isOrImplements(screenClassId)) {
    return CircuitParameterSource.SCREEN
  }

  if (providesUiParameters && isOrImplements(uiStateClassId)) {
    return CircuitParameterSource.UI_STATE
  }

  // Plain values and maps are resolved once per successful create() call.
  return CircuitParameterSource.PROVIDER
}
