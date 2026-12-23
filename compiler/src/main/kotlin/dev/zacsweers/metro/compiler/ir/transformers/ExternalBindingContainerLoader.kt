// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.CompanionMode
import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.capitalizeUS
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnosticId
import dev.zacsweers.metro.compiler.exitProcessing
import dev.zacsweers.metro.compiler.expectAs
import dev.zacsweers.metro.compiler.generatedClass
import dev.zacsweers.metro.compiler.ir.BindingContainer
import dev.zacsweers.metro.compiler.ir.IrCallableMetadata
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrInlinedProvider
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrScope
import dev.zacsweers.metro.compiler.ir.ProviderFactory
import dev.zacsweers.metro.compiler.ir.ProviderFactory.Companion.lookupRealDeclaration
import dev.zacsweers.metro.compiler.ir.ProviderTypeParameterOrder
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.copyTo
import dev.zacsweers.metro.compiler.ir.deepCopyWithSymbols
import dev.zacsweers.metro.compiler.ir.findAnnotations
import dev.zacsweers.metro.compiler.ir.includedClasses
import dev.zacsweers.metro.compiler.ir.irCallableMetadata
import dev.zacsweers.metro.compiler.ir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.ir.isBindingContainer
import dev.zacsweers.metro.compiler.ir.isCompanionBlockMember
import dev.zacsweers.metro.compiler.ir.isFactoryCreate
import dev.zacsweers.metro.compiler.ir.lookupClass
import dev.zacsweers.metro.compiler.ir.metroFunctionOf
import dev.zacsweers.metro.compiler.ir.metroGraphOrNull
import dev.zacsweers.metro.compiler.ir.metroMetadata
import dev.zacsweers.metro.compiler.ir.originOrNull
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.reportCompat
import dev.zacsweers.metro.compiler.ir.requireDeclarationMirrorFunction
import dev.zacsweers.metro.compiler.ir.requireStaticIshFunction
import dev.zacsweers.metro.compiler.ir.setDispatchReceiver
import dev.zacsweers.metro.compiler.ir.subcomponentsArgument
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.toClassReferences
import dev.zacsweers.metro.compiler.ir.toCompanionMode
import dev.zacsweers.metro.compiler.ir.transformIfIntoMultibinding
import dev.zacsweers.metro.compiler.ir.withDaggerFactorySignature
import dev.zacsweers.metro.compiler.isPlatformType
import dev.zacsweers.metro.compiler.mapNotNullToSet
import dev.zacsweers.metro.compiler.mapToSet
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.proto.ProviderFactoryProto
import dev.zacsweers.metro.compiler.proto.SignatureCarrier
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import java.util.EnumSet
import java.util.Optional
import kotlin.jvm.optionals.getOrNull
import org.jetbrains.kotlin.backend.jvm.ir.getJvmNameFromAnnotation
import org.jetbrains.kotlin.ir.builders.declarations.buildProperty
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrOverridableDeclaration
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.util.callableId
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.companionObject
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.isPropertyAccessor
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.simpleFunctions
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name

