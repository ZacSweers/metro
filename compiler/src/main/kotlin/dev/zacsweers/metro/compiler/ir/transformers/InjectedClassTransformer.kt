// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.fir.generators.firInjectedConstructor
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.ir.ClassFactory
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrScope
import dev.zacsweers.metro.compiler.ir.MemberInjectClass
import dev.zacsweers.metro.compiler.ir.addBackingFieldTo
import dev.zacsweers.metro.compiler.ir.addHiddenFromObjCAnnotation
import dev.zacsweers.metro.compiler.ir.addMetadataVisibleHiddenCompanionObject
import dev.zacsweers.metro.compiler.ir.allSupertypesSequence
import dev.zacsweers.metro.compiler.ir.assignConstructorParamsToFields
import dev.zacsweers.metro.compiler.ir.buildAnnotation
import dev.zacsweers.metro.compiler.ir.contextParameters
import dev.zacsweers.metro.compiler.ir.copyParameterDefaultValues
import dev.zacsweers.metro.compiler.ir.createAndAddTemporaryVariable
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.deepRemapperFor
import dev.zacsweers.metro.compiler.ir.dispatchReceiverFor
import dev.zacsweers.metro.compiler.ir.finalizeFakeOverride
import dev.zacsweers.metro.compiler.ir.findInjectableConstructor
import dev.zacsweers.metro.compiler.ir.generateDefaultConstructorBody
import dev.zacsweers.metro.compiler.ir.getOrCreateMetadataVisibleHiddenNestedClass
import dev.zacsweers.metro.compiler.ir.graph.expressions.BindingExpressionGenerator.AccessType
import dev.zacsweers.metro.compiler.ir.injectedFunctionOrNull
import dev.zacsweers.metro.compiler.ir.injectedFunctionTarget
import dev.zacsweers.metro.compiler.ir.irExprBodySafe
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.ir.isExternalParent
import dev.zacsweers.metro.compiler.ir.metroAnnotationsOf
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.dedupeParameters
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import dev.zacsweers.metro.compiler.ir.parameters.toFactoryProviderKey
import dev.zacsweers.metro.compiler.ir.parametersAsProviderArguments
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.remapType
import dev.zacsweers.metro.compiler.ir.reportMissingRuntimeCoroutines
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.typeAsProviderArgument
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
import dev.zacsweers.metro.compiler.ir.usesContributionProviderPath
import dev.zacsweers.metro.compiler.proto.SignatureCarrier
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.backend.jvm.ir.getJvmNameFromAnnotation
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.builders.declarations.addConstructor
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetField
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOriginImpl
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.irAttribute
import org.jetbrains.kotlin.ir.overrides.isEffectivelyPrivate
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.types.typeWithParameters
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.companionObject
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.platform.jvm.isJvm

private val serializable = FqName("java.io.Serializable")
private val triggerOrigin = IrDeclarationOriginImpl("METRO_CLINIT", isSynthetic = true)

/** Only Metro's source pass can supply a trigger. Never resolve one by name in a dependency. */
internal var IrConstructor.initializationTrigger: IrSimpleFunction? by
  irAttribute(copyByDefault = false)
  private set

