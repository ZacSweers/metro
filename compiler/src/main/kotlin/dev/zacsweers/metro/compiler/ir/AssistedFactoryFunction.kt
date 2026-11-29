// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.ir.parameters.Parameter
import dev.zacsweers.metro.compiler.ir.parameters.Parameter.AssistedParameterKey.Companion.toAssistedParameterKey
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.kotlinFqName

/**
 * A function that creates an `@AssistedInject` class. Its parameters supply the target
 * constructor's `@Assisted` parameters, matched by [Parameter.AssistedParameterKey].
 *
 * `@AssistedFactory` functions and graph members that return an `@AssistedInject` class both use
 * this.
 */
internal data class AssistedFactoryFunction(
  val simpleName: String,
  val qualifiedName: String,
  val returnType: IrType,
  val originalFunction: IrSimpleFunction,
  val parameterKeys: List<Parameter.AssistedParameterKey>,
) {

  companion object {
    /**
     * Reads parameter types from this function and annotations from [originalDeclaration]. The
     * [remapper] substitutes type parameters in those types before keys are built.
     */
    context(context: IrMetroContext)
    fun IrSimpleFunction.toAssistedFactoryFunction(
      originalDeclaration: IrSimpleFunction,
      remapper: TypeRemapper? = null,
    ): AssistedFactoryFunction {
      val params = parameters()
      return AssistedFactoryFunction(
        simpleName = originalDeclaration.name.asString(),
        qualifiedName = originalDeclaration.kotlinFqName.asString(),
        returnType = returnType,
        originalFunction = originalDeclaration,
        parameterKeys =
          originalDeclaration.regularParameters.mapIndexed { index, param ->
            val baseTypeKey = params.regularParameters[index].typeKey
            val substitutedTypeKey = remapper?.let { baseTypeKey.remapTypes(it) } ?: baseTypeKey
            param.toAssistedParameterKey(
              symbols = context.metroSymbols,
              typeKey = substitutedTypeKey,
            )
          },
      )
    }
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
  return parameters()
    .regularParameters
    .filter { parameter -> parameter.isAssisted }
    .map { parameter ->
      val substitutedTypeKey = parameter.typeKey.remapTypes(remapper)
      parameter
        .copy(contextualTypeKey = parameter.contextualTypeKey.withIrTypeKey(substitutedTypeKey))
        .assistedParameterKey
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