/** Reads Metro metadata and Dagger modules on demand on the compiler thread. */
@Inject
@SingleIn(IrScope::class)
internal class ExternalBindingContainerLoader(
  context: IrMetroContext,
  private val bindsMirrorClassTransformer: BindsMirrorClassTransformer,
  traceScope: TraceScope,
) : IrMetroContext by context, TraceScope by traceScope {

  private val cache = mutableMapOf<FqName, Optional<BindingContainer>>()

  fun load(declaration: IrClass): BindingContainer? {
    val name = declaration.kotlinFqName
    return cache
      .getOrPut(name) {
        // Skip platform classes before walking their members or looking for binds mirrors.
        if (declaration.classId?.isPlatformType() == true) {
          Optional.empty()
        } else {
          Optional.ofNullable(loadExternalBindingContainer(declaration))
        }
      }
      .getOrNull()
  }

  private fun externalProviderFactoryFor(
    factoryCls: IrClass,
    entry: ProviderFactoryProto,
    producerCompanionMode: CompanionMode,
  ): ProviderFactory.Metro {
    // Extract IrTypeKey from Factory supertype
    // Qualifier will be populated in ProviderFactory construction
    val signatureCarrier = entry.signature_carrier
    val signatureFunction =
      factoryCls.signatureFunction(entry, signatureCarrier, producerCompanionMode)
    val sourceAnnotations = signatureFunction.metroAnnotations(metroSymbols.classIds)
    val callableMetadata =
      factoryCls.irCallableMetadata(
        signatureFunction,
        sourceAnnotations,
        isInterop = false,
        signatureCarrier = signatureCarrier,
      )
    val contextKey = IrContextualTypeKey.from(signatureFunction)
    return ProviderFactory(
      contextKey,
      factoryCls,
      signatureFunction,
      signatureCarrier,
      producerCompanionMode,
      signatureFunction,
      callableMetadata,
      inlinedValue = entry.inlinedValueIfEnabled(),
      computeInlinedValue = false,
    ) ?: exitProcessing()
  }

  private fun IrClass.signatureFunction(
    entry: ProviderFactoryProto,
    signatureCarrier: SignatureCarrier,
    producerCompanionMode: CompanionMode,
  ): IrSimpleFunction {
    return when (signatureCarrier) {
      SignatureCarrier.MIRROR_FUNCTION -> requireDeclarationMirrorFunction()
      SignatureCarrier.CREATOR_FUNCTION ->
        factoryHelperDeclarationContainer(producerCompanionMode).requireStaticIshFunction(
          entry.new_instance_name,
        ) {
          !it.isFactoryCreate(this)
        }
    }
  }

  private fun loadExternalBindingContainer(declaration: IrClass): BindingContainer? {
    // Look up the external class metadata
    val metadataDeclaration = declaration.metroGraphOrNull ?: declaration
    val graphProto = metadataDeclaration.metroMetadata?.dependency_graph

    if (graphProto == null) {
      if (options.enableDaggerRuntimeInterop) {
        val moduleAnno = declaration.findAnnotations(MetroIds.ClassIds.daggerModule).firstOrNull()

        if (moduleAnno != null) {
          // It's a dagger module! Iterate over its Provides and Binds
          // Add any provider factories
          val providerFactories = mutableMapOf<CallableId, ProviderFactory.Dagger>()
          val bindsCollector = BindsMirrorCollector(isInterop = true)

          for (decl in declaration.declarations) {
            if (decl !is IrSimpleFunction && decl !is IrProperty) continue

            val annotations =
              decl.metroAnnotations(
                metroSymbols.classIds,
                kinds =
                  EnumSet.of(
                    MetroAnnotations.Kind.Provides,
                    MetroAnnotations.Kind.Binds,
                    MetroAnnotations.Kind.Multibinds,
                    MetroAnnotations.Kind.BindsOptionalOf,
                    MetroAnnotations.Kind.IntoSet,
                    MetroAnnotations.Kind.ElementsIntoSet,
                    MetroAnnotations.Kind.IntoMap,
                    MetroAnnotations.Kind.MapKey,
                    MetroAnnotations.Kind.Scope,
                  ),
              )
            if (
              annotations.isProvides ||
                annotations.isBinds ||
                annotations.isMultibinds ||
                annotations.isBindsOptionalOf
            ) {
              val isProperty = decl is IrProperty || decl.isPropertyAccessor
              val callableId: CallableId
              val contextKey: IrContextualTypeKey
              val parameters: Parameters
              val function: IrSimpleFunction
              when (decl) {
                is IrProperty -> {
                  callableId = decl.callableId
                  contextKey = IrContextualTypeKey.from(decl.getter!!)
                  parameters =
                    if (annotations.isBinds) Parameters.empty() else decl.getter!!.parameters()
                  function = decl.getter!!
                }
                is IrSimpleFunction -> {
                  callableId =
                    if (decl.isPropertyAccessor) {
                      decl.propertyIfAccessorCompat.expectAs<IrProperty>().callableId
                    } else {
                      decl.callableId
                    }
                  contextKey = IrContextualTypeKey.from(decl)
                  parameters = if (annotations.isBinds) Parameters.empty() else decl.parameters()
                  function = decl
                }
              }

              if (annotations.isProvides) {
                // Look up the expected provider factory class
                // Try both with and without the declaration's `@JvmName` (if present). Dagger
                // doesn't seem to read this in KSP but would implicitly in KAPT
                val factoryClassWithoutJvmName =
                  declaration.lookupClass(daggerFactoryClassIdOf(decl, useJvmName = false))
                val factoryClassWithJvmName =
                  declaration.lookupClass(daggerFactoryClassIdOf(decl, useJvmName = true))

                val factoryClass = factoryClassWithoutJvmName ?: factoryClassWithJvmName
                val factoryClassUsesJvmName =
                  factoryClassWithoutJvmName == null && factoryClassWithJvmName != null

                val newInstanceNameFromFactory =
                  factoryClass?.owner?.daggerProviderNewInstanceNameOrNull()
                val newInstanceName =
                  if (newInstanceNameFromFactory != null) {
                    newInstanceNameFromFactory
                  } else {
                    daggerProviderFunctionNameOf(decl, useJvmName = factoryClassUsesJvmName)
                  }

                if (factoryClass == null) {
                  val message = buildString {
                    append("[${MetroDiagnosticId.UNPROCESSED_UPSTREAM_DECLARATION.fullId}] ")
                    append(
                      "Cannot use Dagger module `${declaration.kotlinFqName}` because Dagger did ",
                    )
                    appendLine("not generate a provider factory for `${decl.name}`.")
                    appendLine()
                    append(
                      "Run Dagger's compiler for the upstream module, or process that module with Metro instead.",
                    )
                  }
                  reportCompat(
                    decl,
                    metroDiagnostics.UNPROCESSED_UPSTREAM_DECLARATION,
                    message,
                  )
                  return null
                }
                val transformedTypeKey =
                  contextKey.typeKey.transformIfIntoMultibinding(annotations, function)

                providerFactories[callableId] =
                  ProviderFactory.Dagger(
                    compatContext = compatContext,
                    factoryClass = factoryClass.owner,
                    typeKey = transformedTypeKey,
                    contextualTypeKey = contextKey.withIrTypeKey(transformedTypeKey),
                    rawTypeKey = contextKey.typeKey,
                    callableId = callableId,
                    annotations = annotations,
                    parameters =
                      parameters.withDaggerFactorySignature(factoryClass.owner, newInstanceName),
                    function = function,
                    isPropertyAccessor = isProperty,
                    realDeclaration = lookupRealDeclaration(isProperty, function) as IrFunction,
                    newInstanceName = newInstanceName,
                  )
              } else {
                // binds or multibinds or bindsOptionalOf
                val function = metroFunctionOf(function, annotations)
                bindsCollector += function
              }
            }
          }

          val includedModules =
            moduleAnno.includedClasses().mapNotNullToSet {
              it.classType.rawTypeOrNull()?.classIdOrFail
            }

          // If subcomponents isn't empty, report a warning
          val subcomponents = moduleAnno.subcomponentsArgument()?.toClassReferences().orEmpty()
          if (subcomponents.isNotEmpty()) {
            reportCompat(
              declaration,
              metroDiagnostics.METRO_WARNING,
              "Included Dagger module '${declaration.kotlinFqName}' declares a `subcomponents` parameter but this will be ignored by Metro in interop.",
            )
          }

          val container =
            BindingContainer(
              isGraph = false,
              canBeManaged = declaration.isManageableBindingContainerClass(requireFinal = false),
              ir = declaration,
              includes = includedModules,
              providerFactories = providerFactories,
              bindsMirror = bindsCollector.buildMirror(declaration),
            )
          return container
        }
      }

      val requireMetadata =
        declaration.isAnnotatedWithAny(metroSymbols.classIds.dependencyGraphAnnotations) ||
          declaration.isBindingContainer()
      if (requireMetadata) {
        val message = buildString {
          append("[${MetroDiagnosticId.UNPROCESSED_UPSTREAM_DECLARATION.fullId}] ")
          append("Cannot use binding container `${metadataDeclaration.kotlinFqName}` because ")
          appendLine("the upstream declaration was not processed by Metro.")
          appendLine()
          append("Run Metro's compiler for the upstream module.")
        }
        reportCompat(declaration, metroDiagnostics.UNPROCESSED_UPSTREAM_DECLARATION, message)
        return null
      }
      return null
    }

    // Add any provider factories
    val producerCompanionMode = graphProto.companion_mode.toCompanionMode()
    val providerFactories =
      trace("Load external provider factories") {
        graphProto.provider_factories
          .mapNotNull { entry ->
            val classId = ClassId.fromString(entry.class_id)
            if (entry.invisible) {
              if (options.generateClassesInIr) {
                reportCompat(
                  declaration,
                  metroDiagnostics.METRO_ERROR,
                  "Invisible provider factory metadata for $classId is not supported when " +
                    "generateClassesInIr is enabled. Recompile upstream modules with the same " +
                    "Metro compiler options.",
                )
                return@mapNotNull null
              }
              val providerFactory =
                trace("Load invisible factory ${classId.shortClassName}") {
                  loadInvisibleProviderFactory(declaration, classId, entry, producerCompanionMode)
                } ?: return@mapNotNull null
              providerFactory.callableId to providerFactory
            } else {
              trace("External factory ${classId.shortClassName}") {
                val factoryClass = declaration.lookupClass(classId)!!.owner
                val providerFactory =
                  externalProviderFactoryFor(factoryClass, entry, producerCompanionMode)
                providerFactory.callableId to providerFactory
              }
            }
          }
          .toMap()
      }

    // Add any binds callables
    val bindsMirror =
      trace("Compute external binds mirror") {
        bindsMirrorClassTransformer.getOrComputeBindsMirror(declaration)
      }
    val includedBindingContainers =
      graphProto.included_binding_containers.mapToSet { ClassId.fromString(it) }

    val container =
      BindingContainer(
        isGraph = graphProto.is_graph,
        canBeManaged =
          declaration.isBindingContainer() &&
            declaration.isManageableBindingContainerClass(requireFinal = true),
        ir = declaration,
        includes = includedBindingContainers,
        providerFactories = providerFactories,
        bindsMirror = bindsMirror,
      )

    return container
  }

  /**
   * Loads an invisible provider factory from proto metadata. Creates a stub class with a
   * declaration mirror and builds a [ProviderFactory] from proto values without needing a
   * `@CallableMetadata` annotation.
   */
  private fun loadInvisibleProviderFactory(
    container: IrClass,
    classId: ClassId,
    entry: ProviderFactoryProto,
    producerCompanionMode: CompanionMode,
  ): ProviderFactory.Metro? {
    val providesFunction = findProvidesForInvisibleFactory(container, entry.callable_name)

    val existingFactory = container.lookupClass(classId)?.owner
    val stub =
      existingFactory
        ?: createContributionProviderFactoryStub(
          container,
          classId,
          isObject = entry.is_object,
          companionMode = producerCompanionMode,
          functionTypeParameters = providesFunction?.typeParameters.orEmpty(),
        )

    val mirrorFunction =
      if (existingFactory != null) {
        existingFactory.requireDeclarationMirrorFunction()
      } else {
        val target = providesFunction ?: return null
        generateMetadataVisibleDeclarationMirror(
          factoryClass = stub,
          target = target,
          backingField = null,
          annotations = target.metroAnnotations(metroSymbols.classIds),
          registerAsMetadataVisible = false,
        )
      }

    val sourceFunction =
      providesFunction
        ?: mirrorFunction.deepCopyWithSymbols().apply {
          name = Name.identifier(entry.callable_name)
          if (entry.is_companion_block_member) {
            setDispatchReceiver(null)
          } else {
            setDispatchReceiver(container.thisReceiverOrFail.copyTo(this))
          }
          parent = container
        }
    if (providesFunction == null && entry.property_name.isNotEmpty()) {
      mirrorFunction.factory
        .buildProperty { name = Name.identifier(entry.property_name) }
        .apply {
          parent = container
          getter = sourceFunction
          sourceFunction.correspondingPropertySymbol = symbol
        }
    }
    val sourceAnnotations = sourceFunction.metroAnnotations(metroSymbols.classIds)

    // An existing factory can be a FIR-generated header that lacks the helpers IR adds.
    generateStubCreatorFunctions(
      factoryClass = stub,
      callableName = entry.new_instance_name,
      returnType = sourceFunction.returnType,
      sourceFunction = sourceFunction,
      companionMode = producerCompanionMode,
    )

    val callableId = CallableId(container.classIdOrFail, Name.identifier(entry.callable_name))
    val callableMetadata =
      IrCallableMetadata(
        callableId = callableId,
        signatureCallableId = mirrorFunction.callableId,
        annotations = sourceAnnotations,
        isPropertyAccessor = entry.property_name.isNotEmpty(),
        newInstanceName = entry.new_instance_name.asName(),
        isCompanionBlockMember = entry.is_companion_block_member,
        function = sourceFunction,
        signatureFunction = mirrorFunction,
        functionTypeParameters =
          if (providesFunction != null) {
            providesFunction.typeParameters
          } else {
            // The mirror copy declares the container's copies first.
            ProviderTypeParameterOrder.splitByContainerCount(
                sourceFunction.typeParameters,
                container.typeParameters.size,
              )
              .function
          },
      )

    // referenceClass bypasses the visibility filter that originClassOrNull() inherits, so
    // we can resolve internal origin classes from other modules for diagnostic locations.
    val originClass =
      container
        .annotationsIn(metroSymbols.classIds.originAnnotations)
        .firstOrNull()
        ?.originOrNull()
        ?.let { container.lookupClass(it)?.owner }

    return ProviderFactory(
      contextKey = IrContextualTypeKey.from(mirrorFunction),
      clazz = stub,
      signatureFunction = mirrorFunction,
      signatureCarrier = SignatureCarrier.MIRROR_FUNCTION,
      companionMode = producerCompanionMode,
      annotationOwner = sourceFunction,
      callableMetadata = callableMetadata,
      realDeclaration = originClass ?: providesFunction,
      inlinedValue = entry.inlinedValueIfEnabled(),
      computeInlinedValue = false,
    )
  }

  private fun ProviderFactoryProto.inlinedValueIfEnabled(): IrInlinedProvider? {
    if (!options.enableProviderInlining) return null
    return IrInlinedProvider.fromProto(inlined)
  }

  /**
   * Finds the `@Provides` function on the binding container that corresponds to an invisible
   * factory. The factory ClassId encodes the callable name (e.g., `ProvideImplMetroFactory`
   * corresponds to `provideImpl`).
   */
  private fun findProvidesForInvisibleFactory(
    container: IrClass,
    callableName: String,
  ): IrSimpleFunction? {
    return container.declarations.filterIsInstance<IrSimpleFunction>().find {
      it.name.asString() == callableName
    } ?: container.companionObject()?.functions?.find { it.name.asString() == callableName }
  }
}

