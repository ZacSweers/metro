// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.MetroLogger
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.graph.computeLowerPriorityContributions
import dev.zacsweers.metro.compiler.graph.explanation.BindingReason
import dev.zacsweers.metro.compiler.ir.BindsCallable
import dev.zacsweers.metro.compiler.ir.BindsLikeCallable
import dev.zacsweers.metro.compiler.ir.BindsOptionalOfCallable
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrBoundTypeResolver
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrContributionData
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrPriorityProcessing
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MetroDeclarations
import dev.zacsweers.metro.compiler.ir.MultibindsCallable
import dev.zacsweers.metro.compiler.ir.ParentContextReader
import dev.zacsweers.metro.compiler.ir.PriorityKind
import dev.zacsweers.metro.compiler.ir.ProviderFactory
import dev.zacsweers.metro.compiler.ir.batchTrackForCallingDeclaration
import dev.zacsweers.metro.compiler.ir.findAnnotations
import dev.zacsweers.metro.compiler.ir.getAnnotation
import dev.zacsweers.metro.compiler.ir.graph.reporting.BindingDecisionCapture
import dev.zacsweers.metro.compiler.ir.graph.reporting.RejectedBindingDecision
import dev.zacsweers.metro.compiler.ir.isBindingContainer
import dev.zacsweers.metro.compiler.ir.lookupClass
import dev.zacsweers.metro.compiler.ir.metroGraphOrFail
import dev.zacsweers.metro.compiler.ir.originContextOrNull
import dev.zacsweers.metro.compiler.ir.originOrNull
import dev.zacsweers.metro.compiler.ir.overriddenSymbolsSequence
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.qualifierAnnotation
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.renderSourceLocation
import dev.zacsweers.metro.compiler.ir.requireSimpleType
import dev.zacsweers.metro.compiler.ir.scopeOrNull
import dev.zacsweers.metro.compiler.ir.sourceGraphIfMetroGraph
import dev.zacsweers.metro.compiler.ir.trackClassLookup
import dev.zacsweers.metro.compiler.ir.trackFunctionCall
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.symbols.Symbols
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.types.starProjectedType
import org.jetbrains.kotlin.ir.types.typeWithArguments
import org.jetbrains.kotlin.ir.util.dumpKotlinLike
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.parentClassOrNull
import org.jetbrains.kotlin.name.ClassId

/**
 * Generates an [IrBindingGraph] for the given [node]. This only constructs the graph from available
 * bindings and does _not_ validate it.
 */
