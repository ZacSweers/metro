// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import dev.zacsweers.metro.compiler.CompanionMode
import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.exitProcessing
import dev.zacsweers.metro.compiler.expectAs
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.ir.BindingContainer
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrCallableMetadata
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrInlinedProvider
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrScope
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MemberNamer
import dev.zacsweers.metro.compiler.ir.MetroSimpleFunction
import dev.zacsweers.metro.compiler.ir.NOOP_TYPE_REMAPPER
import dev.zacsweers.metro.compiler.ir.ProviderFactory
import dev.zacsweers.metro.compiler.ir.ProviderTypeParameterOrder
import dev.zacsweers.metro.compiler.ir.addAnnotationCompat
import dev.zacsweers.metro.compiler.ir.addBackingFieldTo
import dev.zacsweers.metro.compiler.ir.addDefaultConstructor
import dev.zacsweers.metro.compiler.ir.addHiddenFromObjCAnnotation
import dev.zacsweers.metro.compiler.ir.allocateName
import dev.zacsweers.metro.compiler.ir.annotationClass
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.buildAnnotation
import dev.zacsweers.metro.compiler.ir.copyTo
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.createMetroMetadata
import dev.zacsweers.metro.compiler.ir.deepCopyWithSymbols
import dev.zacsweers.metro.compiler.ir.dispatchReceiverFor
import dev.zacsweers.metro.compiler.ir.finalizeFakeOverride
import dev.zacsweers.metro.compiler.ir.generateDefaultConstructorBody
import dev.zacsweers.metro.compiler.ir.implements
import dev.zacsweers.metro.compiler.ir.includedClasses
import dev.zacsweers.metro.compiler.ir.irCallableMetadata
import dev.zacsweers.metro.compiler.ir.irExprBodySafe
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.ir.isCompanionBlockMember
import dev.zacsweers.metro.compiler.ir.isCompanionObject
import dev.zacsweers.metro.compiler.ir.metroAnnotationsOf
import dev.zacsweers.metro.compiler.ir.metroDumpKotlinLike
import dev.zacsweers.metro.compiler.ir.metroFunctionOf
import dev.zacsweers.metro.compiler.ir.metroMetadata
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.dedupeParameters
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import dev.zacsweers.metro.compiler.ir.parameters.toConstructorParameter
import dev.zacsweers.metro.compiler.ir.parameters.toFactoryProviderKey
import dev.zacsweers.metro.compiler.ir.parametersAsProviderArguments
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.reportMissingRuntimeCoroutines
import dev.zacsweers.metro.compiler.ir.setDispatchReceiver
import dev.zacsweers.metro.compiler.ir.stubExpression
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.toProto
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
import dev.zacsweers.metro.compiler.ir.writeDiagnostic
import dev.zacsweers.metro.compiler.isPlatformType
import dev.zacsweers.metro.compiler.mapNotNullToSet
import dev.zacsweers.metro.compiler.proto.SignatureCarrier
import dev.zacsweers.metro.compiler.providerFactoryClassId
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import java.util.Optional
import kotlin.jvm.optionals.getOrNull
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.builders.declarations.addConstructor
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.builders.irBoolean
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetField
import org.jetbrains.kotlin.ir.builders.irInt
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrTypeAlias
import org.jetbrains.kotlin.ir.declarations.IrTypeParameter
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.symbols.IrFunctionSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.types.typeWithParameters
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.callableId
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.copyTypeParametersFrom
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.isFakeOverride
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.isPropertyAccessor
import org.jetbrains.kotlin.ir.util.isStatic
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.ir.util.packageFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.remapTypes
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.platform.jvm.isJvm

