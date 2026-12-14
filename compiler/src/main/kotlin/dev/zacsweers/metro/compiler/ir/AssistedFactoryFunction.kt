// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.ir.parameters.Parameter
import dev.zacsweers.metro.compiler.ir.parameters.Parameter.AssistedParameterKey.Companion.toAssistedParameterKey
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.util.TypeRemapper

/**
 * Reads a factory function's parameter types from this declaration and its annotations from
 * [originalDeclaration]. The [remapper] substitutes type parameters before keys are built.
 */
context(context: IrMetroContext)
internal fun IrSimpleFunction.assistedParameterKeys(
  originalDeclaration: IrSimpleFunction = this,
  remapper: TypeRemapper = NOOP_TYPE_REMAPPER,
): List<Parameter.AssistedParameterKey> {
  val parameters = regularParameters
  return originalDeclaration.regularParameters.mapIndexed { index, parameter ->
    val type = remapper.remapType(parameters[index].type)
    parameter.toAssistedParameterKey(
      context.metroSymbols,
      IrTypeKey(type, parameter.qualifierAnnotation()),
    )
  }
}

/**
 * Returns the keys of this constructor's `@Assisted` parameters in declaration order. The generated
 * factory's `invoke()` takes assisted arguments in this order. The [remapper] substitutes the
 * target's type parameters.
 */
context(context: IrMetroContext)
internal fun IrConstructor.assistedParameterKeys(
  remapper: TypeRemapper,
): List<Parameter.AssistedParameterKey> {
  return regularParameters
    .filter { parameter -> parameter.annotationsIn(context.metroSymbols.assistedAnnotations).any() }
    .map { parameter ->
      val type = remapper.remapType(parameter.type)
      parameter.toAssistedParameterKey(
        context.metroSymbols,
        IrTypeKey(type, parameter.qualifierAnnotation()),
      )
    }
}

/**
 * Returns this class's `@AssistedInject` constructor, or null if it has none. The annotation can be
 * on the class or on the constructor.
 */
context(context: IrMetroContext)
internal fun IrClass.findAssistedInjectConstructorOrNull(): IrConstructor? {
  val constructor = findInjectableConstructor(onlyUsePrimaryConstructor = false) ?: return null
  val assistedInjectAnnotations = context.metroSymbols.classIds.assistedInjectAnnotations
  val isAssistedInject =
    isAnnotatedWithAny(assistedInjectAnnotations) ||
      constructor.isAnnotatedWithAny(assistedInjectAnnotations)
  return if (isAssistedInject) {
    constructor
  } else {
    null
  }
}