internal class BindingGraphGenerator(
  metroContext: IrMetroContext,
  traceScope: TraceScope,
  private val node: GraphNode.Local,
  private val metroDeclarations: MetroDeclarations,
  private val contributionData: IrContributionData,
  private val parentContext: ParentContextReader?,
  private val bindingLookupCache: BindingLookupCache,
  private val boundTypeResolver: IrBoundTypeResolver,
) : IrMetroContext by metroContext, TraceScope by traceScope {

  private val decisionCapture = if (reportsDir != null) BindingDecisionCapture(node) else null

  /** The default NONE severity reports nothing, so it skips override tracking. */
  private val tracksParentBindingOverrides =
    options.parentBindingOverrideSeverity.resolve(isIde = false) !=
      MetroOptions.DiagnosticSeverity.NONE

  private val ProviderFactory.isDynamic: Boolean
    get() = this in node.dynamicTypeKeys[typeKey].orEmpty()

  private val BindsLikeCallable.isDynamic: Boolean
    get() = this in node.dynamicTypeKeys[typeKey].orEmpty()

  fun generate(): IrBindingGraph {
    val bindingLookup: BindingLookup
    val graph: IrBindingGraph
    val bindingStack: IrBindingStack
    trace("Construct lookup & graph") {
      bindingLookup =
        trace("Construct BindingLookup") {
          BindingLookup(
            metroContext = metroContext,
            sourceGraph = node.sourceGraph,
            findClassFactory = { clazz ->
              metroDeclarations.findClassFactory(
                clazz,
                previouslyFoundConstructor = null,
                doNotErrorOnMissing = true,
              )
            },
            findMemberInjectors = metroDeclarations::findAllInjectorsFor,
            parentContext = parentContext,
            bindingLookupCache = bindingLookupCache,
            decisionCapture = decisionCapture,
            dynamicTypeKeys = node.dynamicTypeKeys.keys,
          )
        }

      graph =
        trace("Construct IrBindingGraph") {
          IrBindingGraph(
            this@BindingGraphGenerator,
            node,
            newBindingStack = {
              IrBindingStack(node.sourceGraph, loggerFor(MetroLogger.Type.BindingGraphConstruction))
            },
            bindingLookup = bindingLookup,
            contributionData = contributionData,
            boundTypeResolver = boundTypeResolver,
            decisionCapture = decisionCapture,
          )
        }

      bindingStack =
        trace("Construct IrBindingStack") {
          IrBindingStack(
            node.sourceGraph,
            metroContext.loggerFor(MetroLogger.Type.BindingGraphConstruction),
          )
        }
    }

    fun putBinding(typeKey: IrTypeKey, isLocallyDeclared: Boolean, binding: IrBinding) {
      bindingLookup.putBinding(binding, isLocallyDeclared = isLocallyDeclared)

      if (options.enableFullBindingGraphValidation) {
        graph.addBinding(typeKey, binding, bindingStack)
      }
    }

    trace("Seed graph instance binding") {
      // Add instance parameters
      val graphInstanceBinding =
        IrBinding.BoundInstance(
          typeKey = node.typeKey,
          nameHint = "${node.sourceGraph.name}Provider",
          reportableDeclaration = node.sourceGraph,
          token = null, // indicates self-binding, code gen uses thisReceiver
        )
      putBinding(graphInstanceBinding.typeKey, isLocallyDeclared = false, graphInstanceBinding)
    }

    // Mapping of supertypes to aliased bindings
    // We populate this for the current graph type first and then
    // add to them when processing extended parent graphs IFF there
    // is not already an existing entry. We do it this way to handle
    // cases where both the child graph and parent graph implement
    // a shared interface. In this scenario, the child alias wins
    // and we do not need to try to add another (duplicate) binding
    val superTypeToAlias = mutableMapOf<IrTypeKey, IrTypeKey>()

    trace("Iterate supertypes") {
      // Add aliases for all its supertypes
      // TODO dedupe supertype iteration
      node.supertypes.forEach { superType ->
        // Synthetic chunk interfaces just regroup contribution supertypes for JVM signature
        // bounds. They are not real bindings and must not become aliases.
        if (superType.rawTypeOrNull()?.origin == Origins.ContributionSupertypeChunk) {
          return@forEach
        }
        val superTypeKey = IrTypeKey(superType)
        @Suppress("RETURN_VALUE_NOT_USED") superTypeToAlias.putIfAbsent(superTypeKey, node.typeKey)
      }
    }

    trace("Add injectors") {
      // Register MembersInjector functions for deferred binding creation
      // The actual bindings are created in BindingLookup.computeMembersInjectorBindings
      for ((contextKey, injector) in node.injectors) {
        val param = injector.ir.regularParameters.single()
        val paramType = param.type
        // Show the target class being injected, not the MembersInjector<T> type
        val entry =
          IrBindingStack.Entry.injectedAt(
            contextKey = contextKey,
            function = injector.ir,
            displayTypeKey = IrTypeKey(paramType),
          )

        graph.addInjector(contextKey, entry)
        if (contextKey.typeKey in bindingLookup) {
          // Injectors may be requested multiple times, don't double-register
          continue
        }
        // Skip if there's a dynamic replacement for this injector type
        if (contextKey.typeKey in node.dynamicTypeKeys) {
          continue
        }
        // Register the injector function - binding will be created lazily in BindingLookup
        bindingLookup.registerInjectorFunction(contextKey.typeKey, injector.ir, injector.callableId)
      }
    }

    // Collect all inherited data from extended nodes in a single pass
    val inheritedData = trace("Collect inherited data") { collectInheritedData(node) }
    val inheritedProviderFactories = inheritedData.providerFactories
    bindingLookup.registerGraphLevels(
      ownKeys = node.directlyProvidedKeys,
      inheritedKeyDepths = inheritedData.keyDepths,
    )

    // Collect provider candidates (flatten from lists) before registering either binding kind.
    // Priority can compare a generated provider against an alias for the same contribution.
    val providerFactoryCandidates = buildList {
      node.providerFactories.values.flatten().forEach { factory ->
        add(ProviderFactoryCandidate(factory, isLocallyDeclared = true))
      }
      inheritedProviderFactories.forEach { (_, factory) ->
        add(ProviderFactoryCandidate(factory, isLocallyDeclared = false))
      }
    }
    // Keep local provenance when the same declaration is also inherited.
    .distinctBy { it.factory }

    // Collect binds candidates (flatten from lists).
    val bindsCallableCandidates = buildList {
      node.bindsCallables.values.flatten().forEach { callable ->
        add(BindsCallableCandidate(callable, isLocallyDeclared = true))
      }
      // Add inherited from extended nodes (already collected in single pass).
      inheritedData.bindsCallables.forEach { (_, callable) ->
        add(BindsCallableCandidate(callable, isLocallyDeclared = false))
      }
    }
    // Keep local provenance when the same declaration is also inherited.
    .distinctBy { it.callable }

    val lowerPriorityDeclarations =
      trace("Select contribution priorities") {
        lowerPriorityContributionDeclarations(providerFactoryCandidates, bindsCallableCandidates)
      }

    // Dynamic generic candidates go in first. The loops below skip the bindings they replace.
    if (node.dynamicTypeKeys.isNotEmpty()) {
      for ((providerFactory, isLocallyDeclared) in providerFactoryCandidates) {
        if (providerFactory !is ProviderFactory.Metro) {
          continue
        }

        val isDynamicGeneric = providerFactory.isGeneric && providerFactory.isDynamic
        if (isDynamicGeneric && providerFactory !in lowerPriorityDeclarations) {
          bindingLookup.registerGenericBindingCandidate(
            GenericBindingCandidate.Provider(providerFactory, isLocallyDeclared, isDynamic = true),
          )
        }
      }

      for ((bindsCallable, isLocallyDeclared) in bindsCallableCandidates) {
        val isDynamicGeneric = bindsCallable.isGeneric && bindsCallable.isDynamic
        if (isDynamicGeneric && bindsCallable !in lowerPriorityDeclarations) {
          bindingLookup.registerGenericBindingCandidate(
            GenericBindingCandidate.Binds(bindsCallable, isLocallyDeclared, isDynamic = true),
          )
        }
      }
    }

    val ownProviderFactoryCount = node.providerFactories.values.sumOf { it.size }
    val inheritedProviderFactoryCount = inheritedProviderFactories.size
    trace(
      "Collect provider factories (own=$ownProviderFactoryCount, inh=$inheritedProviderFactoryCount)",
    ) {
      for ((providerFactory, isLocallyDeclared) in providerFactoryCandidates) {
        if (providerFactory in lowerPriorityDeclarations) {
          decisionCapture?.rejected(
            providerFactory.typeKey,
            providerFactory.realDeclaration as? IrDeclarationWithName ?: providerFactory.function,
            BindingReason.LOWER_PRIORITY,
          )
          continue
        }

        val typeKey = providerFactory.typeKey
        // Track IC lookups but don't add bindings yet - they'll be added lazily
        trackClassLookup(node.sourceGraph, providerFactory.factoryClass)
        trackFunctionCall(node.sourceGraph, providerFactory.function)
        if (providerFactory is ProviderFactory.Metro) {
          trackFunctionCall(node.sourceGraph, providerFactory.signatureFunction)
        }

        val isDynamic = providerFactory.isDynamic

        // Skip non-dynamic bindings that have dynamic replacements
        if (!isDynamic && typeKey in node.dynamicTypeKeys) {
          decisionCapture?.rejected(
            typeKey,
            providerFactory.realDeclaration as? IrDeclarationWithName ?: providerFactory.function,
            BindingReason.DYNAMIC_REPLACEMENT,
          )
          continue
        }

        // A generic provider's key is a pattern, so it goes to the generic index.
        if (providerFactory is ProviderFactory.Metro && providerFactory.isGeneric) {
          // The dynamic ones were registered before this loop.
          if (!isDynamic) {
            bindingLookup.registerGenericBindingCandidate(
              GenericBindingCandidate.Provider(
                providerFactory,
                isLocallyDeclared,
                isDynamic = false,
              ),
            )
          }

          continue
        }

        // A dynamic generic provider that matches this key replaces the binding too.
        if (!isDynamic && bindingLookup.hasDynamicGenericBindingCandidateFor(typeKey)) {
          decisionCapture?.rejected(
            typeKey,
            providerFactory.realDeclaration as? IrDeclarationWithName ?: providerFactory.function,
            BindingReason.DYNAMIC_REPLACEMENT,
          )
          continue
        }

        // typeKey is already the transformed multibinding key
        val targetTypeKey = providerFactory.typeKey
        val existingBinding = bindingLookup[targetTypeKey]

        if (isDynamic && existingBinding != null) {
          // Only clear existing if they are not dynamic
          // If existing bindings are also dynamic, keep them both for duplicate detection
          val existingAreDynamic =
            when (existingBinding) {
              is Provided -> existingBinding.providerFactory.isDynamic
              is Alias -> existingBinding.bindsCallable?.isDynamic == true
              is ConstructorInjected -> existingBinding.explicitBinding?.isDynamic == true
              else -> false
            }

          if (!existingAreDynamic) {
            // Dynamic binding replaces non-dynamic existing bindings
            bindingLookup.clearBindings(targetTypeKey)
          }
        }

        // Generic factory views share an IR class and own bindings with different parameter types.
        val binding = providerFactory.providedBinding

        // Add the binding to the lookup (duplicates tracked as lists)
        putBinding(binding.typeKey, isLocallyDeclared = isLocallyDeclared, binding)
      }
    }

    val ownBindsCount = node.bindsCallables.values.sumOf { it.size }
    val inheritedBindsCount = inheritedData.bindsCallables.size
    trace("Collect binds callables (own=$ownBindsCount, inh=$inheritedBindsCount)") {
      // Track IC lookups for all binds callables in one batch: hoists file-path resolution and
      // tracker-lock acquisition out of the per-callable loop.
      trace("Track IC for binds") {
        batchTrackForCallingDeclaration(node.sourceGraph) {
          for (candidate in bindsCallableCandidates) {
            val bindsCallable = candidate.callable
            trackFunctionCall(bindsCallable.function)
            trackFunctionCall(bindsCallable.callableMetadata.signatureFunction)
            trackClassLookup(bindsCallable.function.parentAsClass)
            trackClassLookup(bindsCallable.callableMetadata.signatureFunction.parentAsClass)
          }
        }
      }

      for ((bindsCallable, isLocallyDeclared) in bindsCallableCandidates) {
        if (bindsCallable in lowerPriorityDeclarations) {
          decisionCapture?.rejected(
            bindsCallable.typeKey,
            bindsCallable.resolveSourceDeclaration().first,
            BindingReason.LOWER_PRIORITY,
          )
          continue
        }

        val typeKey = bindsCallable.typeKey

        val isDynamic = bindsCallable.isDynamic

        // Skip non-dynamic bindings that have dynamic replacements
        if (!isDynamic && typeKey in node.dynamicTypeKeys) {
          decisionCapture?.rejected(
            typeKey,
            bindsCallable.resolveSourceDeclaration().first,
            BindingReason.DYNAMIC_REPLACEMENT,
          )
          continue
        }

        // A generic binds callable's key is a pattern, so it goes to the generic index.
        if (bindsCallable.isGeneric) {
          // The dynamic ones were registered before the provider loop.
          if (!isDynamic) {
            bindingLookup.registerGenericBindingCandidate(
              GenericBindingCandidate.Binds(bindsCallable, isLocallyDeclared, isDynamic = false),
            )
          }

          continue
        }

        // A dynamic generic provider that matches this key replaces the binding too.
        if (!isDynamic && bindingLookup.hasDynamicGenericBindingCandidateFor(typeKey)) {
          decisionCapture?.rejected(
            typeKey,
            bindsCallable.resolveSourceDeclaration().first,
            BindingReason.DYNAMIC_REPLACEMENT,
          )
          continue
        }

        // typeKey is already the transformed multibinding key
        val targetTypeKey = bindsCallable.typeKey
        val existingBinding = bindingLookup[targetTypeKey]

        if (isDynamic && existingBinding != null) {
          // Only clear existing if they are NOT dynamic
          // If existing bindings are also dynamic, keep them for duplicate detection
          val existingAreDynamic =
            when (existingBinding) {
              is Provided -> existingBinding.providerFactory.isDynamic
              is Alias -> existingBinding.bindsCallable?.isDynamic == true
              is ConstructorInjected -> existingBinding.explicitBinding?.isDynamic == true
              else -> false
            }
          if (!existingAreDynamic) {
            // Dynamic binding replaces non-dynamic existing bindings
            bindingLookup.clearBindings(targetTypeKey)
          }
        }

        val source = bindsCallable.source

        val binding =
          if (source == null) {
            trace("Resolve explicit constructor-injected binding") {
              bindingLookup.createExplicitConstructorInjectedBinding(bindsCallable)
            }
          } else {
            trace("Resolve binds alias binding") { bindsCallable.aliasBinding }
          }

        // Add the binding to the lookup (duplicates tracked as lists)
        putBinding(binding.typeKey, isLocallyDeclared = isLocallyDeclared, binding)
      }
    }

    if (!bindingLookup.hasNoGenericBindingCandidates) {
      bindingLookup.removeInheritedGenericCandidatesRedeclaredLocally()
    }

    // For graph extensions, use the original factory creator to reference source parameter
    // declarations
    val originalCreator = node.originalCreator ?: node.creator

    trace("Process creator params") {
      node.creator?.parameters?.regularParameters.orEmpty().forEach { creatorParam ->
        // Only expose the binding if it's a bound instance, extended graph, or target is a binding
        // container
        val shouldExposeBinding =
          creatorParam.isBindsInstance ||
            with(this@BindingGraphGenerator) {
              creatorParam.typeKey.type.rawTypeOrNull()?.isBindingContainer() == true
            }
        if (shouldExposeBinding) {
          val paramTypeKey = creatorParam.typeKey

          // Check if there's a dynamic replacement for this bound instance
          val hasDynamicReplacement = paramTypeKey in node.dynamicTypeKeys
          val isDynamic = creatorParam.ir?.origin == Origins.DynamicContainerParam

          if (isDynamic || !hasDynamicReplacement) {
            val declaration =
              originalCreator?.parametersByTypeKey?.get(paramTypeKey)?.ir ?: creatorParam.ir!!

            // Only add the bound instance if there's no dynamic replacement
            val binding =
              IrBinding.BoundInstance(
                parameter = creatorParam,
                reportableLocation = declaration,
                isGraphInput = true,
              )

            putBinding(binding.typeKey, isLocallyDeclared = true, binding)
            // Track as locally declared for unused key reporting
            bindingLookup.trackDeclaredKey(paramTypeKey)

            val rawType = creatorParam.type.rawType()
            // Add the original type too as an alias
            val regularGraph = rawType.sourceGraphIfMetroGraph
            if (regularGraph != rawType) {
              val keyType =
                regularGraph.symbol.typeWithArguments(
                  creatorParam.type.requireSimpleType(creatorParam.ir).arguments,
                )
              val typeKey = IrTypeKey(keyType)
              @Suppress("RETURN_VALUE_NOT_USED") superTypeToAlias.putIfAbsent(typeKey, paramTypeKey)
            }
          }
        }
      }
    }

    trace("Process binding containers") {
      for (bindingContainer in node.bindingContainers) {
        val typeKey = IrTypeKey(bindingContainer)

        val hasDynamicReplacement = typeKey in node.dynamicTypeKeys

        if (!hasDynamicReplacement) {
          val declaration =
            originalCreator?.parametersByTypeKey?.get(typeKey)?.ir ?: bindingContainer

          val irElement = node.annotationDeclaredBindingContainers[typeKey]
          val isGraphInput = irElement != null

          // Only add the bound instance if there's no dynamic replacement
          val binding =
            IrBinding.BoundInstance(
              typeKey = typeKey,
              nameHint = bindingContainer.name.asString(),
              irElement = irElement,
              reportableDeclaration = declaration,
              isGraphInput = isGraphInput,
            )
          putBinding(binding.typeKey, isLocallyDeclared = isGraphInput, binding)
          // Track as locally declared for unused key reporting (only if it's a graph input)
          if (isGraphInput) {
            bindingLookup.trackDeclaredKey(typeKey)
          }
        }
      }
    }

    fun registerMultibindsDeclaration(
      contextualTypeKey: IrContextualTypeKey,
      getter: IrSimpleFunction,
      multibinds: IrAnnotation,
      isLocallyDeclared: Boolean,
      sourceDeclaration: IrSimpleFunction =
        getter.originalDeclarationIfOverride() as IrSimpleFunction,
    ) {
      // This graph is level 0. A parent's level lets a closer whole-collection binding replace it.
      val depth =
        if (isLocallyDeclared) {
          0
        } else {
          inheritedData.multibindsDeclarationDepths[contextualTypeKey.typeKey]
        }

      // Register the @Multibinds declaration for lazy creation
      bindingLookup.registerMultibindsDeclaration(
        contextualTypeKey.typeKey,
        sourceDeclaration,
        multibinds,
        depth,
      )

      // Record an IC lookup
      trackClassLookup(node.sourceGraph, getter.propertyIfAccessorCompat.parentAsClass)
      trackFunctionCall(node.sourceGraph, getter)
    }

    trace("Process optional bindings") {
      val allOptionalKeys = buildMap {
        putAll(node.optionalKeys)
        putAll(inheritedData.optionalKeys)
      }

      // Register optional bindings for lazy creation (only when accessed)
      for ((optionalKey, callables) in allOptionalKeys) {
        for (callable in callables) {
          bindingLookup.registerOptionalBinding(optionalKey, callable)
        }
      }
    }

    trace("Create supertype aliases") {
      // Traverse all parent graph supertypes to create binding aliases as needed.
      // If it's a contributed graph, add an alias for the parent types since that's what
      // bindings will look for. i.e. LoggedInGraphImpl -> LoggedInGraph + supertypes
      // (Already collected in single pass via collectInheritedData)
      for ((parentTypeKey, aliasedTypeKey) in inheritedData.supertypeAliases) {
        @Suppress("RETURN_VALUE_NOT_USED")
        superTypeToAlias.putIfAbsent(parentTypeKey, aliasedTypeKey)
      }

      // Now that we've processed all supertypes/aliases
      for ((superTypeKey, aliasedType) in superTypeToAlias) {
        // We may have already added a `@Binds` declaration explicitly, this is ok!
        // We don't double-add if it's already in the lookup, which can be the case for graph nodes
        // TODO warning?
        if (superTypeKey !in bindingLookup && superTypeKey !in node.dynamicTypeKeys) {
          val binding = IrBinding.Alias(superTypeKey, aliasedType, null, Parameters.empty())
          putBinding(binding.typeKey, isLocallyDeclared = false, binding)
        }
      }
    }

    for (callback in node.lifecycleCallbacks) {
      for (parameter in callback.parameters) {
        graph.addLifecycleRoot(callback, parameter)
      }
    }

    trace("Process accessors") {
      val accessorsToAdd = buildList {
        addAll(node.accessors)
        // Pass down @Multibinds declarations in the same way we do for multibinding providers
        // (Already collected in single pass via collectInheritedData)
        addAll(inheritedData.multibindingAccessors)
      }

      val ownAccessorCount = node.accessors.size
      for ((index, accessor) in accessorsToAdd.withIndex()) {
        val (contextualTypeKey, getter, _) = accessor
        val multibinds = getter.annotations.multibinds
        val isMultibindingDeclaration = multibinds != null

        if (isMultibindingDeclaration) {
          graph.addAccessor(
            accessor,
            IrBindingStack.Entry.requestedAt(contextualTypeKey, getter.ir),
          )
          registerMultibindsDeclaration(
            contextualTypeKey,
            getter.ir,
            multibinds,
            isLocallyDeclared = index < ownAccessorCount,
          )
        } else {
          graph.addAccessor(
            accessor,
            IrBindingStack.Entry.requestedAt(contextualTypeKey, getter.ir),
          )
        }
      }
    }

    // Register accessors first so a generated mirror cannot replace their source locations.
    trace("Process multibindings") {
      val allMultibindsCallables = buildList {
        addAll(node.multibindsCallables)
        addAll(inheritedData.multibindsCallables)
      }

      allMultibindsCallables.forEach { multibindsCallable ->
        // Track IC lookups but don't add bindings yet - they'll be added lazily
        trackFunctionCall(node.sourceGraph, multibindsCallable.function)
        trackClassLookup(
          node.sourceGraph,
          multibindsCallable.function.propertyIfAccessorCompat.parentAsClass,
        )

        val contextKey = IrContextualTypeKey(multibindsCallable.typeKey)
        registerMultibindsDeclaration(
          contextKey,
          multibindsCallable.callableMetadata.signatureFunction,
          multibindsCallable.callableMetadata.annotations.multibinds!!,
          isLocallyDeclared = multibindsCallable in node.multibindsCallables,
          sourceDeclaration =
            multibindsCallable.callableMetadata.function.originalDeclarationIfOverride()
              as IrSimpleFunction,
        )
      }
    }

    trace("Process extensions") {
      for ((key, accessors) in node.graphExtensions) {
        accessors.forEach { accessor ->
          val shouldAddBinding =
            accessor.isFactory &&
              // It's allowed to specify multiple accessors for the same factory
              accessor.key.typeKey !in bindingLookup &&
              // Don't add a binding if the graph itself implements the factory
              accessor.key.typeKey.classId !in node.supertypeClassIds &&
              // Don't add a binding if there's a dynamic replacement
              accessor.key.typeKey !in node.dynamicTypeKeys

          if (shouldAddBinding) {
            val parent = node.metroGraphOrFail
            val binding =
              IrBinding.GraphExtensionFactory(
                typeKey = accessor.key.typeKey,
                extensionTypeKey = key,
                parent = parent,
                parentKey =
                  IrTypeKey(parent.symbol.starProjectedType, parent.qualifierAnnotation()),
                accessor = accessor.accessor.ir,
              )
            putBinding(binding.typeKey, false, binding)
          }
        }
      }
    }

    trace("Process included graph nodes") {
      // Add bindings from graph dependencies
      // TODO dedupe this allDependencies iteration with graph gen
      // TODO try to make accessors in this single-pass
      // Only add it if it's a directly included node. Indirect will be propagated by metro
      // accessors
      for ((depNodeKey, depNode) in node.includedGraphNodes) {
        // Only add accessors for included types
        depNode.accessors.forEach { (contextualTypeKey, getter, _) ->
          // Add a ref to the included graph if not already present
          if (depNodeKey !in bindingLookup) {
            val declaration =
              originalCreator?.parametersByTypeKey?.get(depNodeKey)?.ir ?: depNode.sourceGraph

            val binding =
              IrBinding.BoundInstance(
                depNodeKey,
                "${depNode.sourceGraph.name}Provider",
                declaration,
                isGraphInput = true,
                isIncludes = true,
              )
            putBinding(binding.typeKey, isLocallyDeclared = true, binding)
            // Track as locally declared for unused key reporting
            bindingLookup.trackDeclaredKey(depNodeKey)
          }

          val irGetter = getter.ir
          val parentClass = irGetter.parentAsClass
          val getterToUse =
            if (
              irGetter.overriddenSymbols.isNotEmpty() &&
                parentClass.sourceGraphIfMetroGraph != parentClass
            ) {
              // Use the original graph decl so we don't tie this invocation to any impls
              // specifically
              irGetter.overriddenSymbolsSequence().firstOrNull()?.owner
                ?: run { reportCompilerBug("${irGetter.dumpKotlinLike()} overrides nothing") }
            } else {
              irGetter
            }

          val binding =
            IrBinding.GraphDependency(
              ownerKey = depNodeKey,
              graph = depNode.sourceGraph,
              getter = getterToUse,
              typeKey = contextualTypeKey.typeKey,
              contextualTypeKey = contextualTypeKey,
            )
          putBinding(binding.typeKey, isLocallyDeclared = true, binding)
          // Record a lookup for IC
          trackFunctionCall(node.sourceGraph, irGetter)
          trackFunctionCall(node.sourceGraph, getterToUse)
        }
      }
    }

    // Parent context keys that this graph declares itself. These are override candidates.
    val parentContextOverrideKeys = mutableListOf<IrTypeKey>()

    // Add scoped accessors from directly known parent bindings
    // Only present if this is a contributed graph
    val isGraphExtension = node.sourceGraph.origin == Origins.GeneratedGraphExtension
    if (isGraphExtension) {
      trace("Process inherited bindings") {
        if (parentContext == null) {
          reportCompilerBug("No parent bindings found for graph extension ${node.sourceGraph.name}")
        }

        val parentKeysByClass = mutableMapOf<IrClass, IrTypeKey>()
        for ((parentKey, parentNode) in node.allParentGraphs) {
          trace("Process parent ${parentNode.metroGraphOrFail.name}") {
            val parentNodeClass = parentNode.sourceGraph.metroGraphOrFail

            parentKeysByClass[parentNodeClass] = parentKey

            // Add bindings for the parent itself as a field reference
            val token =
              if (parentNode === node.parentGraph) {
                parentContext.mark(parentKey)
              } else {
                parentContext.findToken(parentKey)
              }
            if (token == null) {
              reportCompilerBug("Missing parent key $parentKey")
            }
            val binding =
              IrBinding.BoundInstance(
                typeKey = parentKey,
                nameHint = "parent",
                reportableDeclaration = parentNode.sourceGraph,
                token = token,
              )
            putBinding(binding.typeKey, isLocallyDeclared = false, binding)

            // Add the original type too as an alias
            val regularGraph = parentNode.sourceGraph.sourceGraphIfMetroGraph
            if (regularGraph != parentNode.sourceGraph) {
              val keyType =
                regularGraph.symbol.typeWithArguments(
                  parentNode.typeKey.type.requireSimpleType().arguments,
                )
              val typeKey = IrTypeKey(keyType)
              @Suppress("RETURN_VALUE_NOT_USED") superTypeToAlias.putIfAbsent(typeKey, parentKey)
            }
          }
        }

        trace("Add bindings from parent context") {
          for (key in parentContext.availableKeys()) {
            // Graph extensions that are scoped instances _in_ their parents may show up here, so we
            // check and continue if we see them
            if (key == node.typeKey) continue
            if (key == node.metroGraph?.generatedGraphExtensionData?.typeKey) continue
            // Use bindingLookup as the source of truth. graph.findBinding() only reflects keys
            // added through graph.addBinding(), which is disabled when full graph validation is
            // off.
            if (key in bindingLookup) {
              // If we already have a binding provisioned in this scenario, ignore the parent's
              // version. Only keys the child declares can override. The lookup also holds keys
              // like supertype aliases and injectors.
              val isDeclaredOverride = key in node.directlyProvidedKeys
              if (tracksParentBindingOverrides && isDeclaredOverride) {
                parentContextOverrideKeys += key
              }
              continue
            }

            // If this key is a multibinding contribution (has @MultibindingElement qualifier),
            // register it so the child's multibinding will include this parent contribution
            if (key.multibindingKeyData != null) {
              bindingLookup.registerMultibindingContributionByBindingId(key)
            }

            // Register a lazy parent key that will only call mark() when actually used
            bindingLookup.addLazyParentKey(key) {
              val token = parentContext.mark(key) ?: reportCompilerBug("Missing parent key $key")

              // IC tracking will be done during generation when the actual property is resolved

              if (key == token.ownerGraphKey) {
                // Add bindings for the parent itself as a field reference
                IrBinding.BoundInstance(
                  typeKey = key,
                  nameHint = "parent",
                  reportableDeclaration = null, // will be available during generation
                  token = token,
                )
              } else {
                IrBinding.GraphDependency(
                  ownerKey = token.ownerGraphKey,
                  graph = node.sourceGraph,
                  token = token,
                  typeKey = key,
                )
              }
            }
          }
        }
      }
    }

    if (tracksParentBindingOverrides) {
      trace("Resolve parent binding overrides") {
        val overrides =
          ParentBindingOverrideResolver(metroContext, node, lowerPriorityDeclarations)
            .resolve(inheritedData.overriddenBindings, parentContextOverrideKeys)
        graph.addParentBindingOverrides(overrides)
      }
    }

    return graph
  }

  /**
   * Selects individual contributed aliases and providers before either kind enters BindingLookup.
   *
   * Multibinding registration is eager, so dropping an element after registration would still leave
   * its synthetic element key in the graph. Keep implementation classes, set elements, authored
   * multibindings, and synthetic scoped providers available by selecting only their actual
   * conflicting contributed declarations.
   */
  private fun lowerPriorityContributionDeclarations(
    providerCandidates: List<ProviderFactoryCandidate>,
    bindsCandidates: List<BindsCallableCandidate>,
  ): Set<Any> {
    if (providerCandidates.size + bindsCandidates.size < 2) return emptySet()

    val priorityProcessing = IrPriorityProcessing(boundTypeResolver)
    val priorityCandidates = buildList {
      for (candidate in providerCandidates) {
        candidate.priorityCandidate(priorityProcessing)?.let(::add)
      }
      for (candidate in bindsCandidates) {
        candidate.priorityCandidate(priorityProcessing)?.let(::add)
      }
    }
    if (priorityCandidates.size < 2) return emptySet()

    val lowerPriorityCandidates =
      computeLowerPriorityContributions(
        bindings = priorityCandidates,
        conflictKeySelector = PriorityCandidate::conflictKey,
        prioritySelector = PriorityCandidate::priority,
      )
    if (lowerPriorityCandidates.isEmpty()) return emptySet()

    return lowerPriorityCandidates.mapTo(mutableSetOf()) { it.declaration }
  }

  /** Resolves generated providers through their existing contribution-provider `@Origin`. */
  private fun ProviderFactoryCandidate.priorityCandidate(
    priorityProcessing: IrPriorityProcessing,
  ): PriorityCandidate? {
    val providerFactory = factory
    if (providerFactory.isDynamic || providerFactory.typeKey in node.dynamicTypeKeys) return null

    val contributionContainer = providerFactory.function.parentClassOrNull ?: return null
    val originAnnotation =
      contributionContainer.getAnnotation(Symbols.ClassIds.metroOrigin.asSingleFqName())
        ?: return null
    val isGeneratedContributionProvider =
      originAnnotation.originContextOrNull() ==
        Symbols.StringNames.CONTRIBUTION_PROVIDER_ORIGIN_CONTEXT
    if (!isGeneratedContributionProvider) return null

    // Binary provider stubs already resolve internal origins into realDeclaration. Source
    // providers instead retain their function there, so resolve the container's origin instead.
    val resolvedOrigin = providerFactory.realDeclaration as? IrClass
    val contributingType =
      if (resolvedOrigin != null) {
        resolvedOrigin
      } else {
        val originClassId = originAnnotation.originOrNull() ?: return null
        contributionContainer.lookupClass(originClassId)?.owner ?: return null
      }
    val contributionScope = contributionContainer.contributionScope() ?: return null

    return priorityCandidate(
      declaration = providerFactory,
      contributingType = contributingType,
      transformedTypeKey = providerFactory.typeKey,
      boundTypeKey = providerFactory.rawTypeKey,
      contributionScope = contributionScope,
      mapKey = providerFactory.annotations.mapKey,
      isLocallyDeclared = isLocallyDeclared,
      priorityProcessing = priorityProcessing,
    )
  }

  /** Resolves generated aliases through their original contributed `@Binds` declaration. */
  private fun BindsCallableCandidate.priorityCandidate(
    priorityProcessing: IrPriorityProcessing,
  ): PriorityCandidate? {
    val bindsCallable = callable
    if (bindsCallable.isDynamic || bindsCallable.typeKey in node.dynamicTypeKeys) return null

    val (sourceDeclaration, isContributed) = bindsCallable.resolveSourceDeclaration()
    if (!isContributed) return null
    val contributingType = sourceDeclaration as? IrClass ?: return null

    val sourceFunction =
      bindsCallable.function.overriddenSymbolsSequence().lastOrNull()?.owner
        ?: bindsCallable.function
    val contributionContainer = sourceFunction.parentClassOrNull ?: return null
    val contributionScope = contributionContainer.contributionScope() ?: return null

    return priorityCandidate(
      declaration = bindsCallable,
      contributingType = contributingType,
      transformedTypeKey = bindsCallable.typeKey,
      boundTypeKey = bindsCallable.rawTarget,
      contributionScope = contributionScope,
      mapKey = bindsCallable.callableMetadata.annotations.mapKey,
      isLocallyDeclared = isLocallyDeclared,
      priorityProcessing = priorityProcessing,
    )
  }

  private fun priorityCandidate(
    declaration: Any,
    contributingType: IrClass,
    transformedTypeKey: IrTypeKey,
    boundTypeKey: IrTypeKey,
    contributionScope: ClassId,
    mapKey: IrAnnotation?,
    isLocallyDeclared: Boolean,
    priorityProcessing: IrPriorityProcessing,
  ): PriorityCandidate? {
    val kind =
      when {
        mapKey != null -> PriorityKind.MAP
        transformedTypeKey.multibindingKeyData != null -> return null
        else -> PriorityKind.BINDING
      }
    val bindingConflictKey =
      when (kind) {
        PriorityKind.BINDING -> boundTypeKey
        PriorityKind.MAP -> transformedTypeKey.multibindingBindingId ?: return null
      }

    // Primary and additional scopes on one graph compete together. Inherited parent scopes belong
    // to their own graph level and must never suppress an extension's local contributions.
    val owningGraph =
      if (isLocallyDeclared) {
        node.sourceGraph
      } else {
        node.allParentGraphs.values
          .firstOrNull { contributionScope in it.aggregationScopes }
          ?.sourceGraph ?: return null
      }

    val priority =
      priorityProcessing.priorityFor(
        contributingType = contributingType,
        boundTypeKey = boundTypeKey,
        contributionScope = contributionScope,
        kind = kind,
        mapKey = mapKey,
      ) ?: return null

    return PriorityCandidate(
      declaration = declaration,
      conflictKey = PriorityConflictKey(owningGraph, bindingConflictKey, mapKey),
      priority = priority,
    )
  }

  private fun IrClass.contributionScope(): ClassId? {
    val contributionAnnotation = findAnnotations(Symbols.ClassIds.metroContribution).singleOrNull()
    return contributionAnnotation?.scopeOrNull()
  }

  /** Collects all inherited data from parent nodes in a single pass. */
  private fun collectInheritedData(node: GraphNode.Local): InheritedGraphData {
    val parentSourceGraph = node.parentGraph?.sourceGraph
    val raw =
      if (parentSourceGraph != null) {
        bindingLookupCache.getOrPutRawInheritedGraphData(parentSourceGraph) {
          computeRawInheritedGraphData(node)
        }
      } else {
        // No parent: compute (will be empty fast-path) without caching.
        computeRawInheritedGraphData(node)
      }
    decisionCapture?.include(raw.rejectedCandidates)
    return raw.applyDirectlyProvidedFilter(
      directlyProvidedKeys = node.directlyProvidedKeys,
      decisionCapture = decisionCapture,
      trackOverrides = tracksParentBindingOverrides,
    )
  }

  /**
   * Aggregates parent-chain data with all parent-only filters applied (graph-private exclusions,
   * scoped exclusions, intra-chain dedup). The per-child `directlyProvidedKeys` filter is applied
   * later in [RawInheritedGraphData.applyDirectlyProvidedFilter] so siblings can reuse this.
   */
  private fun computeRawInheritedGraphData(node: GraphNode.Local): RawInheritedGraphData {
    val rejectedCandidates =
      if (decisionCapture != null) mutableListOf<RejectedBindingDecision>() else null
    val providerFactories = mutableListOf<RawProviderFactoryEntry>()
    val providerFactoryKeys = mutableSetOf<IrTypeKey>()
    val bindsCallableKeys = mutableSetOf<IrTypeKey>()
    val bindsCallables = mutableListOf<RawBindsCallableEntry>()
    val multibindsCallables = mutableSetOf<MultibindsCallable>()
    val optionalKeys = mutableMapOf<IrTypeKey, MutableSet<BindsOptionalOfCallable>>()
    val supertypeAliases = mutableMapOf<IrTypeKey, IrTypeKey>()
    val multibindingAccessors = mutableListOf<GraphAccessor>()
    // Generic candidates from closer parents. Parents iterate nearest first.
    val closerGenericCandidates = mutableListOf<GenericBindingCandidate>()
    // The nearest parent level that declares each key. 1 is the direct parent.
    val keyDepths = mutableMapOf<IrTypeKey, Int>()
    val multibindsDeclarationDepths = mutableMapOf<IrTypeKey, Int>()
    var depth = 0

    for ((typeKey, extendedNode) in node.allParentGraphs) {
      depth++
      val isDynamicParent =
        extendedNode is GraphNode.Local && extendedNode.dynamicTypeKeys.isNotEmpty()

      // Graph-private keys aren't visible to child graphs, so they don't count as declared here.
      for (key in extendedNode.directlyProvidedKeys) {
        if (key !in extendedNode.graphPrivateKeys) {
          keyDepths.putIfAbsent(key, depth)
        }
      }

      // Candidates on one level don't shadow each other, so they join the closer list afterward.
      val levelGenericCandidates = mutableListOf<GenericBindingCandidate>()

      val alreadyCollectedKeys = providerFactoryKeys + bindsCallableKeys

      // Collect provider factories (non-scoped, not already collected from a closer parent).
      // Skip @GraphPrivate factories — private contributions should not leak to child graphs.
      // Dynamic parent bindings take precedence over keys collected up-chain so they can override.
      for ((key, factories) in extendedNode.providerFactories) {
        if (
          key in alreadyCollectedKeys && !(isDynamicParent && key in extendedNode.dynamicTypeKeys)
        ) {
          if (rejectedCandidates != null) {
            for (factory in factories) {
              rejectedCandidates +=
                RejectedBindingDecision(
                  key,
                  factory.realDeclaration as? IrDeclarationWithName ?: factory.function,
                  BindingReason.OVERRIDDEN,
                  extendedNode.typeKey,
                )
            }
          }
          continue
        }
        for (factory in factories) {
          if (key in extendedNode.graphPrivateKeys) {
            rejectedCandidates?.add(
              RejectedBindingDecision(
                key,
                factory.realDeclaration as? IrDeclarationWithName ?: factory.function,
                BindingReason.PRIVATE_TO_GRAPH,
                extendedNode.typeKey,
              ),
            )
            continue
          }

          val isDynamicInParent = isDynamicParent && key in extendedNode.dynamicTypeKeys
          if (factory is ProviderFactory.Metro && factory.isGeneric) {
            // Generic providers are inherited even when scoped. A child resolves each scoped
            // derived key through the ancestor that owns the scope.
            val candidate =
              GenericBindingCandidate.Provider(
                factory,
                isLocallyDeclared = false,
                isDynamic = isDynamicInParent,
              )

            // A dynamic candidate replaces a closer parent's, so it's never hidden.
            val isHiddenByCloserParent =
              !isDynamicInParent &&
                closerGenericCandidates.any { it.isAlphaEquivalentTo(candidate) }
            if (isHiddenByCloserParent) {
              continue
            }

            levelGenericCandidates += candidate
            providerFactories.add(
              RawProviderFactoryEntry(key, typeKey, factory, isDynamicInParent),
            )
            providerFactoryKeys.add(key)
          } else if (factory.annotations.isScoped) {
            // Scoped parent bindings live on the graph that owns their scope, but they still
            // shadow farther ancestor bindings for the same key. Graph extensions resolve them
            // through the parent context instead of inheriting the factory directly.
            providerFactoryKeys.add(key)
          } else {
            providerFactories.add(
              RawProviderFactoryEntry(key, typeKey, factory, isDynamicInParent),
            )
            providerFactoryKeys.add(key)
          }
        }
      }

      // Collect binds callables.
      // Private result keys aren't visible to child graphs.
      // Public binds of private sources are resolved through the parent context.
      // Dynamic parent bindings take precedence over keys collected up-chain.
      for ((key, callables) in extendedNode.bindsCallables) {
        if (
          key in alreadyCollectedKeys && !(isDynamicParent && key in extendedNode.dynamicTypeKeys)
        ) {
          if (rejectedCandidates != null) {
            for (callable in callables) {
              rejectedCandidates +=
                RejectedBindingDecision(
                  key,
                  callable.resolveSourceDeclaration().first,
                  BindingReason.OVERRIDDEN,
                  extendedNode.typeKey,
                )
            }
          }
          continue
        }
        for (callable in callables) {
          val source = callable.source
          val isPrivateBinding = key in extendedNode.graphPrivateKeys
          val isPrivateSource = source != null && source in extendedNode.graphPrivateKeys
          if (isPrivateBinding || isPrivateSource) {
            rejectedCandidates?.add(
              RejectedBindingDecision(
                key,
                callable.resolveSourceDeclaration().first,
                BindingReason.PRIVATE_TO_GRAPH,
                extendedNode.typeKey,
              ),
            )
            continue
          }
          val isDynamicInParent = isDynamicParent && key in extendedNode.dynamicTypeKeys

          if (callable.isGeneric) {
            val candidate =
              GenericBindingCandidate.Binds(
                callable,
                isLocallyDeclared = false,
                isDynamic = isDynamicInParent,
              )

            // A dynamic candidate replaces a closer parent's, so it's never hidden.
            val isHiddenByCloserParent =
              !isDynamicInParent &&
                closerGenericCandidates.any { it.isAlphaEquivalentTo(candidate) }
            if (isHiddenByCloserParent) {
              continue
            }

            levelGenericCandidates += candidate
          }

          bindsCallableKeys.add(key)
          bindsCallables.add(RawBindsCallableEntry(key, typeKey, callable, isDynamicInParent))
        }
      }

      // A closer parent's generic candidates shadow alpha-equivalent ones from farther ancestors.
      closerGenericCandidates += levelGenericCandidates

      // Collect multibinds callables.
      for (callable in extendedNode.multibindsCallables) {
        if (callable.typeKey in extendedNode.graphPrivateKeys) continue
        multibindsCallables.add(callable)
        multibindsDeclarationDepths.putIfAbsent(callable.typeKey, depth)
      }

      // Collect optional keys.
      for ((optKey, callables) in extendedNode.optionalKeys) {
        for (callable in callables) {
          if (callable.callableMetadata.annotations.isGraphPrivate) continue
          optionalKeys.getOrPut(optKey) { mutableSetOf() }.add(callable)
        }
      }

      // Collect supertype aliases for parent graphs.
      for (superType in extendedNode.supertypes) {
        // Skip synthetic chunk interfaces, see Iterate supertypes above.
        if (superType.rawTypeOrNull()?.origin == Origins.ContributionSupertypeChunk) {
          continue
        }
        val parentTypeKey = IrTypeKey(superType)
        if (parentTypeKey != typeKey) {
          @Suppress("RETURN_VALUE_NOT_USED") supertypeAliases.putIfAbsent(parentTypeKey, typeKey)
        }
      }

      // Collect multibinding accessors.
      for (accessor in extendedNode.accessors) {
        if (accessor.contextKey.typeKey in extendedNode.graphPrivateKeys) continue
        if (accessor.metroFunction.annotations.isMultibinds) {
          multibindsDeclarationDepths.putIfAbsent(accessor.contextKey.typeKey, depth)
          val function = accessor.metroFunction.ir
          val property = function.correspondingPropertySymbol?.owner
          val declaration = (property ?: function).originalDeclarationIfOverride()
          multibindingAccessors.add(
            accessor.copy(
              declaringGraph = extendedNode.sourceGraph.kotlinFqName.asString(),
              declaringType = declaration.parentAsClass.kotlinFqName.asString(),
              origin = declaration.renderSourceLocation(short = true),
            ),
          )
        }
      }
    }

    return RawInheritedGraphData(
      providerFactories = providerFactories,
      bindsCallables = bindsCallables,
      multibindsCallables = multibindsCallables,
      optionalKeys = optionalKeys,
      supertypeAliases = supertypeAliases,
      multibindingAccessors = multibindingAccessors,
      keyDepths = keyDepths,
      multibindsDeclarationDepths = multibindsDeclarationDepths,
      rejectedCandidates = rejectedCandidates.orEmpty(),
    )
  }
}