private fun daggerFactoryClassIdOf(
  declaration: IrOverridableDeclaration<*>,
  useJvmName: Boolean,
): ClassId {
  val isProperty = declaration.isDaggerPropertyProvider()
  val containingClass = declaration.parentAsClass
  val nameToUse = daggerProviderFunctionNameOf(declaration, useJvmName).asString()
  val suffix = buildString {
    append("_")
    if (isProperty) {
      append("Get")
    }
    append(nameToUse.capitalizeUS())
    append("Factory")
  }
  return containingClass.classIdOrFail.generatedClass(suffix)
}

private fun daggerProviderFunctionNameOf(
  declaration: IrOverridableDeclaration<*>,
  useJvmName: Boolean,
): Name {
  return Name.identifier(
    if (useJvmName) {
      declaration.getJvmNameFromAnnotation() ?: declaration.daggerProviderSourceName()
    } else {
      declaration.daggerProviderSourceName()
    },
  )
}

private fun IrClass.daggerProviderNewInstanceNameOrNull(): Name? {
  val newInstanceFunction =
    simpleFunctions().singleOrNull { function ->
      function.name != MetroIds.Names.create &&
        function.name != MetroIds.Names.createFactoryProvider
    }
  return newInstanceFunction?.name
}

private fun IrOverridableDeclaration<*>.isDaggerPropertyProvider(): Boolean {
  return this is IrProperty || (this is IrSimpleFunction && isPropertyAccessor)
}

private fun IrOverridableDeclaration<*>.daggerProviderSourceName(): String {
  val name =
    when (this) {
      is IrProperty -> name.asString()
      is IrSimpleFunction ->
        if (isPropertyAccessor) {
          propertyIfAccessorCompat.expectAs<IrProperty>().name.asString()
        } else {
          name.asString()
        }
    }
  return if (name.startsWith("<get-") && name.endsWith(">")) {
    name.removePrefix("<get-").removeSuffix(">")
  } else {
    name
  }
}
