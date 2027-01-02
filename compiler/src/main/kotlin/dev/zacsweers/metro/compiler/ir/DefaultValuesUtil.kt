// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.OptionalBindingBehavior
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.ir.graph.expressions.BindingExpressionGenerator.AccessType
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationBase
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.impl.IrGetValueImpl
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.util.SYNTHETIC_OFFSET
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.patchDeclarationParents
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid

/**
 * The injected function can be private. Its defaults can reference file-private declarations. Keep
 * the wrapper in the original file so JVM accessor lowering and KLIB serialization see the same
 * owner as the source.
 */
internal fun IrClass.useSourceFileForPrivateAccess(source: IrFunction) {
  val destination = source.file
  val needsPrivateAccess =
    source.visibility == DescriptorVisibilities.PRIVATE ||
      source.parameters.any { it.defaultValue != null }
  if (file == destination || !needsPrivateAccess) {
    return
  }

  file.declarations.remove(this)
  destination.addChild(this)
}

private abstract class DefaultValueTransformer(private val isTopLevelFunction: Boolean) :
  IrElementTransformerVoid() {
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
}

context(context: IrMetroContext)
internal fun IrValueParameter.copyInjectedDefault(
  invoke: IrFunction,
  remapper: TypeRemapper,
  argument: (IrGetValue) -> IrExpression?,
): IrExpression {
  val transformer =
    object : DefaultValueTransformer(isTopLevelFunction = true) {
      override fun visitGetValue(expression: IrGetValue): IrExpression =
        argument(expression) ?: super.visitGetValue(expression)
    }
  context.graphIntrinsics.copiedDefault(parent, invoke)
  return checkNotNull(defaultValue)
    .expression
    .deepCopyWithSymbols(initialParent = invoke, remapper = remapper)
    .transform(transformer, null)
}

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
    object : DefaultValueTransformer(isTopLevelFunction) {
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
          val source = sourceParameters[index]
          val target = targetParameters[index]
          val newGet = IrGetValueImpl(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, target.symbol)
          if (!wrapInProvider) {
            return newGet
          }

          // Reconstruct the declared wrapper stack before using the reference in the default.
          return context.createIrBuilder(target.symbol).run {
            typeAsProviderArgument(
              source.defaultValueTypeKey(),
              newGet,
              isAssisted = false,
              isGraphInstance = false,
              actualAccess = AccessType.of(target.defaultValueTypeKey()),
            )
          }
        }
        return super.visitGetValue(expression)
      }
    }

  val optionalBindingsDisabled =
    context.options.optionalBindingBehavior == OptionalBindingBehavior.DISABLED
  val preservesOnlyAssistedDefaults = optionalBindingsDisabled && !preserveAllDefaults

  for ((index, parameter = value) in sourceParameters.withIndex()) {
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
    context.graphIntrinsics.copiedDefault(parameter.parent, targetParameter.parent)
  }
}

context(context: IrMetroContext)
private fun IrValueParameter.defaultValueTypeKey(): IrContextualTypeKey =
  type.asContextualTypeKey(
    qualifierAnnotation = null,
    hasDefault = false,
    patchMutableCollections = false,
    declaration = this,
  )

/**
 * Normalizes a default to the factory's `Provider<T>` or `SuspendProvider<T>` storage type. A Metro
 * provider already matches when it wraps the stored value directly. Interop providers need an
 * adapter.
 *
 * A recognized function provider already has the function type we pass to the provider helper. For
 * ordinary values we generate `provider { default }`. For wrapped values the lambda unwraps each
 * layer so that the factory can reconstruct the requested wrappers when it uses the value. Map
 * entries keep their own wrappers.
 */
context(context: IrMetroContext)
private fun factoryDefault(
  source: IrValueParameter,
  target: IrValueParameter,
  expression: IrExpression,
): IrExpression {
  val symbols = context.metroSymbols
  val wrappedType = source.defaultValueTypeKey().wrappedType
  val sourceClassId = source.type.rawTypeOrNull()?.classId
  val targetClassId = target.type.rawTypeOrNull()?.classId
  val wrapsScalar = wrappedType.immediateInnerType()?.isScalarLeaf() == true
  if (wrapsScalar && sourceClassId == targetClassId) {
    return expression
  }

  val builder = context.createIrBuilder(target.symbol)
  val isInteropProvider = sourceClassId in symbols.classIds.nonFunctionProviderTypes
  if (wrapsScalar && isInteropProvider) {
    // Use the declared provider type because a default like error("missing") has type Nothing.
    return with(builder) {
      with(symbols.providerTypeConverter) {
        expression.convertTo(target.defaultValueTypeKey(), providerType = source.type)
      }
    }
  }

  val valueType = target.type.requireSimpleType(target).arguments.single().typeOrFail
  val usesSuspendProvider = targetClassId == MetroIds.ClassIds.metroSuspendProvider
  val factoryFunction =
    if (usesSuspendProvider) {
      symbols.metroSuspendProviderFunction
    } else {
      symbols.metroProviderFunction
    }
  val canUseDefaultLambda =
    when (wrappedType) {
      is WrappedType.Provider -> wrappedType.providerType == MetroIds.ClassIds.function0
      is WrappedType.SuspendProvider ->
        wrappedType.providerType == MetroIds.ClassIds.suspendFunction0
      else -> false
    }
  val providerFunction =
    if (canUseDefaultLambda && wrapsScalar) {
      expression
    } else {
      irLambda(
        parent = target.parent,
        valueParameters = emptyList(),
        returnType = valueType,
        receiverParameter = null,
        suspend = usesSuspendProvider,
      ) {
        +irReturn(unwrapFactoryDefault(expression, source.type, wrappedType, valueType))
      }
    }

  return builder.irInvoke(
    callee = factoryFunction,
    typeHint = target.type,
    typeArgs = listOf(valueType),
    args = listOf(providerFunction),
  )
}

context(context: IrMetroContext)
private fun IrBuilderWithScope.unwrapFactoryDefault(
  expression: IrExpression,
  declaredType: IrType,
  wrappedType: WrappedType<IrType>,
  valueType: IrType,
): IrExpression {
  val innerType = wrappedType.immediateInnerType() ?: return expression
  val symbols = context.metroSymbols
  val accessor =
    when (wrappedType) {
      is WrappedType.Provider -> symbols.providerValue(declaredType)
      is WrappedType.Lazy -> symbols.lazyValue(declaredType)
      is WrappedType.SuspendProvider -> {
        if (wrappedType.providerType == MetroIds.ClassIds.suspendFunction0) {
          context.irBuiltIns.suspendFunctionN(0).requireSimpleFunction(MetroIds.StringNames.INVOKE)
        } else {
          symbols.suspendProviderInvoke
        }
      }
      is WrappedType.SuspendLazy -> symbols.suspendLazyAwait
      is WrappedType.Canonical,
      is WrappedType.Map -> return expression
    }

  val declaredInnerType = declaredType.requireSimpleType().arguments.single().typeOrFail
  val accessorResultType =
    if (innerType.isScalarLeaf()) {
      valueType
    } else {
      declaredInnerType
    }
  val unwrapped =
    irInvoke(dispatchReceiver = expression, callee = accessor, typeHint = accessorResultType)

  return unwrapFactoryDefault(unwrapped, declaredInnerType, innerType, valueType)
}
