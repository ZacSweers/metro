// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnosticId
import dev.zacsweers.metro.compiler.fir.generators.firInjectedConstructor
import dev.zacsweers.metro.compiler.generatedClass
import dev.zacsweers.metro.compiler.ir.ClassFactory
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrScope
import dev.zacsweers.metro.compiler.ir.MemberInjectClass
import dev.zacsweers.metro.compiler.ir.addBackingFieldTo
import dev.zacsweers.metro.compiler.ir.addHiddenFromObjCAnnotation
import dev.zacsweers.metro.compiler.ir.addMetadataVisibleHiddenCompanionObject
import dev.zacsweers.metro.compiler.ir.assignConstructorParamsToFields
import dev.zacsweers.metro.compiler.ir.buildAnnotation
import dev.zacsweers.metro.compiler.ir.checkSignatureCarrierParamMismatches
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
import dev.zacsweers.metro.compiler.ir.lookupClass
import dev.zacsweers.metro.compiler.ir.metroAnnotationsOf
import dev.zacsweers.metro.compiler.ir.metroMetadata
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.dedupeParameters
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import dev.zacsweers.metro.compiler.ir.parameters.toFactoryProviderKey
import dev.zacsweers.metro.compiler.ir.parametersAsProviderArguments
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.remapType
import dev.zacsweers.metro.compiler.ir.reportCompat
import dev.zacsweers.metro.compiler.ir.reportMissingRuntimeCoroutines
import dev.zacsweers.metro.compiler.ir.requireDeclarationMirrorFunction
import dev.zacsweers.metro.compiler.ir.requireSimpleFunction
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.toCompanionMode
import dev.zacsweers.metro.compiler.ir.typeAsProviderArgument
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
import dev.zacsweers.metro.compiler.ir.usesContributionProviderPath
import dev.zacsweers.metro.compiler.proto.SignatureCarrier
import dev.zacsweers.metro.compiler.reportCompilerBug
import java.util.Optional
import kotlin.jvm.optionals.getOrNull
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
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
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.types.typeWithParameters
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