@Inject
@SingleIn(IrScope::class)
internal class InjectedClassTransformer(
  context: IrMetroContext,
  private val externalFactories: ExternalClassFactoryLoader,
  private val membersInjectorTransformer: MembersInjectorTransformer,
) : IrMetroContext by context {

  private val factories = mutableMapOf<IrClass, ClassFactory>()

  private val constructors = mutableListOf<IrConstructor>()

  fun collect(declaration: IrClass) {
    val constructor =
      declaration.findInjectableConstructor(onlyUsePrimaryConstructor = false) ?: return

    // Contribution providers handle construction in both generation modes.
    // @ExposeImplBinding opts out of this skip.
    if (declaration.usesContributionProviderPath(options, metroSymbols.classIds)) {
      return
    }

    constructors += constructor
  }

  fun generate(): Map<IrClass, ClassFactory> {
    for (constructor in constructors) {
      val declaration = constructor.parentAsClass
      val factory = generateFactory(declaration, constructor) ?: continue
      factories[declaration] = factory
    }

    constructors.clear()
    return factories
  }

  fun findFactory(
    declaration: IrClass,
    previouslyFoundConstructor: IrConstructor? = null,
  ): ClassFactory? {
    return if (declaration.isExternalParent) {
      externalFactories.load(declaration, previouslyFoundConstructor, doNotErrorOnMissing = false)
    } else {
      factories[declaration]
    }
  }

  /**
   * Emit one stable method even when this compilation doesn't visit a graph. A later incremental
   * compile can replace the owner while retaining an older local graph.
   */
  private fun IrClass.addInitializationTrigger(parameters: Parameters): IrSimpleFunction? {
    // A downstream subclass can inherit an interface default with the same JVM signature.
    if (modality != Modality.FINAL) {
      return null
    }

    val inputs = parameters.regularParameters
    if (inputs.isEmpty() || isValue) {
      return null
    }

    if (
      inputs.any { it.hasDefault || it.contextualTypeKey.wrappedType !is WrappedType.Canonical }
    ) {
      return null
    }

    val marker = "\$metro"
    fun IrClass.claimsName(): Boolean = declarations.any {
      val declared = it is IrDeclarationWithName && it.name.asString() == marker
      val renamed = it is IrSimpleFunction && it.getJvmNameFromAnnotation() == marker
      declared || renamed
    }

    for (type in allSupertypesSequence(excludeSelf = false)) {
      val owner = type.rawTypeOrNull() ?: return null

      // A public method can change the default serialVersionUID.
      if (owner.kotlinFqName == serializable) {
        return null
      }

      // Binary supertypes can hide JVM methods from IR, including companion bridges.
      if (owner.isExternalParent) {
        return null
      }

      // Java callers can name this subclass when invoking an inherited companion bridge.
      if (owner.claimsName() || owner.companionObject()?.claimsName() == true) {
        return null
      }
    }

    return addFunction(marker, irBuiltIns.unitType, isStatic = true).apply {
      origin = triggerOrigin
      body = createIrBuilder(symbol).irBlockBody {}
    }
  }

  private fun generateFactory(
    declaration: IrClass,
    targetConstructor: IrConstructor,
  ): ClassFactory? {
    // Match the FIR-generated origin before metadata is written.
    val injection = targetConstructor.firInjectedConstructor
    val isAssistedInject =
      if (injection != null) {
        injection.isAssistedInject
      } else {
        val annotations = metroSymbols.classIds.assistedInjectAnnotations
        declaration.isAnnotatedWithAny(annotations) ||
          targetConstructor.isAnnotatedWithAny(annotations)
      }

    val factoryCls =
      declaration.nestedClasses.singleOrNull {
        it.origin == Origins.InjectConstructorFactoryClassDeclaration
      }
        ?: if (options.generateClassesInIr) {
          createInjectConstructorFactoryShell(declaration, isAssistedInject)
        } else {
          reportCompilerBug(
            "No expected FIR-generated factory class found for '${declaration.kotlinFqName}'.",
          )
        }

    /*
    Implement a simple Factory class that takes all injected values as providers

    // Simple
    class Example_Factory(private val valueProvider: Provider<String>) : Factory<Example_Factory>

    // Generic
    class Example_Factory<T>(private val valueProvider: Provider<T>) : Factory<Example_Factory<T>>
    */

    val injectors = membersInjectorTransformer.findAllInjectorsFor(declaration)
    val memberInjectParameters = injectors.flatMap { it.requiredParametersByClass.values.flatten() }

    val constructorParameters = targetConstructor.parameters()

    // Assisted and member injection always use the factory.
    val usesFactory = isAssistedInject || injectors.isNotEmpty()
    val deferAllocation = options.deferJvmAllocation && platform.isJvm()
    if (deferAllocation && !usesFactory) {
      if (!targetConstructor.isEffectivelyPrivate()) {
        targetConstructor.initializationTrigger =
          declaration.addInitializationTrigger(constructorParameters)
      }
    }

    reportMissingRuntimeCoroutinesIfNeeded(
      declaration,
      constructorParameters,
      memberInjectParameters,
    )
    val factoryTargetType = declaration.symbol.typeWithParameters(factoryCls.typeParameters)
    val factoryTypeRemapper = declaration.deepRemapperFor(factoryTargetType)

    if (!isAssistedInject) {
      // Add factory supertype. It won't be visible in metadata, so downstream compilations read
      // the generated signature carrier to get the target type.
      factoryCls.superTypes += metroSymbols.metroFactory.typeWith(factoryTargetType)
    }

    // Cannot call addFakeOverrides because FIR2IR has already done that, so we need to add the
    // invoke override directly later
    val invokeFunction =
      factoryCls
        .addFunction(
          MetroIds.StringNames.INVOKE,
          factoryTargetType,
          isFakeOverride = !isAssistedInject,
        )
        .apply {
          isOperator = true
          if (!isAssistedInject) {
            overriddenSymbols = listOf(metroSymbols.providerInvoke)
          } else {
            // Add assisted params
            for (param in constructorParameters.allParameters.filter { it.isAssisted }) {
              val assistedParamType =
                factoryTypeRemapper.remapType(param.contextualTypeKey.toIrType())
              addValueParameter(param.name, assistedParamType)
            }
          }
        }
    addHiddenFromObjCAnnotation(invokeFunction)
    metadataDeclarationRegistrarCompat.registerFunctionAsMetadataVisible(invokeFunction)

    val allParameters = buildList {
      add(constructorParameters)
      addAll(memberInjectParameters)
    }
      .distinct()
    val allValueParameters = allParameters.flatMap { it.regularParameters }
    val nonAssistedParameters = allValueParameters.filterNot { it.isAssisted }

    // Parameters share a field when they need the same provider type and binding.
    val dedupedParameters = nonAssistedParameters.dedupeParameters()

    // Parameter names distinguish fields with different defaults for the same binding.
    // Other parameters share fields by provider key.
    val nameToField = mutableMapOf<Name, IrField>()
    val providerFieldsByKey = mutableMapOf<IrContextualTypeKey, IrField>()
    val ctor: IrConstructor
    if (factoryCls.isObject) {
      // If it's got no parameters we'll generate it in FIR as an object
      ctor = factoryCls.primaryConstructor!!
    } else {
      // Add constructor
      // Doesn't have to be metadata-visible
      ctor =
        factoryCls
          .addConstructor {
            visibility = DescriptorVisibilities.PRIVATE
            isPrimary = true
          }
          .apply {
            val fieldNameAllocator =
              NameAllocator(preallocateKeywords = false, mode = NameAllocator.Mode.COUNT)
            addParameters(
              params = dedupedParameters,
              wrapInProvider = true,
              stubDefaults = false,
              typeRemapper = { type -> factoryTypeRemapper.remapType(type) },
            ) { parameter, irParam ->
              if (headerMode) {
                return@addParameters
              }

              val fieldName = fieldNameAllocator.newName(irParam.name.asString())
              val field = irParam.addBackingFieldTo(factoryCls, fieldName)
              nameToField[irParam.name] = field
              providerFieldsByKey[parameter.toFactoryProviderKey()] = field
            }
            addHiddenFromObjCAnnotation(this)
            body = generateDefaultConstructorBody()
          }
    }

    val useCreatorSignatureCarrier = shouldUseCreatorSignatureCarrier()
    val newInstanceFunction =
      generateCreators(
        declaration,
        factoryCls,
        ctor.symbol,
        targetConstructor.symbol,
        constructorParameters,
        allParameters,
        isAssistedInject,
        useCreatorSignatureCarrier,
      )

    /*
    Normal provider - override + implement the Provider.value property

    // Simple
    override fun invoke(): Example = newInstance(valueProvider())

    // Generic
    override fun invoke(): Example<T> = newInstance(valueProvider())

    // Provider
    override fun invoke(): Example<T> = newInstance(valueProvider)

    // Lazy
    override fun invoke(): Example<T> = newInstance(DoubleCheck.lazy(valueProvider))

    // Provider<Lazy<T>>
    override fun invoke(): Example<T> = newInstance(ProviderOfLazy.create(valueProvider))
    */
    implementFactoryInvokeOrGetBody(
      invokeFunction,
      factoryCls.thisReceiverOrFail,
      newInstanceFunction,
      constructorParameters,
      injectors,
      nameToField,
      providerFieldsByKey,
      factoryTypeRemapper,
      factoryCls.typeParameters.map { it.defaultType },
    )

    possiblyImplementInvoke(declaration, constructorParameters)

    val signatureCarrier =
      if (useCreatorSignatureCarrier) {
        SignatureCarrier.CREATOR_FUNCTION
      } else {
        SignatureCarrier.MIRROR_FUNCTION
      }
    val signatureFunction =
      if (useCreatorSignatureCarrier) {
        newInstanceFunction
      } else {
        generateMetadataVisibleDeclarationMirror(
          factoryClass = factoryCls,
          target = targetConstructor,
          backingField = null,
          annotations = metroAnnotationsOf(targetConstructor),
        )
      }

    factoryCls.dumpToMetroLog()

    val wrapper =
      ClassFactory.MetroFactory(
        factoryCls,
        signatureFunction.parameters(),
        targetConstructor,
        signatureCarrier,
        options.companionMode,
      )

    return wrapper
  }

  /**
   * Reports the missing optional runtime-coroutines artifact on the injected declaration itself. A
   * factory whose invoke() materializes a `SuspendLazy` needs that artifact at runtime, and without
   * this report a module that compiles only the injected class (no graph) would build a factory
   * that throws at runtime with no compile-time diagnostic.
   */
  private fun reportMissingRuntimeCoroutinesIfNeeded(
    declaration: IrClass,
    constructorParameters: Parameters,
    memberInjectParameters: List<Parameters>,
  ) {
    if (!options.enableSuspendProviders) return
    if (coroutinesRuntimeAvailability.isAvailable) return
    // Function injection carries its params on the injected function, not the synthetic
    // constructor.
    val injectedFunction = declaration.injectedFunctionOrNull()?.owner
    val injectedFunctionParams = injectedFunction?.parameters()?.regularParameters.orEmpty()
    val allParams =
      constructorParameters.allParameters +
        memberInjectParameters.flatMap { it.regularParameters } +
        injectedFunctionParams
    val requestsSuspendLazy = allParams.any {
      it.contextualTypeKey.wrappedType.containsSuspendLazy()
    }
    if (!requestsSuspendLazy) return
    // An injected function's class is generated and has no source to report on.
    val reportedDeclaration = injectedFunction ?: declaration
    reportMissingRuntimeCoroutines(reportedDeclaration, "'${declaration.kotlinFqName}'")
  }

  private fun createInjectConstructorFactoryShell(
    declaration: IrClass,
    isAssistedInject: Boolean,
  ): IrClass {
    return declaration
      .getOrCreateMetadataVisibleHiddenNestedClass(
        name = MetroIds.Names.MetroFactory,
        origin = Origins.InjectConstructorFactoryClassDeclaration,
      )
      .apply {
        if (isAssistedInject) {
          metadataDeclarationRegistrarCompat.addMetadataVisibleAnnotationsToElement(
            this,
            buildAnnotation(symbol, metroSymbols.assistedMarkerConstructor),
          )
        }
        if (!options.companionMode.usesStaticHelpers) {
          addMetadataVisibleHiddenCompanionObject()
        }
      }
  }

  private fun implementFactoryInvokeOrGetBody(
    invokeFunction: IrSimpleFunction,
    thisReceiver: IrValueParameter,
    newInstanceFunction: IrSimpleFunction,
    constructorParameters: Parameters,
    injectors: List<MemberInjectClass>,
    nameToField: Map<Name, IrField>,
    providerFieldsByKey: Map<IrContextualTypeKey, IrField>,
    typeRemapper: TypeRemapper,
    factoryTypeArguments: List<IrType>,
  ) {
    if (invokeFunction.isFakeOverride) {
      invokeFunction.finalizeFakeOverride(thisReceiver)
    }

    if (!invokeFunction.needsFactoryBody()) {
      return
    }

    invokeFunction.body =
      pluginContext.createIrBuilder(invokeFunction.symbol).irBlockBody {
        val constructorParameterNames =
          constructorParameters.regularParameters
            .filterNot { it.isAssisted }
            .associateBy { it.originalName }

        val functionParamsByName =
          invokeFunction.regularParameters.associate { it.name to irGet(it) }

        // Use non-deduped constructor params for newInstance args since
        // newInstance preserves the original constructor signature
        val args =
          constructorParameters.regularParameters.map { targetParam ->
            when (val parameterName = targetParam.originalName) {
              in constructorParameterNames -> {
                val constructorParam = constructorParameterNames.getValue(parameterName)
                val providerKey = constructorParam.toFactoryProviderKey()
                val field =
                  if (constructorParam.hasDefault) {
                    nameToField.getValue(constructorParam.name)
                  } else {
                    providerFieldsByKey.getValue(providerKey)
                  }
                val providerInstance =
                  irGetField(
                    irGet(invokeFunction.dispatchReceiverParameter!!),
                    field,
                  )
                val contextKey = targetParam.contextualTypeKey.remapType(typeRemapper)
                typeAsProviderArgument(
                  contextKey = contextKey,
                  bindingCode = providerInstance,
                  isAssisted = false,
                  isGraphInstance = constructorParam.isGraphInstance,
                  actualAccess = AccessType.of(providerKey),
                )
              }

              in functionParamsByName -> {
                functionParamsByName.getValue(targetParam.originalName)
              }

              else ->
                reportCompilerBug(
                  "Unmatched top level injected function param: $targetParam. Available: ${functionParamsByName.keys}",
                )
            }
          }

        val typeArgs =
          if (newInstanceFunction.typeParameters.isNotEmpty()) {
            factoryTypeArguments
          } else {
            null
          }
        val newInstance =
          irInvoke(
            dispatchReceiver = dispatchReceiverFor(newInstanceFunction),
            callee = newInstanceFunction.symbol,
            typeArgs = typeArgs,
            args = args,
          )

        if (injectors.isNotEmpty()) {
          val instance = createAndAddTemporaryVariable(newInstance)
          addMemberInjection(
            callingFunction = invokeFunction,
            instanceReceiver = instance,
            injectFunctions = injectors.flatMap { it.declaredInjectFunctions.toList() },
          ) { parameters, memberTypeRemapper ->
            parametersAsProviderArguments(
              parameters = parameters,
              receiver = invokeFunction.dispatchReceiverParameter!!,
              providerFieldsByKey = providerFieldsByKey,
              typeRemapper = memberTypeRemapper,
            )
          }

          +irReturn(irGet(instance))
        } else {
          +irReturn(newInstance)
        }
      }
  }

  private fun possiblyImplementInvoke(declaration: IrClass, constructorParameters: Parameters) {
    declaration.injectedFunctionOrNull()?.let { initialTargetCallable ->
      var targetCallable = initialTargetCallable

      val invokeFunction =
        declaration.functions.first { it.origin == Origins.TopLevelInjectFunctionClassFunction }

      // If compose compiler has already run, the looked up function may be the _old_ function
      // and we need to update the reference to the newly transformed one
      val hasComposeCompilerRun =
        options.pluginOrderSet?.let { !it }
          ?: (invokeFunction.regularParameters.lastOrNull()?.name?.asString() == $$"$changed")
      if (hasComposeCompilerRun) {
        val original = targetCallable.owner
        targetCallable =
          original.file.declarations
            .asSequence()
            .filterIsInstance<IrSimpleFunction>()
            .first { function ->
              if (function.name != original.name) {
                return@first false
              }

              val sameSource = original.metadata != null && function.metadata === original.metadata
              sameSource ||
                function.isAnnotatedWithAny(metroSymbols.classIds.topLevelFunctionInjectAnnotations)
            }
            .symbol
        declaration.injectedFunctionTarget = targetCallable
      }

      val sourceParameters = targetCallable.owner.parameters()
      copyParameterDefaultValues(
        providerFunction = null,
        sourceMetroParameters = sourceParameters,
        sourceParameters =
          sourceParameters.nonDispatchParameters
            .filter { it.isAssisted }
            .map { it.asValueParameter },
        targetParameters = invokeFunction.nonDispatchParameters,
        containerParameter = null,
        wrapInProvider = false,
        isTopLevelFunction = true,
      )

      if (!invokeFunction.needsFactoryBody()) {
        return
      }

      // Assign fields
      val constructorFields =
        assignConstructorParamsToFields(
          declaration.primaryConstructor!!,
          declaration,
          namer = memberNamer,
        )
      val constructorParametersToFields =
        constructorFields.entries.withIndex().associate { (index, pair = value) ->
          val [_, field] = pair
          constructorParameters.regularParameters[index] to field
        }

      val functionTypeRemapper = targetCallable.owner.typeRemapperFor(declaration.defaultType)

      invokeFunction.apply {
        val functionReceiver = dispatchReceiverParameter!!
        body =
          pluginContext.createIrBuilder(symbol).run {
            val constructorParameterNames =
              constructorParameters.regularParameters.associateBy { it.originalName }

            val contextParameterNames =
              invokeFunction.contextParameters.associate { it.name to irGet(it) }

            val functionParamsByName =
              invokeFunction.regularParameters.associate { it.name to irGet(it) }

            val contextArgs =
              sourceParameters.contextParameters.map { targetParam ->
                when (val parameterName = targetParam.originalName) {
                  in constructorParameterNames -> {
                    val constructorParam = constructorParameterNames.getValue(parameterName)
                    val providerInstance =
                      irGetField(
                        irGet(functionReceiver),
                        constructorParametersToFields.getValue(constructorParam),
                      )
                    val contextKey = targetParam.contextualTypeKey.remapType(functionTypeRemapper)
                    typeAsProviderArgument(
                      contextKey = contextKey,
                      bindingCode = providerInstance,
                      isAssisted = false,
                      isGraphInstance = constructorParam.isGraphInstance,
                      actualAccess = AccessType.of(constructorParam.contextualTypeKey),
                    )
                  }

                  in functionParamsByName -> {
                    functionParamsByName.getValue(targetParam.originalName)
                  }

                  in contextParameterNames -> {
                    contextParameterNames.getValue(targetParam.originalName)
                  }

                  else -> {
                    error("Unmatched top level injected function param: $targetParam")
                  }
                }
              }

            val args =
              sourceParameters.regularParameters.map { targetParam ->
                when (val parameterName = targetParam.originalName) {
                  in constructorParameterNames -> {
                    val constructorParam = constructorParameterNames.getValue(parameterName)
                    val providerInstance =
                      irGetField(
                        irGet(functionReceiver),
                        constructorParametersToFields.getValue(constructorParam),
                      )
                    val contextKey = targetParam.contextualTypeKey.remapType(functionTypeRemapper)
                    typeAsProviderArgument(
                      contextKey = contextKey,
                      bindingCode = providerInstance,
                      isAssisted = false,
                      isGraphInstance = constructorParam.isGraphInstance,
                      actualAccess = AccessType.of(constructorParam.contextualTypeKey),
                    )
                  }

                  in functionParamsByName -> {
                    functionParamsByName.getValue(targetParam.originalName)
                  }

                  else ->
                    reportCompilerBug("Unmatched top level injected function param: $targetParam")
                }
              }

            val invokeExpression =
              irInvoke(
                callee = targetCallable,
                dispatchReceiver = null,
                extensionReceiver = null,
                typeHint = functionTypeRemapper.remapType(targetCallable.owner.returnType),
                typeArgs =
                  targetCallable.owner.typeParameters.map {
                    functionTypeRemapper.remapType(it.defaultType)
                  },
                contextArgs = contextArgs,
                args = args,
              )

            irExprBodySafe(invokeExpression)
          }
      }

      declaration.dumpToMetroLog()
    }
  }

  private fun generateCreators(
    targetClass: IrClass,
    factoryCls: IrClass,
    factoryConstructor: IrConstructorSymbol,
    targetConstructor: IrConstructorSymbol,
    constructorParameters: Parameters,
    allParameters: List<Parameters>,
    isAssistedInject: Boolean,
    useCreatorSignatureCarrier: Boolean,
  ): IrSimpleFunction {
    val classToGenerateCreatorsIn = factoryCls.factoryHelperDeclarationContainer()

    val mergedParameters = allParameters.reduce { current, next ->
      current.mergeValueParametersWithUntyped(next)
    }

    // Deduplicate to match the factory constructor.
    val dedupedMerged =
      mergedParameters.copy(
        regularParameters = mergedParameters.regularParameters.dedupeParameters(),
      )

    // Generate create()
    generateStaticCreateFunction(
      objectClassToGenerateIn = classToGenerateCreatorsIn,
      factoryClass = factoryCls,
      sourceTypeParameters = targetClass,
      returnTypeProvider = { typeParams -> factoryCls.symbol.typeWithParameters(typeParams) },
      targetConstructor = factoryConstructor,
      parameters = dedupedMerged,
      isAssistedInject = isAssistedInject,
      sourceFunction = null,
    )

    // newInstance() preserves the original constructor signature (no deduplication)
    // so that each parameter gets its own distinct value from the provider.
    val newInstanceFunction =
      generateStaticNewInstanceFunction(
        parentClass = classToGenerateCreatorsIn,
        factoryClass = if (useCreatorSignatureCarrier) factoryCls else classToGenerateCreatorsIn,
        sourceTypeParameters = targetClass,
        returnTypeProvider = { typeParams -> targetClass.symbol.typeWithParameters(typeParams) },
        sourceMetroParameters = constructorParameters,
        sourceParameters = constructorParameters.regularParameters.map { it.asValueParameter },
        signatureAnnotations =
          metroAnnotationsOf(targetConstructor.owner).takeIf { useCreatorSignatureCarrier },
        targetFunction = targetConstructor.owner.takeIf { useCreatorSignatureCarrier },
      ) { function ->
        irCallConstructor(
            callee = targetConstructor,
            typeArguments = function.typeParameters.map { it.defaultType },
          )
          .apply {
            type = function.returnType
            val functionParameters = function.nonDispatchParameters
            for ((i = index, param = value) in constructorParameters.allParameters.withIndex()) {
              arguments[param.asValueParameter.indexInParameters] = irGet(functionParameters[i])
            }
          }
      }
    generateCompatibilityBridges(factoryCls)
    return newInstanceFunction
  }
}