/**
 * Pre-aggregated parent-chain data with all parent-only filters applied. Siblings sharing the same
 * direct parent get the same value via [BindingLookupCache.getOrPutRawInheritedGraphData].
 */
private class RawInheritedGraphData(
  val providerFactories: List<RawProviderFactoryEntry>,
  val bindsCallables: List<RawBindsCallableEntry>,
  val multibindsCallables: Set<MultibindsCallable>,
  val optionalKeys: Map<IrTypeKey, Set<BindsOptionalOfCallable>>,
  val supertypeAliases: Map<IrTypeKey, IrTypeKey>,
  val multibindingAccessors: List<GraphAccessor>,
  val keyDepths: Map<IrTypeKey, Int>,
  val multibindsDeclarationDepths: Map<IrTypeKey, Int>,
  val rejectedCandidates: List<RejectedBindingDecision>,
) {
  /**
   * Drops inherited entries that the child declares itself. Pass [trackOverrides] to record each
   * dropped declaration with its owner in [InheritedGraphData.overriddenBindings].
   */
  fun applyDirectlyProvidedFilter(
    directlyProvidedKeys: Set<IrTypeKey>,
    decisionCapture: BindingDecisionCapture?,
    trackOverrides: Boolean,
  ): InheritedGraphData {
    val outProviderFactories = mutableSetOf<Pair<IrTypeKey, ProviderFactory>>()
    val outBindsCallables = mutableListOf<Pair<IrTypeKey, BindsCallable>>()
    val overriddenBindings = mutableListOf<InheritedBindingOverride>()
    for ((key, ownerKey, factory, isDynamicInParent) in providerFactories) {
      if (isDynamicInParent || key !in directlyProvidedKeys) {
        outProviderFactories.add(key to factory)
      } else {
        decisionCapture?.rejected(
          key,
          factory.realDeclaration as? IrDeclarationWithName ?: factory.function,
          BindingReason.OVERRIDDEN,
        )
        if (trackOverrides) {
          overriddenBindings +=
            InheritedBindingOverride(key, ownerKey, GraphBindingDeclaration.Provider(factory))
        }
      }
    }
    for ((key, ownerKey, callable, isDynamicInParent) in bindsCallables) {
      if (isDynamicInParent || key !in directlyProvidedKeys) {
        outBindsCallables.add(key to callable)
      } else {
        decisionCapture?.rejected(
          key,
          callable.resolveSourceDeclaration().first,
          BindingReason.OVERRIDDEN,
        )
        if (trackOverrides) {
          overriddenBindings +=
            InheritedBindingOverride(key, ownerKey, GraphBindingDeclaration.Binds(callable))
        }
      }
    }
    return InheritedGraphData(
      providerFactories = outProviderFactories,
      bindsCallables = outBindsCallables,
      multibindsCallables = multibindsCallables,
      optionalKeys = optionalKeys,
      supertypeAliases = supertypeAliases,
      multibindingAccessors = multibindingAccessors,
      keyDepths = keyDepths,
      multibindsDeclarationDepths = multibindsDeclarationDepths,
      overriddenBindings = overriddenBindings,
    )
  }
}

