// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.compiler.CompanionMode
import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.applyIf
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.ProviderTypeParameterOrder
import dev.zacsweers.metro.compiler.ir.addAnnotationCompat
import dev.zacsweers.metro.compiler.ir.addAnnotationsCompat
import dev.zacsweers.metro.compiler.ir.addHiddenFromObjCAnnotation
import dev.zacsweers.metro.compiler.ir.addStaticAnnotations
import dev.zacsweers.metro.compiler.ir.annotationClass
import dev.zacsweers.metro.compiler.ir.annotationsCompat
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.buildAnnotation
import dev.zacsweers.metro.compiler.ir.buildDeepSubstitutionMap
import dev.zacsweers.metro.compiler.ir.canBeInlined
import dev.zacsweers.metro.compiler.ir.copyParameterDefaultValues
import dev.zacsweers.metro.compiler.ir.copyTo
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.deepCopyWithSymbols
import dev.zacsweers.metro.compiler.ir.deepRemapperFor
import dev.zacsweers.metro.compiler.ir.extensionReceiverParameterCompat
import dev.zacsweers.metro.compiler.ir.findAnnotations
import dev.zacsweers.metro.compiler.ir.hasMetroDefault
import dev.zacsweers.metro.compiler.ir.irCallConstructorWithSameParameters
import dev.zacsweers.metro.compiler.ir.irExprBodySafe
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.isFactoryCreate
import dev.zacsweers.metro.compiler.ir.isStaticIsh
import dev.zacsweers.metro.compiler.ir.parameters.Parameter
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.dedupeParameters
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import dev.zacsweers.metro.compiler.ir.parameters.toFactoryProviderKey
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.replaceAnnotationsCompat
import dev.zacsweers.metro.compiler.ir.requireStaticIshDeclarationContainer
import dev.zacsweers.metro.compiler.ir.setDispatchReceiver
import dev.zacsweers.metro.compiler.ir.setExtensionReceiver
import dev.zacsweers.metro.compiler.ir.stubExpression
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.mirrorIrConstructorCalls
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.builders.declarations.addGetter
import org.jetbrains.kotlin.ir.builders.declarations.addProperty
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.irExprBody
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrTypeParameter
import org.jetbrains.kotlin.ir.declarations.IrTypeParametersContainer
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.IrTypeSubstitutor
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeWithParameters
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.companionObject
import org.jetbrains.kotlin.ir.util.copyTypeParameters
import org.jetbrains.kotlin.ir.util.copyTypeParametersFrom
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.platform.jvm.isJvm

/** Headers need inline bodies because the consumer copies them into its own code. */
context(context: IrMetroContext)
internal fun IrSimpleFunction.needsFactoryBody(): Boolean = !context.headerMode || isInline

/**
 * Implement a static `create()` function for a given [targetConstructor].
 *
 * ```kotlin
 * // Simple
 * fun create(valueProvider: Provider<String>): Example_Factory = Example_Factory(valueProvider)
 *
 * // Generic
 * fun <T> create(valueProvider: Provider<T>): Example_Factory<T> = Example_Factory<T>(valueProvider)
 * ```
 */
@IgnorableReturnValue
context(context: IrMetroContext)
internal fun generateStaticCreateFunction(
  objectClassToGenerateIn: IrClass,
  factoryClass: IrClass,
  sourceTypeParameters: IrClass,
  returnTypeProvider: (List<IrTypeParameter>) -> IrType, // Not called if assisted inject
  targetConstructor: IrConstructorSymbol,
  parameters: Parameters,
  sourceFunction: IrFunction?,
  patchCreationParams: Boolean = true,
  isAssistedInject: Boolean = false,
  wrapInSuspendProvider: Boolean = false,
  stubDefaults: Boolean = true,
  functionTypeParameters: List<IrTypeParameter> = emptyList(),
): IrSimpleFunction {
  val createFunction =
    objectClassToGenerateIn
      .addFunction(
        name = MetroIds.StringNames.CREATE,
        // Placeholder, replaced in body
        returnType = context.irBuiltIns.unitType,
        // Helpers on a class are companion-block members, which have no receiver.
        isStatic = !objectClassToGenerateIn.isObject,
        origin = Origins.FactoryCreateFunction,
      )
      .apply {
        val (typeParams, typeRemapper) =
          copyFactoryTypeParameters(
            sourceClass = sourceTypeParameters,
            functionTypeParameters = functionTypeParameters,
            keepReified = false,
          )

        this.returnType =
          if (isAssistedInject) {
            factoryClass.symbol.typeWithParameters(typeParams)
          } else {
            returnTypeProvider(typeParams)
          }
        addParameters(
          parameters.allParameters.filterNot { it.isAssisted },
          wrapInProvider = true,
          copyQualifiers = true,
          stubDefaults = stubDefaults,
          typeRemapper = { type -> typeRemapper.remapType(type) },
          wrapInSuspendProvider = wrapInSuspendProvider,
        )
        addHiddenFromObjCAnnotation(this)
        addStaticAnnotations(this)
        if (factoryClass.shouldRegisterGeneratedFactoryMembersAsMetadataVisible()) {
          context.metadataDeclarationRegistrarCompat.registerFunctionAsMetadataVisible(this)
        }
      }
  transformStaticCreateFunction(
    factoryClass = factoryClass,
    targetConstructor = targetConstructor,
    parameters = parameters,
    providerFunction = sourceFunction,
    patchCreationParams = patchCreationParams,
    copyQualifiers = false, // We've already done it
    createFunction = createFunction,
  )
  return createFunction
}

