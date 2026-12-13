// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.OptionalBindingBehavior
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.symbols.Symbols
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.declarations.IrDeclarationBase
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.impl.IrCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetValueImpl
import org.jetbrains.kotlin.ir.expressions.impl.fromSymbolOwner
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.util.SYNTHETIC_OFFSET
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.patchDeclarationParents
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid

/**
 * Remaps default value expressions from [sourceParameters] to [targetParameters].
 *
 * This works for both simple scalar values, complex expressions, instance references, and
 * back-references to other parameters. Part of supporting that is a local
 * [IrElementTransformerVoid] that remaps those references to the new parameters. Graph creators
 * preserve factory defaults independently of optional-binding configuration. Their defaults can
 * read the canonical factory through [receiverExpression].
 */
context(context: IrMetroContext)
internal fun copyParameterDefaultValues(
  providerFunction: IrFunction?,
  sourceMetroParameters: Parameters,
  sourceParameters: List<IrValueParameter>,
  targetParameters: List<IrValueParameter>,
  containerParameter: IrValueParameter?,
  wrapInProvider: Boolean = false,
  isTopLevelFunction: Boolean = false,
  preserveAllDefaults: Boolean = false,
  receiverExpression: (() -> IrExpression)? = null,
) {
  if (sourceParameters.isEmpty()) {
    return
  }
  check(sourceParameters.size == targetParameters.size) {
    "Source parameters (${sourceParameters.size}) and target parameters (${targetParameters.size}) must be the same size! Function: ${sourceParameters.first().parent.kotlinFqName}\nSource: ${sourceParameters.map { "${it.name}: ${it.type}" }}\nTarget: ${targetParameters.map { "${it.name}: ${it.type}" }}"
  }

  val transformer =
    object : IrElementTransformerVoid() {
      override fun visitDeclaration(declaration: IrDeclarationBase): IrStatement {
        // Copied declarations are emitted independently and need their own JVM lowering state.
        // https://github.com/ZacSweers/metro/issues/3119
        // https://youtrack.jetbrains.com/issue/KT-91562
        declaration.attributeOwnerId = declaration
        return super.visitDeclaration(declaration)
      }

      override fun visitExpression(expression: IrExpression): IrExpression {
        if (isTopLevelFunction) {
          // https://youtrack.jetbrains.com/issue/KT-81656
          expression.startOffset = SYNTHETIC_OFFSET
          expression.endOffset = SYNTHETIC_OFFSET
        }
        return super.visitExpression(expression)
      }

      override fun visitGetValue(expression: IrGetValue): IrExpression {
        // Check if the expression is the instance receiver
        if (expression.symbol == providerFunction?.dispatchReceiverParameter?.symbol) {
          receiverExpression?.let {
            return it()
          }
          return IrGetValueImpl(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, containerParameter!!.symbol)
        }
        val index = sourceParameters.indexOfFirst { it.symbol == expression.symbol }
        if (index != -1) {
          val newGet =
            IrGetValueImpl(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, targetParameters[index].symbol)
          return if (wrapInProvider) {
            // Need to call invoke on the get
            IrCallImpl.fromSymbolOwner(
                SYNTHETIC_OFFSET,
                SYNTHETIC_OFFSET,
                // Unpack the provider type
                newGet.type.requireSimpleType().arguments[0].typeOrFail,
                context.metroSymbols.providerInvoke,
              )
              .apply { this.dispatchReceiver = newGet }
          } else {
            newGet
          }
        }
        return super.visitGetValue(expression)
      }
    }

  val optionalBindingsDisabled =
    context.options.optionalBindingBehavior == OptionalBindingBehavior.DISABLED
  val preservesOnlyAssistedDefaults = optionalBindingsDisabled && !preserveAllDefaults

  for ([index, parameter] in sourceParameters.withIndex()) {
    // If we did get assisted parameters, do copy them over (i.e. top-level function injection)
    if (
      preservesOnlyAssistedDefaults && sourceMetroParameters[parameter.name]?.isAssisted != true
    ) {
      continue
    }
    val defaultValue = parameter.defaultValue ?: continue

    val targetParameter = targetParameters[index]
    val copiedDefault =
      defaultValue
        .deepCopyWithSymbols(initialParent = parameter.parent)
        .transform(transformer, null)

    if (wrapInProvider) {
      copiedDefault.expression =
        factoryDefault(parameter, targetParameter, copiedDefault.expression)
    }

    // Reparent after wrapping so nested functions belong to their new enclosing declarations.
    copiedDefault.patchDeclarationParents(targetParameter.parent)
    targetParameter.defaultValue = copiedDefault
  }
}

/**
 * The factory's create function expects a `Provider<T>`. A default of type `Provider<T>` already
 * matches that parameter. Interop providers need an adapter to Metro's provider type.
 *
 * When `enableFunctionProviders` is on, Metro treats `Function0` as a provider intrinsic. Its
 * default is already a `() -> T` that we can pass directly to `provider(fn)`. Wrapping it in
 * another lambda would produce a `Provider<() -> T>`.
 *
 * For ordinary values we generate `provider { default }`. For `Lazy<T>` we generate `provider {
 * default.value }` so the provider returns `T` and defers evaluation until first use.
 */
context(context: IrMetroContext)
private fun factoryDefault(
  source: IrValueParameter,
  target: IrValueParameter,
  expression: IrExpression,
): IrExpression {
  val classId = source.type.rawTypeOrNull()?.classId
  if (classId == Symbols.ClassIds.metroProvider) {
    return expression
  }

  val builder = context.createIrBuilder(target.symbol)
  if (classId in context.metroSymbols.classIds.nonFunctionProviderTypes) {
    val targetKey =
      target.type.asContextualTypeKey(
        qualifierAnnotation = null,
        hasDefault = true,
        patchMutableCollections = false,
        declaration = target,
      )

    // Use the declared provider type because a default like error("missing") has type Nothing.
    return with(builder) {
      with(context.metroSymbols.providerTypeConverter) {
        expression.convertTo(targetKey, providerType = source.type)
      }
    }
  }

  val valueType = target.type.requireSimpleType(target).arguments[0].typeOrFail
  val isFunctionProvider =
    context.options.enableFunctionProviders && classId == Symbols.ClassIds.function0
  val providerFunction =
    if (isFunctionProvider) {
      expression
    } else {
      irLambda(
        parent = target.parent,
        valueParameters = emptyList(),
        returnType = valueType,
        receiverParameter = null,
      ) {
        // The factory wraps the provider in a Lazy when it calls the constructor.
        val value =
          if (source.type.implementsLazyType()) {
            irInvoke(
              dispatchReceiver = expression,
              callee = context.metroSymbols.lazyValue(source.type),
              typeHint = valueType,
            )
          } else {
            expression
          }

        +irReturn(value)
      }
    }

  return builder.irInvoke(
    callee = context.metroSymbols.metroProviderFunction,
    typeHint = target.type,
    typeArgs = listOf(valueType),
    args = listOf(providerFunction),
  )
}