@Inject
@SingleIn(IrScope::class)
@ContributesIntoSet(IrScope::class, binding<Lockable>())
internal class BindingContainerTransformer(
  context: IrMetroContext,
  private val bindsMirrorClassTransformer: BindsMirrorClassTransformer,
  traceScope: TraceScope,
) : IrMetroContext by context, TraceScope by traceScope, Lockable by Lockable() {

  private val references = mutableMapOf<CallableId, CallableReference>()
  private val generatedFactories = mutableMapOf<CallableId, ProviderFactory>()

  /**
   * A cache of binding container fqnames to a [BindingContainer] representation of them. If the key
   * is present but the value is an empty optional, it means this is just not a binding container.
   */
  private val cache = mutableMapOf<FqName, Optional<BindingContainer>>()

  @IgnorableReturnValue
  fun findContainer(declaration: IrClass): BindingContainer? {
    val declarationFqName = declaration.kotlinFqName
    cache[declarationFqName]?.let {
      return it.getOrNull()
    }

    // Platform types (java.*, kotlin.*, android.*, etc.) can never be binding containers.
    // Short-circuit before we start iterating declarations / computing binds mirrors / etc.
    // This matters in callers that walk class hierarchies or module declarations, where
    // platform classes show up repeatedly and each first-touch would otherwise do real work.
    if (declaration.classId?.isPlatformType() == true) {
      cache.putIfAbsent(declarationFqName, Optional.empty())
      return null
    }

    if (declaration.name == MetroIds.Names.BindsMirrorClass) {
      cache.putIfAbsent(declarationFqName, Optional.empty())
      return null
    }

    val providerFactories = mutableMapOf<CallableId, ProviderFactory>()

    val graphAnnotation =
      declaration.annotationsIn(metroSymbols.classIds.graphLikeAnnotations).firstOrNull()
    val isContributedGraph =
      (graphAnnotation?.annotationClass?.classId in
        metroSymbols.classIds.graphExtensionAnnotations) &&
        declaration.isAnnotatedWithAny(metroSymbols.classIds.contributesToAnnotations)
    val isGraph = graphAnnotation != null

    trace("Iterate declarations") {
      // Only index nested factories when this container declares a provider.
      val factoryClasses by irLazy { declaration.indexProviderFactoryClasses() }
      declaration.declarations
        .toList() // Defensive copy as we may add to this list if we generate provider factories
        .asSequence()
        // Skip (fake) overrides, we care only about the original declaration because those have
        // default values
        .filterNot { it.isFakeOverride }
        .filterNot { it is IrConstructor || it is IrTypeAlias }
        .forEach { nestedDeclaration ->
          when (nestedDeclaration) {
            is IrProperty -> {
              val getter = nestedDeclaration.getter ?: return@forEach
              val metroFunction =
                trace("metroFunctionOf property ${nestedDeclaration.name}") {
                  metroFunctionOf(getter)
                }
              if (metroFunction.annotations.isProvides) {
                providerFactories[nestedDeclaration.callableId] =
                  trace("visitProperty ${nestedDeclaration.name}") {
                    visitProperty(nestedDeclaration, metroFunction, factoryClasses)
                  }
              }
            }
            is IrSimpleFunction -> {
              val metroFunction =
                trace("metroFunctionOf function ${nestedDeclaration.name}") {
                  metroFunctionOf(nestedDeclaration)
                }
              if (metroFunction.annotations.isProvides) {
                providerFactories[nestedDeclaration.callableId] =
                  trace("visitFunction ${nestedDeclaration.name}") {
                    visitFunction(nestedDeclaration, metroFunction, factoryClasses)
                  }
              }
            }
            is IrClass if
              (nestedDeclaration.isCompanionObject &&
                !(isGraph && nestedDeclaration.implements(declaration.classIdOrFail)))
             -> {
              // Include companion object refs
              trace("Companion recursion ${nestedDeclaration.name}") {
                findContainer(nestedDeclaration)?.providerFactories?.let {
                  providerFactories.putAll(it.values.associateBy { it.callableId })
                }
              }
            }
          }
        }
    }

    val bindingContainerAnnotation =
      declaration.annotationsIn(metroSymbols.classIds.bindingContainerAnnotations).singleOrNull()
    val includes =
      bindingContainerAnnotation?.includedClasses()?.mapNotNullToSet {
        it.classType.rawTypeOrNull()?.classIdOrFail
      }

    val bindsMirror =
      trace("Compute binds mirror") {
        bindsMirrorClassTransformer.getOrComputeBindsMirror(declaration)
      }

    val container =
      BindingContainer(
        isGraph = isGraph,
        canBeManaged =
          bindingContainerAnnotation != null &&
            declaration.isManageableBindingContainerClass(requireFinal = true),
        ir = declaration,
        includes = includes.orEmpty(),
        providerFactories = providerFactories,
        bindsMirror = bindsMirror,
      )

    // If it's got providers but _not_ a @DependencyGraph, generate factory information onto this
    // class's metadata. This allows consumers in downstream compilations to know if there are
    // providers to consume here even if they are private.
    // We always generate metadata for binding containers because they can be included in graphs
    // without inheritance
    val shouldGenerateMetadata =
      bindingContainerAnnotation != null || isContributedGraph || !container.isEmpty()
    val injectedClassMetadata = declaration.pendingInjectedClassMetadata
    val shouldRegisterMetadata = shouldGenerateMetadata || injectedClassMetadata != null

    if (shouldRegisterMetadata) {
      trace("Generate metadata") {
        checkNotLocked()
        val metroMetadata =
          createMetroMetadata(
            dependency_graph =
              if (shouldGenerateMetadata) {
                container.toProto(
                  generateClassesInIr = options.generateClassesInIr,
                  companionMode = options.companionMode,
                )
              } else {
                null
              },
            injected_class = injectedClassMetadata,
          )
        declaration.metroMetadata = metroMetadata
      }
    }

    return if (container.isEmpty() && bindingContainerAnnotation == null) {
      cache.putIfAbsent(declarationFqName, Optional.empty())
      null
    } else {
      // putIfAbsent keeps an entry that is already stored for this name.
      val existing = cache.putIfAbsent(declarationFqName, Optional.of(container))
      generatedFactories.putAll(providerFactories)
      existing?.getOrNull() ?: container
    }
  }

  private fun IrClass.indexProviderFactoryClasses(): MutableMap<ClassId, IrClass?> {
    val factories = HashMap<ClassId, IrClass?>()
    for (factory in nestedClasses) {
      if (factory.origin != Origins.ProviderFactoryClassDeclaration) {
        continue
      }

      // A duplicate ID is ambiguous, just like a missing factory.
      val id = factory.classIdOrFail
      factories[id] =
        if (id in factories) {
          null
        } else {
          factory
        }
    }

    return factories
  }

  private fun visitProperty(
    declaration: IrProperty,
    metroFunction: MetroSimpleFunction,
    factoryClasses: MutableMap<ClassId, IrClass?>,
  ): ProviderFactory {
    val reference =
      trace("getOrPutCallableReference") {
        getOrPutCallableReference(declaration, metroFunction.annotations)
      }
    return trace("getOrLookupProviderFactory") {
      getOrLookupProviderFactory(reference, metroFunction.ir, factoryClasses)
    }
  }

  private fun visitFunction(
    declaration: IrSimpleFunction,
    metroFunction: MetroSimpleFunction,
    factoryClasses: MutableMap<ClassId, IrClass?>,
  ): ProviderFactory {
    val reference =
      trace("getOrPutCallableReference") {
        getOrPutCallableReference(declaration, declaration.parentAsClass, metroFunction.annotations)
      }
    return trace("getOrLookupProviderFactory") {
      getOrLookupProviderFactory(reference, metroFunction.ir, factoryClasses)
    }
  }

  private fun getOrLookupProviderFactory(
    reference: CallableReference,
    annotationOwner: IrSimpleFunction,
    factoryClasses: MutableMap<ClassId, IrClass?>,
  ): ProviderFactory {
    generatedFactories[reference.callableId]?.let {
      return it
    }

    checkNotLocked()

    reportMissingRuntimeCoroutinesIfNeeded(reference)

    val generatedClassId = reference.generatedClassId

    val factoryCls =
      trace("Find factory class") {
        val existing = factoryClasses[generatedClassId]
        if (existing != null) {
          return@trace existing
        }

        val parentClass = reference.parent.owner
        if (!parentClass.shouldGenerateProviderFactoryInIr()) {
          reportCompilerBug(
            "No expected factory class generated for ${reference.callableId}. Report this bug with a repro case at https://github.com/zacsweers/metro/issues/new",
          )
        }

        val generated = createContributionProviderFactory(parentClass, generatedClassId, reference)
        factoryClasses[generatedClassId] = generated
        generated
      }

    val factoryTypeRemapper =
      reference.providerTypeRemapper(factoryCls.typeParameters.map { it.defaultType })
    val factoryTargetType = factoryTypeRemapper.remapType(reference.typeKey.type)

    val factorySuperTypeSymbol =
      if (reference.isSuspend) metroSymbols.metroSuspendFactory else metroSymbols.metroFactory
    val invokeOverriddenSymbol =
      if (reference.isSuspend) metroSymbols.suspendProviderInvoke else metroSymbols.providerInvoke
    val invokeFunction =
      trace("Add factory supertype + invoke shell") {
        // Add factory supertype. It won't be visible in metadata, so downstream compilations read
        // the generated signature carrier to get the target type.
        factoryCls.superTypes += factorySuperTypeSymbol.typeWith(factoryTargetType)
        // Cannot call addFakeOverrides because FIR2IR has already done that, so we need to add
        // the invoke override directly later
        factoryCls
          .addFunction(
            MetroIds.StringNames.INVOKE,
            factoryTargetType,
            isFakeOverride = true,
            isSuspend = reference.isSuspend,
          )
          .apply {
            overriddenSymbols = listOf(invokeOverriddenSymbol)
            isOperator = true
          }
          .also {
            addHiddenFromObjCAnnotation(it)
            if (
              options.generateClassesInIr ||
                !reference.parent.owner.hasAnnotation(MetroIds.ClassIds.irOnlyFactories)
            ) {
              metadataDeclarationRegistrarCompat.registerFunctionAsMetadataVisible(it)
            }
          }
      }

    val sourceParameters =
      trace("Copy source parameters") {
        reference.parameters.copy(
          dispatchReceiverParameter = null,
          regularParameters =
            buildList {
              reference.parameters.dispatchReceiverParameter?.let {
                add(
                  it.copy(
                    kind = IrParameterKind.Regular,
                    ir =
                      it.asValueParameter.deepCopyWithSymbols(reference.parameters.ir).apply {
                        this.name = MetroIds.Names.instance
                        this.origin = Origins.InstanceParameter
                      },
                  ),
                )
              }
              addAll(reference.parameters.regularParameters)
            },
        )
      }

    // De-duped source params used by the constructor and create() function
    val defaultUsesSuspendProvider = reference.isSuspend
    val dedupedSourceParameters =
      trace("Dedupe parameters") {
        sourceParameters.copy(
          regularParameters =
            sourceParameters.regularParameters.dedupeParameters(
              defaultUsesSuspendProvider = defaultUsesSuspendProvider,
            ),
        )
      }

    // Use parameter name as the primary field key to correctly handle multiple parameters
    // with the same type key (e.g., two String params with different defaults).
    // The contextual-key map is kept as a fallback for dedup cases.
    val nameToField = mutableMapOf<Name, IrField>()
    val providerFieldsByKey = mutableMapOf<IrContextualTypeKey, IrField>()
    val ctor: IrConstructor
    if (factoryCls.isObject) {
      // If it's got no parameters we'll generate it in FIR as an object
      ctor = factoryCls.primaryConstructor!!
    } else {
      ctor =
        factoryCls.primaryConstructor
          ?: factoryCls.addConstructor {
            visibility = DescriptorVisibilities.PRIVATE
            isPrimary = true
          }

      trace("Build factory constructor") {
        ctor.apply {
          val fieldNameAllocator = NameAllocator(mode = NameAllocator.Mode.COUNT)
          addParameters(
            params = dedupedSourceParameters.allParameters,
            wrapInProvider = true,
            stubDefaults = false,
            typeRemapper = { type -> factoryTypeRemapper.remapType(type) },
            wrapInSuspendProvider = reference.isSuspend,
          ) { parameter, irParam ->
            val fieldName =
              fieldNameAllocator.allocateName(memberNamer, MemberNamer.Kind.PROVIDER) {
                irParam.name.asString()
              }
            val field = irParam.addBackingFieldTo(factoryCls, fieldName)
            nameToField[irParam.name] = field
            providerFieldsByKey[parameter.toFactoryProviderKey(defaultUsesSuspendProvider)] = field
          }
          addHiddenFromObjCAnnotation(this)
          body = generateDefaultConstructorBody()
        }
      }
    }

    val inlinedValue = reference.inlinedValueIfEnabled()
    val useCreatorSignatureCarrier = shouldUseCreatorSignatureCarrier()
    val bytecodeFunction =
      trace("Implement creator bodies") {
        implementCreatorBodies(
          factoryCls,
          ctor.symbol,
          reference,
          dedupedSourceParameters,
          useCreatorSignatureCarrier,
        )
      }

    // Implement invoke()
    // TODO DRY this up with the constructor injection override
    trace("Implement invoke") {
      invokeFunction.finalizeFakeOverride(factoryCls.thisReceiverOrFail)

      // The factory's own type parameters can't be reified, so it can't call a reified helper.
      val callsReifiedHelper = bytecodeFunction.typeParameters.any { it.isReified }
      invokeFunction.body =
        pluginContext.createIrBuilder(invokeFunction.symbol).run {
          if (callsReifiedHelper) {
            return@run irExprBodySafe(
              stubExpression("Reified providers are called directly and never through a factory."),
            )
          }

          irExprBodySafe(
            irInvoke(
              dispatchReceiver = dispatchReceiverFor(bytecodeFunction),
              callee = bytecodeFunction.symbol,
              typeHint = invokeFunction.returnType,
              typeArgs = factoryCls.typeParameters.map { it.defaultType },
              args =
                parametersAsProviderArguments(
                  // The helper takes the dispatch receiver before context and extension arguments.
                  parameters = reference.parameters,
                  receiver = invokeFunction.dispatchReceiverParameter!!,
                  providerFieldsByKey = providerFieldsByKey,
                  nameToField = nameToField,
                  defaultUsesSuspendProvider = defaultUsesSuspendProvider,
                  typeRemapper = factoryTypeRemapper,
                ),
            ),
          )
        }
    }

    val sourceFunction = reference.callee?.owner as? IrSimpleFunction
    val backingField = reference.backingField
    val signatureCarrier =
      if (useCreatorSignatureCarrier) {
        SignatureCarrier.CREATOR_FUNCTION
      } else {
        SignatureCarrier.MIRROR_FUNCTION
      }
    val signatureFunction =
      if (useCreatorSignatureCarrier) {
        bytecodeFunction
      } else {
        trace("Generate declaration mirror") {
          generateMetadataVisibleDeclarationMirror(
            factoryClass = factoryCls,
            target = sourceFunction,
            backingField = backingField,
            annotations = reference.annotations,
            registerAsMetadataVisible =
              options.generateClassesInIr ||
                !reference.parent.owner.hasAnnotation(MetroIds.ClassIds.irOnlyFactories),
          )
        }
      }

    // For in-compilation, use direct reference to source function to avoid round-tripping
    // through @CallableMetadata annotation
    val callableMetadata =
      trace("Build callable metadata") {
        if (sourceFunction != null) {
          IrCallableMetadata.forInCompilation(
            sourceFunction = sourceFunction,
            signatureFunction = signatureFunction,
            annotations = reference.annotations,
            isPropertyAccessor = reference.isPropertyAccessor,
            // Both signature carriers refer to the same generated helper.
            newInstanceName = bytecodeFunction.name,
          )
        } else if (backingField != null) {
          if (useCreatorSignatureCarrier) {
            factoryCls.irCallableMetadata(
              signatureFunction,
              reference.annotations,
              isInterop = false,
              signatureCarrier = signatureCarrier,
            )
          } else {
            val copiedSourceFunction =
              signatureFunction.deepCopyWithSymbols().apply {
                name = reference.callableId.callableName
                if (reference.isStatic) {
                  setDispatchReceiver(null)
                } else {
                  setDispatchReceiver(reference.parent.owner.thisReceiverOrFail.copyTo(this))
                }
                parent = reference.parent.owner
                correspondingPropertySymbol = backingField.correspondingPropertySymbol
              }
            IrCallableMetadata(
              callableId = reference.callableId,
              signatureCallableId = signatureFunction.callableId,
              annotations = reference.annotations,
              isPropertyAccessor = reference.isPropertyAccessor,
              newInstanceName = reference.name,
              isCompanionBlockMember = reference.isCompanionBlockMember,
              function = copiedSourceFunction,
              signatureFunction = signatureFunction,
              // Fields can't declare type parameters.
              functionTypeParameters = emptyList(),
            )
          }
        } else {
          factoryCls.irCallableMetadata(
            signatureFunction,
            reference.annotations,
            isInterop = false,
            signatureCarrier = signatureCarrier,
          )
        }
      }

    // For in-compilation, we already have the real declaration from the reference
    val realDeclaration = reference.callee?.owner ?: backingField

    val providerFactory =
      trace("Construct ProviderFactory") {
        ProviderFactory(
          contextKey = IrContextualTypeKey.from(signatureFunction),
          clazz = factoryCls,
          signatureFunction = signatureFunction,
          signatureCarrier = signatureCarrier,
          companionMode = options.companionMode,
          // A @JvmField provider still uses the original getter for multibinding order.
          annotationOwner = annotationOwner,
          callableMetadata = callableMetadata,
          realDeclaration = realDeclaration,
          inlinedValue = inlinedValue,
          computeInlinedValue = false,
        ) ?: exitProcessing()
      }

    markComptimeOnlyIfInlined(providerFactory)

    factoryCls.dumpToMetroLog()

    trace("Write provider-factory diagnostic") {
      val factoryPath =
        factoryCls.packageFqName?.let { packageName ->
          val fileName = factoryCls.kotlinFqName.toString().replace("$packageName.", "")
          "${packageName.pathSegments().joinToString("/")}/$fileName"
        } ?: factoryCls.kotlinFqName.asString()

      // Relative path example: provider-factories/dev/zac/feature/Outer.Inner$$Factory.kt
      writeDiagnostic("provider-factories", "$factoryPath.kt") {
        with(compatContext) { factoryCls.metroDumpKotlinLike() }
      }
    }

    generatedFactories[reference.callableId] = providerFactory
    return providerFactory
  }

  private fun getOrPutCallableReference(
    function: IrSimpleFunction,
    parent: IrClass,
    annotations: MetroAnnotations<IrAnnotation>,
  ): CallableReference {
    return references.computeIfAbsent(function.callableId) {
      val typeKey =
        trace("IrContextualTypeKey.from(function)") { IrContextualTypeKey.from(function).typeKey }
      val isPropertyAccessor = function.isPropertyAccessor
      val callableId =
        if (isPropertyAccessor) {
          function.propertyIfAccessorCompat.expectAs<IrProperty>().callableId
        } else {
          function.callableId
        }
      val parameters = trace("function.parameters()") { function.parameters() }
      CallableReference(
        callableId = callableId,
        name = function.name,
        isPropertyAccessor = isPropertyAccessor,
        parameters = parameters,
        typeKey = typeKey,
        returnType = function.returnType,
        isNullable = typeKey.type.isMarkedNullable(),
        parent = parent.symbol,
        callee = function.symbol,
        backingField = null,
        annotations = annotations,
        isSuspend = function.isSuspend,
        maxGeneratedClassNameLength = options.maxGeneratedClassNameLength,
      )
    }
  }

  private fun getOrPutCallableReference(
    property: IrProperty,
    annotations: MetroAnnotations<IrAnnotation> = metroAnnotationsOf(property),
  ): CallableReference {
    val callableId = property.callableId
    return references.computeIfAbsent(callableId) {
      val parent = property.parentAsClass

      // Check if property has @JvmField - if so, we use backing field instead of getter
      val backingField = property.backingField
      val hasJvmField = backingField?.hasAnnotation(MetroIds.ClassIds.JvmField) == true

      // Prefer getter if available, otherwise use backing field
      val getter = property.getter
      val callee: IrFunctionSymbol?
      val useBackingField: IrField?

      if (getter != null && !hasJvmField) {
        // Use getter
        callee = getter.symbol
        useBackingField = null
      } else if (backingField != null) {
        // Use backing field (for @JvmField or no getter)
        callee = null
        useBackingField = backingField
      } else {
        reportCompilerBug("No getter or backing field found for property $callableId.")
      }

      val typeKey =
        if (getter != null) {
          IrContextualTypeKey.from(getter).typeKey
        } else {
          IrTypeKey(backingField!!.type)
        }
      val parameters =
        if (useBackingField != null) {
          // Field access uses the field's receiver shape even when a getter exists in IR.
          val instanceParameter =
            if (useBackingField.isStatic || parent.isObject) {
              null
            } else {
              parent.thisReceiverOrFail.toConstructorParameter(IrParameterKind.DispatchReceiver)
            }
          Parameters.empty()
            .copy(
              callableId = callableId,
              dispatchReceiverParameter = instanceParameter,
              ir = getter,
            )
        } else {
          getter!!.parameters()
        }

      CallableReference(
        callableId = callableId,
        name = property.name,
        isPropertyAccessor = true,
        parameters = parameters,
        typeKey = typeKey,
        returnType = getter?.returnType ?: backingField!!.type,
        isNullable = typeKey.type.isMarkedNullable(),
        parent = parent.symbol,
        callee = callee,
        backingField = useBackingField,
        annotations = annotations,
        // Properties cannot be suspend in Kotlin
        isSuspend = false,
        maxGeneratedClassNameLength = options.maxGeneratedClassNameLength,
      )
    }
  }

  private fun implementCreatorBodies(
    factoryCls: IrClass,
    factoryConstructor: IrConstructorSymbol,
    reference: CallableReference,
    factoryParameters: Parameters,
    useCreatorSignatureCarrier: Boolean,
  ): IrSimpleFunction {
    val classToGenerateCreatorsIn = factoryCls.factoryHelperDeclarationContainer()

    // Generate create()
    val createFunction =
      generateStaticCreateFunction(
        objectClassToGenerateIn = classToGenerateCreatorsIn,
        factoryClass = factoryCls,
        targetConstructor = factoryConstructor,
        parameters = factoryParameters,
        sourceFunction = reference.callee?.owner,
        returnTypeProvider = { typeParams ->
          factoryCls.symbol.typeWithParameters(typeParams)
        },
        sourceTypeParameters = reference.parent.owner,
        wrapInSuspendProvider = reference.isSuspend,
        functionTypeParameters = reference.functionTypeParameters,
      )
    createFunction.remapProviderDefaults(reference)

    // Generate the named newInstance function
    val containerTypeParameterCount = reference.parent.owner.typeParameters.size
    val newInstanceFunction =
      generateStaticNewInstanceFunction(
        parentClass = classToGenerateCreatorsIn,
        factoryClass = factoryCls,
        targetFunction = reference.callee?.owner,
        signatureAnnotations = reference.annotations.takeIf { useCreatorSignatureCarrier },
        sourceMetroParameters = reference.parameters,
        // Context dependencies become ordinary parameters on newInstance().
        sourceParameters = reference.parameters.nonDispatchParameters.map { it.asValueParameter },
        sourceTypeParameters = reference.parent.owner,
        functionTypeParameters = reference.functionTypeParameters,
        returnTypeProvider = { typeParameters ->
          reference
            .providerTypeRemapper(typeParameters.map { it.defaultType })
            .remapType(reference.returnType)
        },
        functionName = reference.name.asString(),
        isSuspend = reference.isSuspend,
      ) { function ->
        val parameters = function.regularParameters

        val dispatchReceiver =
          if (reference.parameters.dispatchReceiverParameter != null) {
            // Instance graph call
            // exampleGraph.$callableName$arguments
            irGet(parameters[0])
          } else {
            null
          }

        if (reference.backingField != null) {
          // Backing field case - read field directly
          irGetField(dispatchReceiver, reference.backingField)
        } else {
          // Function call case
          val callParameters = parameters.filter { it.origin == Origins.RegularParameter }
          // newInstance() parameters follow Kotlin's IR order.
          var index = 0
          val contextArgs =
            reference.parameters.contextParameters.map { irGet(callParameters[index++]) }
          val extensionReceiver =
            reference.parameters.extensionReceiverParameter?.let { irGet(callParameters[index++]) }
          val args = reference.parameters.regularParameters.map { irGet(callParameters[index++]) }

          // The helper declares the provider function's type parameters after the container's.
          val helperTypeParameters =
            ProviderTypeParameterOrder.splitByContainerCount(
              function.typeParameters,
              containerTypeParameterCount,
            )
          val functionTypeArguments = helperTypeParameters.function.map { it.defaultType }

          irInvoke(
            dispatchReceiver = dispatchReceiver,
            extensionReceiver = extensionReceiver,
            callee = reference.callee!!,
            typeHint = function.returnType,
            typeArgs = functionTypeArguments.takeIf { it.isNotEmpty() },
            contextArgs = contextArgs,
            args = args,
          )
        }
      }

    newInstanceFunction.remapProviderDefaults(reference)
    generateCompatibilityBridges(factoryCls)
    return newInstanceFunction
  }

  private fun IrSimpleFunction.remapProviderDefaults(reference: CallableReference) {
    if (typeParameters.isEmpty()) {
      return
    }

    val remapper = reference.providerTypeRemapper(typeParameters.map { it.defaultType })
    for (parameter in regularParameters) {
      parameter.defaultValue?.remapTypes(remapper)
    }
  }

  private fun CallableReference.inlinedValueIfEnabled(): IrInlinedProvider? {
    if (!options.enableProviderInlining) return null
    return IrInlinedProvider.fromProviderFactory(
      annotations = annotations,
      parameters = parameters,
      realDeclaration = callee?.owner ?: backingField,
    )
  }

  /** Reports a missing coroutines runtime before generating a factory that would require it. */
  private fun reportMissingRuntimeCoroutinesIfNeeded(reference: CallableReference) {
    if (!options.enableSuspendProviders) return
    if (coroutinesRuntimeAvailability.isAvailable) return
    val parameter =
      reference.parameters.nonDispatchParameters.firstOrNull {
        it.contextualTypeKey.wrappedType.containsSuspendLazy()
      } ?: return
    val declaration =
      parameter.ir ?: reference.callee?.owner ?: reference.backingField ?: reference.parent.owner
    val callableName = reference.callableId.asSingleFqName().asString()
    reportMissingRuntimeCoroutines(declaration, "`$callableName`")
  }

  internal class CallableReference(
    val callableId: CallableId,
    val name: Name,
    val isPropertyAccessor: Boolean,
    val parameters: Parameters,
    val typeKey: IrTypeKey,
    val returnType: IrType,
    val isNullable: Boolean,
    val parent: IrClassSymbol,
    /**
     * The function to call (getter for properties, function itself for functions). Null if
     * [backingField] is used instead.
     */
    val callee: IrFunctionSymbol?,
    /**
     * The backing field to read from (for @JvmField properties). Null if [callee] is used instead.
     */
    val backingField: IrField?,
    val annotations: MetroAnnotations<IrAnnotation>,
    /** True if the source provider is a `suspend fun`. Properties are never suspend. */
    val isSuspend: Boolean,
    private val maxGeneratedClassNameLength: Int,
  ) {
    private val sourceDeclaration: IrDeclaration?
      get() = callee?.owner ?: backingField

    /** Whether the source callable or field has no dispatch receiver. */
    val isStatic: Boolean
      get() {
        val function = callee?.owner
        if (function != null) {
          return function.isStatic
        }
        return backingField?.isStatic == true
      }

    val isCompanionBlockMember: Boolean
      get() = sourceDeclaration?.isCompanionBlockMember == true

    /**
     * The provider function's own type parameters. Generated helpers declare these after the
     * [parent]'s type parameters. Properties and fields have none.
     */
    val functionTypeParameters: List<IrTypeParameter>
      get() = callee?.owner?.typeParameters.orEmpty()

    /**
     * Maps the [parent]'s type parameters and then [functionTypeParameters] onto [typeArguments] by
     * position.
     */
    fun providerTypeRemapper(typeArguments: List<IrType>): TypeRemapper {
      val sourceTypeParameters =
        ProviderTypeParameterOrder.join(
          container = parent.owner.typeParameters,
          function = functionTypeParameters,
        )
      if (sourceTypeParameters.isEmpty()) {
        return NOOP_TYPE_REMAPPER
      }

      check(sourceTypeParameters.size == typeArguments.size) {
        "Expected ${sourceTypeParameters.size} type arguments for $callableId but got " +
          "${typeArguments.size}"
      }

      return typeRemapperFor(
        sourceTypeParameters.zip(typeArguments).associate { (parameter, argument) ->
          parameter.symbol to argument
        },
      )
    }

    val containerClass =
      if (parent.owner.isCompanionObject) {
        parent.owner.parentAsClass
      } else {
        parent.owner
      }

    val generatedClassId by irLazy {
      providerFactoryClassId(parent.owner.classIdOrFail, name, maxGeneratedClassNameLength)
    }

    private val cachedToString by irLazy {
      buildString {
        append(callableId.asSingleFqName().asString())
        if (!isPropertyAccessor) {
          append('(')
          for (parameter in parameters.allParameters) {
            append('(')
            append(parameter.kind)
            append(')')
            append(parameter.name)
            append(": ")
            append(parameter.typeKey)
          }
          append(')')
        }
        append(": ")
        append(typeKey.toString())
      }
    }

    override fun toString(): String = cachedToString

    companion object // For extension
  }

  private fun markComptimeOnlyIfInlined(providerFactory: ProviderFactory) {
    if (!pluginContext.platform.isJvm()) return
    if (providerFactory !is ProviderFactory.Metro) return
    val inlinedValue = providerFactory.inlinedValue ?: return
    if (!inlinedValue.canInlineProviderAccess) return

    val factoryClass = providerFactory.factoryClass
    // TODO the if check here is if/when we move factory gen totally to IR
    if (!factoryClass.hasAnnotation(MetroIds.ClassIds.ComptimeOnly)) {
      factoryClass.addAnnotationCompat(
        buildAnnotation(factoryClass.symbol, metroSymbols.comptimeOnlyAnnotationConstructor),
      )
    }
  }

  /**
   * Creates a provider factory class for an in-compilation contribution provider object. The class
   * is created and added as a child of the parent.
   */
  private fun createContributionProviderFactory(
    parentClass: IrClass,
    generatedClassId: ClassId,
    reference: CallableReference,
  ): IrClass {
    // Generic factory owners require a class even when the source provider has no dependencies.
    val hasContainerTypeParameters = parentClass.typeParameters.isNotEmpty()
    val hasFunctionTypeParameters = reference.functionTypeParameters.isNotEmpty()
    val hasCopiedTypeParameters = hasContainerTypeParameters || hasFunctionTypeParameters
    val isObject = reference.parameters.allParameters.isEmpty() && !hasCopiedTypeParameters
    return createContributionProviderFactoryStub(
        parentClass,
        generatedClassId,
        isObject,
        options.companionMode,
        functionTypeParameters = reference.functionTypeParameters,
      )
      .also {
        it.addCallableMetadataAnnotation(reference)
        if (options.generateClassesInIr) {
          metadataDeclarationRegistrarCompat.registerClassAsMetadataVisible(it)
        }
        parentClass.declarations.add(it)
      }
  }

  private fun IrClass.addCallableMetadataAnnotation(reference: CallableReference) {
    val target = reference.callee?.owner?.propertyIfAccessorCompat ?: reference.backingField
    val callableMetadata =
      buildAnnotation(symbol, metroSymbols.callableMetadataAnnotationConstructor) { annotation ->
        with(pluginContext.createIrBuilder(symbol)) {
          annotation.arguments[0] = irString(reference.callableId.callableName.asString())
          annotation.arguments[1] =
            irString(
              reference.callee
                ?.owner
                ?.propertyIfAccessorCompat
                ?.expectAsOrNull<IrProperty>()
                ?.name
                ?.asString() ?: "",
            )
          annotation.arguments[2] = irInt(target?.startOffset ?: startOffset)
          annotation.arguments[3] = irInt(target?.endOffset ?: endOffset)
          annotation.arguments[4] = irString(reference.name.asString())
          if (reference.isCompanionBlockMember) {
            annotation.arguments[5] = irBoolean(true)
          }
        }
      }
    addAnnotationCompat(callableMetadata)
  }

  private fun IrClass.shouldGenerateProviderFactoryInIr(): Boolean {
    return options.generateClassesInIr || hasAnnotation(MetroIds.ClassIds.irOnlyFactories)
  }
}