@IgnorableReturnValue
context(context: IrMetroContext)
internal fun transformStaticCreateFunction(
  objectClassToGenerateIn: IrClass,
  factoryClass: IrClass,
  targetConstructor: IrConstructorSymbol,
  parameters: Parameters,
  providerFunction: IrFunction?,
  patchCreationParams: Boolean = true,
  copyQualifiers: Boolean = false,
): IrSimpleFunction {
  val createFunction =
    objectClassToGenerateIn.functions.first { it.origin == Origins.FactoryCreateFunction }
  transformStaticCreateFunction(
    factoryClass = factoryClass,
    targetConstructor = targetConstructor,
    parameters = parameters,
    providerFunction = providerFunction,
    patchCreationParams = patchCreationParams,
    copyQualifiers = copyQualifiers,
    createFunction = createFunction,
  )
  return createFunction
}

context(context: IrMetroContext)
private fun transformStaticCreateFunction(
  factoryClass: IrClass,
  targetConstructor: IrConstructorSymbol,
  parameters: Parameters,
  providerFunction: IrFunction?,
  patchCreationParams:
    Boolean, // TODO Apply parameter defaults when creating the factory functions.
  copyQualifiers: Boolean,
  createFunction: IrSimpleFunction,
) {
  createFunction.apply {
    if (patchCreationParams) {
      val instanceParam = regularParameters.find { it.origin == Origins.InstanceParameter }
      val valueParamsToPatch = nonDispatchParameters.filter {
        it.origin == Origins.RegularParameter
      }
      copyParameterDefaultValues(
        providerFunction = providerFunction,
        sourceMetroParameters = parameters,
        sourceParameters =
          parameters.nonDispatchParameters
            .filterNot { it.isAssisted || it.ir?.origin == Origins.InstanceParameter }
            .map { it.asValueParameter },
        targetParameters = valueParamsToPatch,
        containerParameter = instanceParam,
        wrapInProvider = true,
      )
    }

    // Copy qualifier annotations from source parameters to function parameters
    if (copyQualifiers) {
      for ((i, param) in regularParameters.withIndex()) {
        val sourceParam = parameters.regularParameters[i]
        val qualifier = sourceParam.typeKey.qualifier ?: continue
        val qualifierAlreadyPresent =
          param.annotationsCompat().any { existing -> IrAnnotation(existing) == qualifier }
        if (qualifierAlreadyPresent) continue

        with(context) {
          metadataDeclarationRegistrarCompat.addMetadataVisibleAnnotationsToElement(
            param,
            listOf(qualifier.ir.deepCopyWithSymbols()),
          )
        }
      }
    }

    if (!needsFactoryBody()) {
      return
    }

    body =
      context.createIrBuilder(symbol).run {
        irExprBodySafe(
          if (factoryClass.isObject) {
            irGetObject(factoryClass.symbol)
          } else {
            irCallConstructorWithSameParameters(createFunction, targetConstructor)
          },
        )
      }
  }
}

/**
 * Generates a static `newInstance()` function into a given [parentClass].
 *
 * ```
 * // Simple
 * fun newInstance(value: T): Example = Example(value)
 *
 * // Generic
 * fun <T> newInstance(value: T): Example<T> = Example<T>(value)
 *
 * // Provider
 * fun newInstance(value: Provider<String>): Example = Example(value)
 * ```
 */