private data class RawProviderFactoryEntry(
  val key: IrTypeKey,
  /** The key of the ancestor graph that declares [factory]. */
  val ownerKey: IrTypeKey,
  val factory: ProviderFactory,
  val isDynamicInParent: Boolean,
)

private data class RawBindsCallableEntry(
  val key: IrTypeKey,
  /** The key of the ancestor graph that declares [callable]. */
  val ownerKey: IrTypeKey,
  val callable: BindsCallable,
  val isDynamicInParent: Boolean,
)

private data class ProviderFactoryCandidate(
  val factory: ProviderFactory,
  val isLocallyDeclared: Boolean,
)

private data class BindsCallableCandidate(
  val callable: BindsCallable,
  val isLocallyDeclared: Boolean,
)

private data class PriorityCandidate(
  val declaration: Any,
  val conflictKey: PriorityConflictKey,
  val priority: Int,
)

private data class PriorityConflictKey(
  val owningGraph: IrClass,
  val bindingKey: Any,
  val mapKey: IrAnnotation?,
)

/**
 * Data collected from parent nodes in a single pass. Avoids multiple iterations over
 * allParentGraphs.
 */
private data class InheritedGraphData(
  val providerFactories: Set<Pair<IrTypeKey, ProviderFactory>>,
  val bindsCallables: List<Pair<IrTypeKey, BindsCallable>>,
  val multibindsCallables: Set<MultibindsCallable>,
  val optionalKeys: Map<IrTypeKey, Set<BindsOptionalOfCallable>>,
  val supertypeAliases: Map<IrTypeKey, IrTypeKey>,
  val multibindingAccessors: List<GraphAccessor>,
  /** The nearest parent level that declares each key. 1 is the parent. */
  val keyDepths: Map<IrTypeKey, Int>,
  val multibindsDeclarationDepths: Map<IrTypeKey, Int>,
  /** Inherited declarations dropped because the child declares the same key. */
  val overriddenBindings: List<InheritedBindingOverride>,
)