internal fun IrClass.isManageableBindingContainerClass(requireFinal: Boolean): Boolean {
  if (kind != ClassKind.CLASS) return false
  if (requireFinal) {
    if (modality != Modality.FINAL) return false
  } else if (modality == Modality.ABSTRACT) {
    return false
  }
  return constructors.any { constructor ->
    constructor.parameters.isEmpty() && constructor.visibility == DescriptorVisibilities.PUBLIC
  }
}

/**
 * Creates a provider factory class stub in IR for contribution provider objects. The stub has its
 * parent set but is NOT added as a child declaration. Used for both in-compilation (where the
 * caller adds it) and external (where it's a phantom). External stubs take the producer's
 * [companionMode] so they match the producer's helper owner.
 */
internal fun IrMetroContext.createContributionProviderFactoryStub(
  parentClass: IrClass,
  classId: ClassId,
  isObject: Boolean,
  companionMode: CompanionMode,
  functionTypeParameters: List<IrTypeParameter> = emptyList(),
): IrClass {
  val classKind =
    if (isObject) {
      ClassKind.OBJECT
    } else {
      ClassKind.CLASS
    }

  return pluginContext.irFactory
    .buildClass {
      name = classId.shortClassName
      kind = classKind
      visibility = DescriptorVisibilities.PUBLIC
      origin = Origins.ProviderFactoryClassDeclaration
    }
    .apply {
      // Set parent but do NOT add as child — caller decides
      this.parent = parentClass
      if (!isObject) {
        val containerTypeParameters = copyTypeParametersFrom(parentClass)
        copyProviderFunctionTypeParameters(
          functionTypeParameters = functionTypeParameters,
          sourceContainerTypeParameters = parentClass.typeParameters,
          copiedContainerTypeParameters = containerTypeParameters,
          // Classes can't declare reified type parameters.
          keepReified = false,
        )
      }
      createThisReceiverParameter()

      if (isObject) {
        addDefaultConstructor().apply { visibility = DescriptorVisibilities.PRIVATE }
      } else if (!companionMode.usesStaticHelpers) {
        // The companion owns the create() and newInstance() helpers.
        val factoryCls = this
        pluginContext.irFactory
          .buildClass {
            name = org.jetbrains.kotlin.name.SpecialNames.DEFAULT_NAME_FOR_COMPANION_OBJECT
            kind = ClassKind.OBJECT
            visibility = DescriptorVisibilities.PUBLIC
            isCompanion = true
          }
          .apply {
            factoryCls.addChild(this)
            superTypes = listOf(irBuiltIns.anyType)
            createThisReceiverParameter()
            addDefaultConstructor()
          }
      }
    }
}