context(context: IrMetroContext)
internal fun generateStaticNewInstanceFunction(
  parentClass: IrClass,
  factoryClass: IrClass = parentClass,
  sourceTypeParameters: IrClass,
  returnTypeProvider: (List<IrTypeParameter>) -> IrType,
  sourceMetroParameters: Parameters,
  sourceParameters: List<IrValueParameter>,
  signatureAnnotations: MetroAnnotations<IrAnnotation>? = null,
  functionName: String = MetroIds.StringNames.NEW_INSTANCE,
  targetFunction: IrFunction? = null,
  isSuspend: Boolean = false,
  functionTypeParameters: List<IrTypeParameter> = emptyList(),
  buildBody: IrBuilderWithScope.(IrSimpleFunction) -> IrExpression,
): IrSimpleFunction {
  // inline can only work if the target is visible
  val isInline = targetFunction?.canBeInlined() == true
  val newInstanceFunction =
    parentClass
      .addFunction(
        name = functionName,
        // Placeholder, replaced in body
        returnType = context.irBuiltIns.unitType,
        // Helpers on a class are companion-block members, which have no receiver.
        isStatic = !parentClass.isObject,
        origin = Origins.FactoryNewInstanceFunction,
        isSuspend = isSuspend,
        isInline = isInline,
      )
      .apply {
        val (typeParams, typeRemapper) =
          copyFactoryTypeParameters(
            sourceClass = sourceTypeParameters,
            functionTypeParameters = functionTypeParameters,
            keepReified = isInline,
          )

        this.returnType = returnTypeProvider(typeParams)
        signatureAnnotations?.let {
          copySignatureAnnotations(factoryClass, targetFunction, it)
        }
        addParameters(
          sourceMetroParameters.allParameters,
          wrapInProvider = false,
          copyQualifiers = true,
          copyAssisted = signatureAnnotations != null,
          copySourceOffsets = signatureAnnotations != null,
          typeRemapper = { type -> typeRemapper.remapType(type) },
        )
        addHiddenFromObjCAnnotation(this)
        addStaticAnnotations(this)
        if (factoryClass.shouldRegisterGeneratedFactoryMembersAsMetadataVisible()) {
          context.metadataDeclarationRegistrarCompat.registerFunctionAsMetadataVisible(this)
        }
      }
  transformStaticNewInstanceFunction(
    sourceMetroParameters = sourceMetroParameters,
    sourceParameters = sourceParameters,
    targetFunction = targetFunction,
    newInstanceFunction = newInstanceFunction,
    buildBody = buildBody,
  )
  return newInstanceFunction
}

context(context: IrMetroContext)
private fun transformStaticNewInstanceFunction(
  sourceMetroParameters: Parameters,
  sourceParameters: List<IrValueParameter>,
  targetFunction: IrFunction?,
  newInstanceFunction: IrSimpleFunction,
  buildBody: IrBuilderWithScope.(IrSimpleFunction) -> IrExpression,
) {
  newInstanceFunction.apply {
    val instanceParam = regularParameters.find { it.origin == Origins.InstanceParameter }
    val valueParametersToMap = nonDispatchParameters.filter {
      it.origin == Origins.RegularParameter
    }
    copyParameterDefaultValues(
      providerFunction = targetFunction,
      sourceMetroParameters = sourceMetroParameters,
      sourceParameters = sourceParameters,
      targetParameters = valueParametersToMap,
      containerParameter = instanceParam,
    )

    if (!needsFactoryBody()) {
      return
    }

    body = context.createIrBuilder(symbol).run { irExprBodySafe(buildBody(this@apply)) }
  }
}

/**
 * Generates a metadata-visible declaration in the factory class that matches the target callable.
 * This declaration is used in downstream compilations to read the callable's signature and also
 * dirty IC.
 */