@Inject
@SingleIn(IrScope::class)
@ContributesIntoSet(IrScope::class, binding<Lockable>())
internal class InjectedClassTransformer(
  context: IrMetroContext,
  private val membersInjectorTransformer: MembersInjectorTransformer,
) : IrMetroContext by context, Lockable by Lockable() {

  private val generatedFactories = mutableMapOf<ClassId, Optional<ClassFactory>>()

  fun visitClass(declaration: IrClass): Boolean {
    val injectableConstructor =
      declaration.findInjectableConstructor(onlyUsePrimaryConstructor = false) ?: return false

    // Contribution providers handle construction in both class generation modes.
    // @ExposeImplBinding opts out of this skip.
    if (declaration.usesContributionProviderPath(options, metroSymbols.classIds)) {
      // Cache absence so later binding lookups remain valid after the transformers lock.
      generatedFactories[declaration.classIdOrFail] = Optional.empty()

      // Constructor-injected classes rely on this transformer to publish member-injector metadata.
      val memberInjections = membersInjectorTransformer.getOrGenerateInjector(declaration)
      if (memberInjections != null) {
        declaration.writeInjectedClassMetadata(
          classFactory = null,
          memberInjectClass = memberInjections,
        )
      }
      return false
    }

    val _ = getOrGenerateFactory(declaration, injectableConstructor, doNotErrorOnMissing = false)
    return true
  }

  @IgnorableReturnValue
  fun getOrGenerateFactory(
    declaration: IrClass,
    previouslyFoundConstructor: IrConstructor?,
    doNotErrorOnMissing: Boolean,
  ): ClassFactory? {
    val injectedClassId: ClassId = declaration.classIdOrFail
    generatedFactories[injectedClassId]?.let { cached ->
      return cached.getOrNull()
    }

    val isExternal = declaration.isExternalParent

    fun targetConstructor(): IrConstructor? {
      return previouslyFoundConstructor
        ?: declaration.findInjectableConstructor(onlyUsePrimaryConstructor = false)
    }

    if (isExternal) {
      // For external: read class name from metadata and match by name
      val metadata = declaration.metroMetadata?.injected_class

      fun reportAndReturn(): ClassFactory? {
        val message = buildString {
          append("[${MetroDiagnosticId.UNPROCESSED_UPSTREAM_DECLARATION.fullId}] ")
          append("Cannot use injected declaration `${declaration.kotlinFqName}` because ")
          appendLine("the upstream declaration was not processed by Metro.")
          appendLine()
          append("Run Metro's compiler for the upstream module")
          if (options.enableDaggerRuntimeInterop) {
            append(
              ". If Dagger owns that upstream declaration instead, run Dagger's compiler there",
            )
          }
          appendLine(".")
        }
        reportCompat(declaration, metroDiagnostics.UNPROCESSED_UPSTREAM_DECLARATION, message)
        return null
      }

      return when {
        metadata != null && metadata.factory_class_name != null -> {
          val factoryClassName = metadata.factory_class_name.asName()
          val factoryCls =
            declaration.nestedClasses.singleOrNull { it.name == factoryClassName }
              ?: reportCompilerBug(
                "Expected nested class '$factoryClassName' not found in '${declaration.kotlinFqName}'.",
              )
          val producerCompanionMode = metadata.companion_mode.toCompanionMode()
          val helperOwner = factoryCls.factoryHelperDeclarationContainer(producerCompanionMode)
          val signatureCarrier = metadata.signature_carrier
          val signatureFunction =
            when (signatureCarrier) {
              SignatureCarrier.MIRROR_FUNCTION -> factoryCls.requireDeclarationMirrorFunction()
              SignatureCarrier.CREATOR_FUNCTION ->
                helperOwner.requireSimpleFunction(MetroIds.StringNames.NEW_INSTANCE).owner
            }
          val parameters = signatureFunction.parameters()

          // Look up the injectable constructor for direct invocation optimization
          val externalTargetConstructor = targetConstructor()

          // Validate and optionally patch parameter types due to
          // https://github.com/ZacSweers/metro/issues/1556
          val hadUnpatchedMismatch =
            checkSignatureCarrierParamMismatches(
              factoryClass = factoryCls,
              helperOwner = helperOwner,
              newInstanceFunctionName = MetroIds.StringNames.NEW_INSTANCE,
              signatureFunction = signatureFunction,
              signatureParams = { parameters.nonDispatchParameters.filterNot { it.isAssisted } },
              reportingFunction = externalTargetConstructor,
              primaryConstructorParamOffset = 0,
            ) {
              it.parameters().allParameters
            }

          if (hadUnpatchedMismatch) {
            return null
          }

          val wrapper =
            ClassFactory.MetroFactory(
              factoryCls,
              parameters,
              externalTargetConstructor,
              signatureCarrier,
              producerCompanionMode,
            )
          // If it's from another module, we're done!
          generatedFactories[injectedClassId] = Optional.of(wrapper)
          wrapper
        }

        options.enableDaggerRuntimeInterop -> {
          val targetConstructor =
            targetConstructor()
              // Not injectable if we reach here
              // TODO is it an error if we ever hit this?
              ?: return null
          // Look up where dagger would generate one
          val daggerFactoryClassId = injectedClassId.generatedClass("_Factory")
          val daggerFactoryClass = declaration.lookupClass(daggerFactoryClassId)?.owner
          if (daggerFactoryClass != null) {
            val wrapper =
              ClassFactory.DaggerFactory(
                metroContext,
                daggerFactoryClass,
                targetConstructor,
                targetConstructor.parameters(),
              )
            generatedFactories[injectedClassId] = Optional.of(wrapper)
            wrapper
          } else {
            reportAndReturn()
          }
        }

        doNotErrorOnMissing -> {
          // Store an empty here because it's absent
          generatedFactories[injectedClassId] = Optional.empty()
          null
        }

        else -> {
          reportAndReturn()
        }
      }
    }

    // For in-compilation: match by FIR-generated origin (metadata not written yet)
    val targetConstructor =
      targetConstructor()
        // Not injectable if we reach here
        ?: return null

    checkNotLocked()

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

    val injectors = membersInjectorTransformer.getOrGenerateAllInjectorsFor(declaration)
    val memberInjectParameters = injectors.flatMap { it.requiredParametersByClass.values.flatten() }

    val constructorParameters = targetConstructor.parameters()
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

    // Write metadata to indicate Metro generated this factory
    cacheFactoryInMetadata(declaration, wrapper)

    generatedFactories[injectedClassId] = Optional.of(wrapper)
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

  private fun cacheFactoryInMetadata(declaration: IrClass, classFactory: ClassFactory) {
    if (classFactory.factoryClass.isExternalParent) {
      return
    }

    val memberInjections = membersInjectorTransformer.getOrGenerateInjector(declaration)

    // Store the metadata for this class
    declaration.writeInjectedClassMetadata(classFactory, memberInjections)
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

      // Assign fields
      val constructorFields =
        assignConstructorParamsToFields(
          declaration.primaryConstructor!!,
          declaration,
          namer = memberNamer,
        )
      val constructorParametersToFields =
        constructorFields.entries.withIndex().associate { (index, pair) ->
          val (_, field) = pair
          constructorParameters.regularParameters[index] to field
        }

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
      val functionTypeRemapper = targetCallable.owner.typeRemapperFor(declaration.defaultType)

      invokeFunction.apply {
        val functionReceiver = dispatchReceiverParameter!!
        body =
          pluginContext.createIrBuilder(symbol).run {
            if (invokeFunction.origin == Origins.TopLevelInjectFunctionClassFunction) {
              // If this is a top-level function, we need to patch up the parameters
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
            }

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
            for ((i, param) in constructorParameters.allParameters.withIndex()) {
              arguments[param.asValueParameter.indexInParameters] = irGet(functionParameters[i])
            }
          }
      }
    generateCompatibilityBridges(factoryCls)
    return newInstanceFunction
  }
}