context(context: IrMetroContext)
internal fun generateMetadataVisibleDeclarationMirror(
  factoryClass: IrClass,
  target: IrFunction?,
  backingField: IrField?,
  annotations: MetroAnnotations<IrAnnotation>,
  registerAsMetadataVisible: Boolean = true,
): IrSimpleFunction {
  val returnType =
    target?.returnType
      ?: backingField?.type
      ?: error("Either target or backingField must be non-null")

  val sourceProperty =
    target?.propertyIfAccessorCompat as? IrProperty
      ?: backingField?.correspondingPropertySymbol?.owner
  // Mirrors declare context parameters and receivers as regular parameters, which getters can't
  // have.
  val hasReceiverDependencies = target?.hasContextOrExtensionParameters() == true
  val isPrivateProperty = sourceProperty?.visibility == DescriptorVisibilities.PRIVATE
  val shouldGeneratePropertyMirror =
    context.options.enablePrivateProviderProperties && isPrivateProperty && !hasReceiverDependencies
  val isInline = target?.canBeInlined() == true
  val property =
    if (shouldGeneratePropertyMirror) {
      factoryClass.addProperty {
        name = MetroIds.Names.declarationMirror
        visibility = DescriptorVisibilities.PUBLIC
        modality = Modality.FINAL
        origin = Origins.Default
      }
    } else {
      null
    }

  val function =
    if (property != null) {
      property.addGetter {
        this.returnType = returnType
        visibility = DescriptorVisibilities.PUBLIC
        modality = Modality.FINAL
        origin = Origins.Default
        this.isInline = isInline
        isSuspend = target is IrSimpleFunction && target.isSuspend
      }
    } else {
      factoryClass.addFunction {
        name = MetroIds.Names.declarationMirror
        this.returnType = returnType
        this.isInline = isInline
        this.isSuspend = target is IrSimpleFunction && target.isSuspend
      }
    }
  function.apply {
    val typeSubstitution =
      if (target is IrConstructor) {
        val sourceClass = factoryClass.parentAsClass
        val copiedTypeParameters = copyTypeParametersFrom(sourceClass)
        sourceClass.typeParameters.zip(copiedTypeParameters).associate { (source, copied) ->
          source.symbol to copied.defaultType
        }
      } else if (target != null && target.typeParameters.isNotEmpty()) {
        // Generic providers declare the container's copies and then the function's own type
        // parameters with their bounds, so other modules can read the full signature.
        val sourceClass = factoryClass.parentAsClass
        val factoryClassTypeParameters =
          ProviderTypeParameterOrder.splitByContainerCount(
            factoryClass.typeParameters,
            sourceClass.typeParameters.size,
          )

        val copiedContainerTypeParameters = copyTypeParameters(factoryClassTypeParameters.container)
        val copiedFunctionTypeParameters =
          copyProviderFunctionTypeParameters(
            functionTypeParameters = target.typeParameters,
            sourceContainerTypeParameters = sourceClass.typeParameters,
            copiedContainerTypeParameters = copiedContainerTypeParameters,
            keepReified = isInline,
          )

        buildMap {
          val copiedTypeParameters =
            ProviderTypeParameterOrder.join(
              container = copiedContainerTypeParameters,
              function = copiedFunctionTypeParameters,
            )

          factoryClass.typeParameters.zip(copiedTypeParameters).forEach { (source, copied) ->
            put(source.symbol, copied.defaultType)
          }
          sourceClass.typeParameters.zip(copiedContainerTypeParameters).forEach { (source, copied)
            ->
            put(source.symbol, copied.defaultType)
          }
          target.typeParameters.zip(copiedFunctionTypeParameters).forEach { (source, copied) ->
            put(source.symbol, copied.defaultType)
          }
        }
      } else {
        // Copy type parameters from the factory class (e.g., generic binding containers)
        val copiedTypeParameters = copyTypeParametersFrom(factoryClass)
        buildMap {
          factoryClass.typeParameters.zip(copiedTypeParameters).forEach { (source, copied) ->
            put(source.symbol, copied.defaultType)
          }
          factoryClass.parentAsClass.typeParameters.zip(copiedTypeParameters).forEach {
            (source, copied) ->
            put(source.symbol, copied.defaultType)
          }
        }
      }
    copySignatureAnnotations(factoryClass, target, annotations)
    if (target != null) {
      with(context.compatContext) { copyParametersFromCompat(target, typeSubstitution) }
      target.extensionReceiverParameterCompat?.let { receiver ->
        val receiverType = IrTypeSubstitutor(typeSubstitution).substitute(receiver.type)
        setExtensionReceiver(receiver.copyTo(this, type = receiverType))
      }
    }
    setDispatchReceiver(factoryClass.thisReceiverOrFail.copyTo(this))
    // Some compilers swap qualifiers between context parameters and extension receivers when they
    // read IR-registered declarations back from metadata. Regular parameters keep their
    // annotations, so the mirror declares these as regular parameters in the same order.
    for (parameter in parameters) {
      if (parameter.isContextOrExtension()) {
        parameter.kind = IrParameterKind.Regular
      }
    }
    typeSubstitution
      .takeIf { it.isNotEmpty() }
      ?.let {
        this.returnType = IrTypeSubstitutor(it).substitute(returnType)
      }

    regularParameters.forEach {
      // If it has a default value expression, just replace it with a stub. We don't need it to
      // be functional, we just need it to be indicated
      if (it.hasMetroDefault()) {
        it.defaultValue = context.createIrBuilder(symbol).run { irExprBody(stubExpression()) }
      } else {
        it.defaultValue = null
      }
    }
    // The declaration's signature already matches the target callable's signature.
    body = context.createIrBuilder(symbol).run { irExprBodySafe(stubExpression()) }

    // On JVM, mark as @ComptimeOnly so R8 can strip the declaration mirror from runtime jars
    if (context.pluginContext.platform.isJvm()) {
      addAnnotationCompat(
        buildAnnotation(symbol, context.metroSymbols.comptimeOnlyAnnotationConstructor),
      )
    }
  }
  addHiddenFromObjCAnnotation(function)
  if (registerAsMetadataVisible) {
    if (property != null) {
      context.metadataDeclarationRegistrarCompat.registerPropertyAsMetadataVisible(property)
    } else {
      context.metadataDeclarationRegistrarCompat.registerFunctionAsMetadataVisible(function)
    }
  }
  return function
}

/**
 * Copies a factory helper's type parameters onto this function. The [sourceClass]'s type parameters
 * come first, then [functionTypeParameters] from a generic provider function. Returns the copies in
 * that order and a remapper from the source symbols to the copies.
 *
 * Only inline helpers can keep `reified`, so [keepReified] drops it everywhere else.
 */
context(context: IrMetroContext)
private fun IrSimpleFunction.copyFactoryTypeParameters(
  sourceClass: IrClass,
  functionTypeParameters: List<IrTypeParameter>,
  keepReified: Boolean,
): Pair<List<IrTypeParameter>, TypeRemapper> {
  val classTypeParameters = copyTypeParametersFrom(sourceClass)
  val sourceClassType = sourceClass.symbol.typeWithParameters(classTypeParameters)
  if (functionTypeParameters.isEmpty()) {
    return classTypeParameters to sourceClass.deepRemapperFor(sourceClassType)
  }

  val copiedFunctionTypeParameters =
    copyProviderFunctionTypeParameters(
      functionTypeParameters = functionTypeParameters,
      sourceContainerTypeParameters = sourceClass.typeParameters,
      copiedContainerTypeParameters = classTypeParameters,
      keepReified = keepReified,
    )

  val substitutions = buildMap {
    putAll(buildDeepSubstitutionMap(sourceClass, sourceClassType))
    functionTypeParameters.zip(copiedFunctionTypeParameters).forEach { (source, copied) ->
      put(source.symbol, copied.defaultType)
    }
  }

  val allTypeParameters =
    ProviderTypeParameterOrder.join(
      container = classTypeParameters,
      function = copiedFunctionTypeParameters,
    )

  return allTypeParameters to typeRemapperFor(substitutions)
}

/**
 * Appends copies of a generic provider function's type parameters after this declaration's existing
 * ones. Bounds are copied too. References to the container's type parameters in those bounds point
 * at [copiedContainerTypeParameters].
 *
 * A function type parameter can shadow a container type parameter in source. Its copy then gets a
 * numeric suffix, the same way the FIR-generated factory class names it.
 */
@IgnorableReturnValue
internal fun IrTypeParametersContainer.copyProviderFunctionTypeParameters(
  functionTypeParameters: List<IrTypeParameter>,
  sourceContainerTypeParameters: List<IrTypeParameter>,
  copiedContainerTypeParameters: List<IrTypeParameter>,
  keepReified: Boolean,
): List<IrTypeParameter> {
  val copies =
    copyTypeParameters(
      functionTypeParameters,
      parameterMap = sourceContainerTypeParameters.zip(copiedContainerTypeParameters).toMap(),
    )

  val containerNames = sourceContainerTypeParameters.mapTo(mutableSetOf()) { it.name }
  val usedNames = (containerNames + functionTypeParameters.map { it.name }).toMutableSet()

  for (copy in copies) {
    if (!keepReified) {
      copy.isReified = false
    }

    if (copy.name in containerNames) {
      var suffix = 2
      var candidate = Name.identifier("${copy.name.asString()}$suffix")

      while (candidate in usedNames) {
        suffix++
        candidate = Name.identifier("${copy.name.asString()}$suffix")
      }

      copy.name = candidate
      usedNames += candidate
    }
  }

  return copies
}

private fun IrValueParameter.isContextOrExtension(): Boolean =
  kind == IrParameterKind.Context || kind == IrParameterKind.ExtensionReceiver

private fun IrFunction.hasContextOrExtensionParameters(): Boolean = parameters.any {
  it.isContextOrExtension()
}

context(context: IrMetroContext)
private fun IrSimpleFunction.copySignatureAnnotations(
  factoryClass: IrClass,
  target: IrFunction?,
  annotations: MetroAnnotations<IrAnnotation>,
) {
  if (target is IrConstructor) {
    val sourceClass = factoryClass.parentAsClass
    val classMetroAnnotations = sourceClass.metroAnnotations(context.metroSymbols.classIds)
    val scopeAndQualifierAnnotations = buildList {
      classMetroAnnotations.scope?.ir?.let(::add)
      classMetroAnnotations.qualifier?.ir?.let(::add)
    }
    if (scopeAndQualifierAnnotations.isNotEmpty()) {
      addAnnotationsCompat(scopeAndQualifierAnnotations)
    }
    return
  }

  replaceAnnotationsCompat(
    annotations
      .mirrorIrConstructorCalls(symbol)
      .filterNot {
        // Exclude @Provides to avoid reentrant factory generation.
        it.annotationClass.classId in context.metroSymbols.classIds.providesAnnotations
      }
      .map { it.deepCopyWithSymbols() },
  )
  if (target != null) {
    copyMetroContribution(target)
  }
}

context(context: IrMetroContext)
internal fun IrFunction.copyMetroContribution(source: IrFunction) {
  val contribution =
    source.findAnnotations(MetroIds.ClassIds.metroContribution).singleOrNull() ?: return
  addAnnotationCompat(contribution.deepCopyWithSymbols())
}

context(context: IrMetroContext)
internal fun shouldUseCreatorSignatureCarrier(): Boolean {
  val supportsIrGeneratedClasses = context.icCapabilities.irGeneratedClasses
  val annotationsAreReadable = context.icCapabilities.readableAnnotationMetadata
  val annotationChangesInvalidateLookups = context.icCapabilities.annotationArgumentInvalidation
  return supportsIrGeneratedClasses && annotationsAreReadable && annotationChangesInvalidateLookups
}

/** Chooses the helper owner for this compilation. Object factories own their helpers directly. */
context(context: IrMetroContext)
internal fun IrClass.factoryHelperDeclarationContainer(): IrClass {
  return factoryHelperDeclarationContainer(context.options.companionMode)
}

/**
 * Chooses the helper owner that [companionMode] generates for this Metro factory or injector.
 * External classes pass their producer's mode from Metro metadata because it can differ from this
 * compilation's mode. Interop classes have no recorded mode and use
 * [requireStaticIshDeclarationContainer] instead.
 */
internal fun IrClass.factoryHelperDeclarationContainer(companionMode: CompanionMode): IrClass {
  if (isObject) {
    return this
  }
  if (companionMode.usesStaticHelpers) {
    return this
  }
  return companionObject()
    ?: reportCompilerBug("No companion object holds the helpers of $kotlinFqName.")
}

/**
 * Returns the name of a receiverless `inject{Name}` helper on a members injector class.
 *
 * A no-arg `members()` function would get `injectMembers(instance)`. That has the same JVM
 * signature as the injector's `injectMembers()` override, so the helper gets a `_` suffix.
 */
internal fun receiverlessInjectHelperName(helperName: Name, memberParameterCount: Int): Name {
  val matchesOverrideName = helperName == MetroIds.Names.injectMembers
  val takesOnlyInstance = memberParameterCount == 0
  return if (matchesOverrideName && takesOnlyInstance) {
    "${helperName.asString()}_".asName()
  } else {
    helperName
  }
}

/**
 * Adds receiverless functions to [factoryClass] that delegate to its companion helpers. Assisted
 * implementations keep their binary signatures in proto metadata, so they skip metadata
 * registration.
 */
context(context: IrMetroContext)
internal fun generateCompatibilityBridges(
  factoryClass: IrClass,
  functions: List<IrSimpleFunction>? = null,
  registerAsMetadataVisible: Boolean = true,
) {
  if (factoryClass.isObject || !context.options.companionMode.addsStaticHelperBridges) {
    return
  }
  val companion =
    checkNotNull(factoryClass.companionObject()) {
      "Compatibility bridges need a companion object on ${factoryClass.kotlinFqName}"
    }
  val canonicalFunctions =
    functions
      ?: companion.functions
        .filter {
          it.origin == Origins.FactoryCreateFunction ||
            it.origin == Origins.FactoryNewInstanceFunction ||
            it.origin == Origins.MembersInjectorStaticInjectFunction
        }
        .toList()
  for (canonical in canonicalFunctions) {
    // The bridge is the JVM and JS static entry point, so the companion helper can't also be one.
    // IR-generated helpers never get these annotations, but FIR-declared helpers already have them.
    canonical.replaceAnnotationsCompat(
      canonical.annotationsCompat().filter {
        val annotationClassId = it.annotationClass.classId
        annotationClassId != MetroIds.ClassIds.JvmStatic &&
          annotationClassId != MetroIds.ClassIds.JsStatic
      },
    )
    val bridge = canonical.deepCopyWithSymbols(initialParent = factoryClass)
    bridge.origin = Origins.StaticHelperBridgeFunction
    val defaultReceiver = bridge.dispatchReceiverParameter
    bridge.setDispatchReceiver(null)
    if (canonical.origin == Origins.MembersInjectorStaticInjectFunction) {
      // The first regular parameter is the instance.
      val memberParameterCount = bridge.regularParameters.size - 1
      bridge.name = receiverlessInjectHelperName(bridge.name, memberParameterCount)
    }
    factoryClass.declarations.add(bridge)
    context.graphIntrinsics.copiedDefault(canonical, bridge)
    if (defaultReceiver != null) {
      // Copied defaults can read the canonical companion through their former dispatch receiver.
      val defaultBuilder = context.createIrBuilder(bridge.symbol)
      val remapDefaultReceiver =
        object : IrElementTransformerVoid() {
          override fun visitGetValue(expression: IrGetValue): IrExpression {
            return if (expression.symbol == defaultReceiver.symbol) {
              defaultBuilder.irGetObject(companion.symbol)
            } else {
              super.visitGetValue(expression)
            }
          }
        }
      for (parameter in bridge.nonDispatchParameters) {
        parameter.defaultValue?.transformChildren(remapDefaultReceiver, null)
      }
    }

    if (bridge.needsFactoryBody()) {
      bridge.body =
        context.createIrBuilder(bridge.symbol).run {
          irExprBodySafe(
            irInvoke(
              dispatchReceiver = irGetObject(companion.symbol),
              callee = canonical.symbol,
              args = bridge.regularParameters.map { irGet(it) },
              contextArgs =
                bridge.parameters.filter { it.kind == IrParameterKind.Context }.map { irGet(it) },
              typeArgs = bridge.typeParameters.map { it.defaultType },
              typeHint = bridge.returnType,
            ),
          )
        }
    }

    if (
      registerAsMetadataVisible &&
        factoryClass.shouldRegisterGeneratedFactoryMembersAsMetadataVisible()
    ) {
      context.metadataDeclarationRegistrarCompat.registerFunctionAsMetadataVisible(bridge)
    }
  }
}

context(context: IrMetroContext)
private fun IrClass.shouldRegisterGeneratedFactoryMembersAsMetadataVisible(): Boolean {
  return context.options.generateClassesInIr ||
    !parentAsClass.hasAnnotation(MetroIds.ClassIds.irOnlyFactories)
}

/**
 * Adds stub `create()` and named creator functions for cross-module invisible factories. The
 * consumer references the stubs during compilation. The producer's factory supplies the
 * implementation at runtime.
 *
 * The producer's [companionMode] decides where the helpers live. Helpers on the factory class are
 * companion-block members, which have no receiver.
 */
context(context: IrMetroContext)
internal fun generateStubCreatorFunctions(
  factoryClass: IrClass,
  callableName: String,
  returnType: IrType,
  sourceFunction: IrSimpleFunction,
  companionMode: CompanionMode,
) {
  val creatorClass = factoryClass.factoryHelperDeclarationContainer(companionMode)
  val isStaticHelper = !creatorClass.isObject

  val sourceClass = sourceFunction.parentAsClass
  val sourceParameters = sourceFunction.parameters()
  val createParameters =
    sourceParameters.copy(
      regularParameters =
        sourceParameters.regularParameters.dedupeParameters(
          defaultUsesSuspendProvider = sourceFunction.isSuspend,
        ),
    )

  // create() function, parameters are Provider-wrapped
  if (creatorClass.functions.none { it.isFactoryCreate(factoryClass) }) {
    creatorClass
      .addFunction(
        MetroIds.StringNames.CREATE,
        factoryClass.defaultType,
        isStatic = isStaticHelper,
      )
      .apply {
        val (copiedTypeParameters, typeRemapper) =
          copyFactoryTypeParameters(sourceClass, sourceFunction.typeParameters, keepReified = false)
        this.returnType = factoryClass.symbol.typeWithParameters(copiedTypeParameters)
        if (!isStaticHelper) {
          setDispatchReceiver(creatorClass.thisReceiverOrFail.copyTo(this))
        }
        addParameters(
          createParameters.nonDispatchParameters,
          wrapInProvider = true,
          copyQualifiers = true,
          wrapInSuspendProvider = sourceFunction.isSuspend,
          typeRemapper = typeRemapper::remapType,
        )
        addStaticAnnotations(this)
        body = context.createIrBuilder(symbol).run { irExprBodySafe(stubExpression()) }
      }
  }

  // Named function (e.g., "provideImplAsBase")
  // Companion-block helpers can share a name with instance members of the factory class.
  val hasValueHelper =
    creatorClass.functions.any {
      it.isStaticIsh && it.name.asString() == callableName && !it.isFactoryCreate(factoryClass)
    }
  if (!hasValueHelper) {
    creatorClass.addFunction(callableName, returnType, isStatic = isStaticHelper).apply {
      val (_, typeRemapper) =
        copyFactoryTypeParameters(sourceClass, sourceFunction.typeParameters, keepReified = false)
      this.returnType = typeRemapper.remapType(returnType)
      isSuspend = sourceFunction.isSuspend
      if (!isStaticHelper) {
        setDispatchReceiver(creatorClass.thisReceiverOrFail.copyTo(this))
      }
      addParameters(
        sourceParameters.nonDispatchParameters,
        wrapInProvider = false,
        copyQualifiers = true,
        typeRemapper = typeRemapper::remapType,
      )
      addStaticAnnotations(this)
      body = context.createIrBuilder(symbol).run { irExprBodySafe(stubExpression()) }
    }
  }
}

context(context: IrMetroContext)
internal fun IrFunction.addParameters(
  params: List<Parameter>,
  wrapInProvider: Boolean,
  copyQualifiers: Boolean = false,
  copyAssisted: Boolean = false,
  copySourceOffsets: Boolean = false,
  typeRemapper: ((IrType) -> IrType)? = null,
  stubDefaults: Boolean = true,
  /**
   * Wrap non-dispatch-receiver params in `SuspendProvider<…>` instead of `Provider<…>`. Used when
   * generating constructors / `create()` / etc. for a factory that backs a suspend `@Provides`, so
   * the field type can be invoked from the suspend `invoke()` body and so the graph can pass a
   * `SuspendProvider<…>` directly when the dep is itself suspend.
   */
  wrapInSuspendProvider: Boolean = false,
  onParam: (Parameter, IrValueParameter) -> Unit = { _, _ -> },
) {
  for (param in params) {
    val isInstanceParam = param.asValueParameter.kind == IrParameterKind.DispatchReceiver
    val baseType =
      if (wrapInProvider && !isInstanceParam) {
        param.toFactoryProviderKey(wrapInSuspendProvider).toIrType()
      } else {
        param.contextualTypeKey.toIrType()
      }
    addValueParameter(
        name =
          if (isInstanceParam) {
            MetroIds.Names.instance
          } else {
            param.name
          },
        type = typeRemapper?.invoke(baseType) ?: baseType,
        origin =
          if (isInstanceParam) {
            Origins.InstanceParameter
          } else {
            Origins.RegularParameter
          },
      )
      .applyIf(stubDefaults) {
        // Set a stub default value so that metadata registration (which may happen before
        // copyParameterDefaultValues runs) records hasDefaultValue = true for this parameter.
        // The real default expression is set later by copyParameterDefaultValues.
        if (param.hasDefault) {
          defaultValue = context.createIrBuilder(symbol).run { irExprBody(stubExpression()) }
        }
      }
      .apply {
        if (copySourceOffsets) {
          startOffset = param.asValueParameter.startOffset
          endOffset = param.asValueParameter.endOffset
        }
        // Propagate @OptionalBinding if present
        param.asValueParameter
          .annotationsIn(context.metroSymbols.classIds.optionalBindingAnnotations)
          .firstOrNull()
          ?.let { addAnnotationCompat(it.deepCopyWithSymbols()) }
        if (copyAssisted) {
          param.asValueParameter
            .annotationsIn(context.metroSymbols.assistedAnnotations)
            .singleOrNull()
            ?.let { addAnnotationCompat(it.deepCopyWithSymbols()) }
        }
        if (copyQualifiers) {
          param.typeKey.qualifier?.let { addAnnotationCompat(it.ir.deepCopyWithSymbols()) }
        }
      }
      .also { onParam(param, it) }
  }
}
