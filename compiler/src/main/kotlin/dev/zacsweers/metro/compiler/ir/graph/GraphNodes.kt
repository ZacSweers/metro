// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import androidx.collection.MutableScatterMap
import dev.zacsweers.metro.compiler.BitFieldBuilder
import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.diagnostics.DiagnosticHeadlines
import dev.zacsweers.metro.compiler.diagnostics.DiagnosticSection
import dev.zacsweers.metro.compiler.diagnostics.LocatedItem
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnostic
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnosticId
import dev.zacsweers.metro.compiler.diagnostics.MetroSeverity
import dev.zacsweers.metro.compiler.diagnostics.Note
import dev.zacsweers.metro.compiler.diagnostics.Style
import dev.zacsweers.metro.compiler.diagnostics.buildText
import dev.zacsweers.metro.compiler.diagnostics.factory
import dev.zacsweers.metro.compiler.diagnostics.textOf
import dev.zacsweers.metro.compiler.exitProcessing
import dev.zacsweers.metro.compiler.expectAs
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics
import dev.zacsweers.metro.compiler.getAndAdd
import dev.zacsweers.metro.compiler.getOrInit
import dev.zacsweers.metro.compiler.getValue
import dev.zacsweers.metro.compiler.graph.GraphLifecyclePhase
import dev.zacsweers.metro.compiler.graph.LifecycleDiagnosticMessages
import dev.zacsweers.metro.compiler.graph.SuspendDiagnosticMessages
import dev.zacsweers.metro.compiler.graph.toTraceSection
import dev.zacsweers.metro.compiler.graph.withEntry
import dev.zacsweers.metro.compiler.ir.AssistedFactoryFunction.Companion.toAssistedFactoryFunction
import dev.zacsweers.metro.compiler.ir.BindingContainer
import dev.zacsweers.metro.compiler.ir.BindsCallable
import dev.zacsweers.metro.compiler.ir.BindsOptionalOfCallable
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrBindingContainerCallable
import dev.zacsweers.metro.compiler.ir.IrBindingContainerResolver
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrContributionMerger
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MetroDeclarations
import dev.zacsweers.metro.compiler.ir.MetroSimpleFunction
import dev.zacsweers.metro.compiler.ir.MultibindsCallable
import dev.zacsweers.metro.compiler.ir.ProviderFactory
import dev.zacsweers.metro.compiler.ir.allCallableMembers
import dev.zacsweers.metro.compiler.ir.annotationClass
import dev.zacsweers.metro.compiler.ir.annotationsCompat
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.assistedParameterKeys
import dev.zacsweers.metro.compiler.ir.bindingContainerClasses
import dev.zacsweers.metro.compiler.ir.classReferenceArgument
import dev.zacsweers.metro.compiler.ir.classReferenceArrayArgument
import dev.zacsweers.metro.compiler.ir.contextParameters
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.deepRemapperFor
import dev.zacsweers.metro.compiler.ir.excludedClasses
import dev.zacsweers.metro.compiler.ir.extensionReceiverParameterCompat
import dev.zacsweers.metro.compiler.ir.findAssistedInjectConstructorOrNull
import dev.zacsweers.metro.compiler.ir.findInjectableConstructor
import dev.zacsweers.metro.compiler.ir.graph.reporting.contributionDecisions
import dev.zacsweers.metro.compiler.ir.implementsAny
import dev.zacsweers.metro.compiler.ir.isAccessorCandidate
import dev.zacsweers.metro.compiler.ir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.ir.isBindingContainer
import dev.zacsweers.metro.compiler.ir.isCompilerIntrinsicOrAny
import dev.zacsweers.metro.compiler.ir.isExternalParent
import dev.zacsweers.metro.compiler.ir.linkDeclarationsInCompilation
import dev.zacsweers.metro.compiler.ir.metroAnnotationsOf
import dev.zacsweers.metro.compiler.ir.metroFunctionOf
import dev.zacsweers.metro.compiler.ir.metroGraphOrFail
import dev.zacsweers.metro.compiler.ir.metroGraphOrNull
import dev.zacsweers.metro.compiler.ir.metroMetadata
import dev.zacsweers.metro.compiler.ir.overriddenSymbolsSequence
import dev.zacsweers.metro.compiler.ir.padForConsole
import dev.zacsweers.metro.compiler.ir.parameters.Parameter
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import dev.zacsweers.metro.compiler.ir.parameters.wrapInMembersInjector
import dev.zacsweers.metro.compiler.ir.qualifierAnnotation
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.render
import dev.zacsweers.metro.compiler.ir.reportCompat
import dev.zacsweers.metro.compiler.ir.scopeAnnotations
import dev.zacsweers.metro.compiler.ir.singleAbstractFunction
import dev.zacsweers.metro.compiler.ir.sourceGraphIfMetroGraph
import dev.zacsweers.metro.compiler.ir.supertypes
import dev.zacsweers.metro.compiler.ir.trackClassLookup
import dev.zacsweers.metro.compiler.ir.usesKlib
import dev.zacsweers.metro.compiler.ir.writeDiagnostic
import dev.zacsweers.metro.compiler.isPlatformType
import dev.zacsweers.metro.compiler.isSyntheticGeneratedGraph
import dev.zacsweers.metro.compiler.mapNotNullToSet
import dev.zacsweers.metro.compiler.mapToSetWithDupes
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.symbols.Symbols
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import java.util.EnumSet
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrOverridableDeclaration
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.isUnit
import org.jetbrains.kotlin.ir.types.starProjectedType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.callableId
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.isPropertyAccessor
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.parentClassOrNull
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.resolveFakeOverrideMaybeAbstract
import org.jetbrains.kotlin.name.ClassId

internal class GraphNodes(
  metroContext: IrMetroContext,
  private val metroDeclarations: MetroDeclarations,
  private val bindingContainerResolver: IrBindingContainerResolver,
  private val contributionMerger: IrContributionMerger,
) : IrMetroContext by metroContext {

  // Source declarations are indexed on the main compiler thread.
  private val graphNodesByClass = MutableScatterMap<ClassId, GraphNode>()

  operator fun get(classId: ClassId) = graphNodesByClass[classId]

  fun requirePreviouslyComputed(classId: ClassId) = graphNodesByClass.getValue(classId)

  context(traceScope: TraceScope)
  fun getOrComputeNode(
    graphDeclaration: IrClass,
    bindingStack: IrBindingStack,
    diagnosticTag: String,
    metroGraph: IrClass? = null,
    dependencyGraphAnno: IrConstructorCall? = null,
  ): GraphNode {
    if (!graphDeclaration.origin.isSyntheticGeneratedGraph) {
      val sourceGraph = graphDeclaration.sourceGraphIfMetroGraph
      if (sourceGraph != graphDeclaration) {
        return getOrComputeNode(
          sourceGraph,
          bindingStack,
          diagnosticTag,
          metroGraph,
          dependencyGraphAnno,
        )
      }
    }

    val graphClassId = graphDeclaration.classIdOrFail

    graphNodesByClass[graphClassId]?.let {
      return it
    }

    val node =
      trace("Build GraphNode") {
        // Split Builder construction from .build(). The constructor does non-trivial work
        // (materializes supertypes and other properties),
        // so tracing it separately keeps that cost visible.
        val builder =
          trace("Construct GraphNodes.Builder") {
            Builder(
              this,
              this@GraphNodes,
              bindingContainerResolver,
              graphDeclaration,
              bindingStack,
              metroGraph,
              dependencyGraphAnno,
            )
          }
        builder.build(diagnosticTag)
      }

    // Only cache regular @DependencyGraph-annotated nodes. Extensions/dynamic graphs are
    // processed inline with their parents and don't need later lookups.
    val isRegularDependencyGraph =
      !graphDeclaration.origin.isSyntheticGeneratedGraph &&
        (dependencyGraphAnno?.annotationClass?.classId in
          metroContext.metroSymbols.classIds.dependencyGraphAnnotations)
    if (isRegularDependencyGraph) {
      graphNodesByClass[graphClassId] = node
    }

    return node
  }

  private class Builder(
    traceScope: TraceScope,
    private val nodeCache: GraphNodes,
    private val bindingContainerResolver: IrBindingContainerResolver,
    private val graphDeclaration: IrClass,
    private val bindingStack: IrBindingStack,
    metroGraph: IrClass? = null,
    cachedDependencyGraphAnno: IrConstructorCall? = null,
  ) : IrMetroContext by nodeCache, TraceScope by traceScope {
    private val metroGraph = metroGraph ?: graphDeclaration.metroGraphOrNull
    private val metroDeclarations: MetroDeclarations = nodeCache.metroDeclarations
    private val lifecycleCallbacks = mutableListOf<LifecycleCallback>()
    private var lifecycleClose: IrSimpleFunction? = null
    private val accessors = mutableListOf<GraphAccessor>()
    private val bindsFunctions = mutableListOf<Pair<MetroSimpleFunction, IrContextualTypeKey>>()
    private val bindsCallables = mutableMapOf<IrTypeKey, MutableList<BindsCallable>>()
    private val multibindsCallables = mutableSetOf<MultibindsCallable>()
    private val optionalKeys = mutableMapOf<IrTypeKey, MutableSet<BindsOptionalOfCallable>>()
    private val scopes = mutableSetOf<IrAnnotation>()
    private val providerFactories = mutableMapOf<IrTypeKey, MutableList<ProviderFactory>>()
    private var parentGraph: GraphNode? = null
    private val graphExtensions = mutableMapOf<IrTypeKey, MutableList<GraphExtensionAccessor>>()
    private val injectors = mutableListOf<InjectorFunction>()
    private val implicitAssistedFactories = mutableListOf<ImplicitAssistedFactoryMember>()
    private val includedGraphNodes = mutableMapOf<IrTypeKey, GraphNode>()
    // A static child uses a star projection to refer to an unspecialized parent.
    private val graphTypeKey =
      IrTypeKey(
        if (metroGraph?.typeParameters?.isNotEmpty() == true) {
          graphDeclaration.symbol.starProjectedType
        } else {
          graphDeclaration.typeWith()
        },
      )
    private val sourceGraphTypeKey = IrTypeKey(graphDeclaration.sourceGraphIfMetroGraph.typeWith())
    private val graphContextKey = IrContextualTypeKey.create(graphTypeKey)
    private val bindingContainers = mutableSetOf<BindingContainer>()
    private val resolvedBindingContainers = mutableSetOf<BindingContainer>()
    private val managedBindingContainers = mutableSetOf<IrClass>()
    private val annotationDeclaredBindingContainers = mutableMapOf<IrTypeKey, IrElement>()
    private val dynamicBindingContainers = mutableSetOf<IrClass>()
    private val dynamicTypeKeys = mutableMapOf<IrTypeKey, MutableSet<IrBindingContainerCallable>>()
    private val graphPrivateKeys = mutableSetOf<IrTypeKey>()

    private val dependencyGraphAnno =
      cachedDependencyGraphAnno
        ?: graphDeclaration.annotationsIn(metroSymbols.dependencyGraphAnnotations).singleOrNull()
    private val aggregationScopes = mutableSetOf<ClassId>()
    private val isGraph = dependencyGraphAnno != null
    private val supertypes = buildList {
      val implementation = metroGraph ?: graphDeclaration
      add(implementation.symbol.starProjectedType)
      addAll(implementation.supertypes())

      // Inherited providers use the source graph's dispatch receiver type.
      if (implementation.typeParameters.isNotEmpty() && graphDeclaration != implementation) {
        add(graphDeclaration.defaultType)
      }
    }

    private var hasGraphExtensions = false
    private var hasErrors = false

    private val isCloseableGraph =
      (metroGraph ?: graphDeclaration).implementsAny(MetroClassIds.lifecycleGraphs)

    /** True for the `close()` that Metro implements on this closeable graph. */
    private fun IrSimpleFunction.isGeneratedClose(): Boolean = isCloseableGraph && hasCloseSignature

    /**
     * FIR checks lifecycle declarations on the graphs it sees in full. Synthetic graphs (graph
     * extensions and dynamic graphs) and graphs that merge contributions in IR can gain callbacks
     * that FIR never saw, so IR repeats those checks for them.
     */
    private val needsIrLifecycleChecks: Boolean
      get() {
        val sourceGraph = graphDeclaration.sourceGraphIfMetroGraph
        val mergesContributionsInIr =
          options.generateClassesInIr ||
            sourceGraph.hasAnnotation(Symbols.ClassIds.mergeContributionsInIr)
        return graphDeclaration.origin.isSyntheticGeneratedGraph || mergesContributionsInIr
      }

    /**
     * Records [declaration] as a callback of this graph when its original has lifecycle
     * annotations. Returns false for any other function.
     */
    private fun addLifecycleCallbacks(declaration: IrSimpleFunction): Boolean {
      val original = declaration.resolveFakeOverrideMaybeAbstract() ?: return false
      val phases = GraphLifecyclePhase.entries.filter { original.hasAnnotation(it.annotation) }
      if (phases.isEmpty()) {
        return false
      }
      // An upstream module can declare the callback without running Metro's FIR checker.
      if (phases.size > 1) {
        reportCompat(
          graphDeclaration.sourceGraphIfMetroGraph,
          MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
          LifecycleDiagnosticMessages.conflictingCallbackAnnotations(
            original.kotlinFqName.asString(),
          ),
        )
        exitProcessing()
      }
      val phase = phases.single()
      checkOverriddenQualifiers(original)
      // The original declares the parameters. The graph's member has their types as seen here.
      val parameters =
        original.regularParameters.mapIndexed { index, source ->
          val type = declaration.regularParameters[index].type
          val key = IrContextualTypeKey.from(source, type, original.parameterHasMetroDefault(index))
          LifecycleParameter(source, key)
        }
      lifecycleCallbacks += LifecycleCallback(phase, declaration, original, parameters)
      return true
    }

    /** Runs the FIR lifecycle checks again for graphs that FIR didn't see in full. */
    private fun validateLifecycle(node: GraphNode.Local) {
      if (!needsIrLifecycleChecks) {
        return
      }
      val graphName = graphDeclaration.sourceGraphIfMetroGraph.name.asString()
      fun fail(message: String): Nothing {
        reportCompat(
          graphDeclaration.sourceGraphIfMetroGraph,
          MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
          message,
        )
        exitProcessing()
      }

      val close = node.lifecycleClose
      if (close == null) {
        if (node.lifecycleCallbacks.isNotEmpty()) {
          fail(LifecycleDiagnosticMessages.graphMustBeCloseable(graphName))
        }
        return
      }

      // Suspend callbacks, a suspend close(), and a suspend factory all need suspend support.
      val creationFunction = node.creationFunction()
      val createsOrClosesSuspending = close.isSuspend || creationFunction?.isSuspend == true
      val hasSuspendCallback = node.lifecycleCallbacks.any { it.graphFunction.isSuspend }
      val usesSuspendLifecycle = createsOrClosesSuspending || hasSuspendCallback
      if (usesSuspendLifecycle && !options.enableSuspendProviders) {
        reportCompat(
          graphDeclaration.sourceGraphIfMetroGraph,
          MetroDiagnostics.SUSPEND_PROVIDERS_NOT_ENABLED,
          SuspendDiagnosticMessages.SUSPEND_PROVIDERS_NOT_ENABLED,
        )
        exitProcessing()
      }

      // Only SuspendCloseableGraph has a close() that can await a suspend callback.
      val suspendClose =
        node.lifecycleCallbacks.firstOrNull {
          it.phase == GraphLifecyclePhase.CLOSE && it.graphFunction.isSuspend
        }
      if (suspendClose != null && !close.isSuspend) {
        fail(
          LifecycleDiagnosticMessages.suspendCloseNeedsSuspendGraph(
            graphName,
            suspendClose.original.name.asString(),
          ),
        )
      }

      // Suspend init runs inside a suspend creation function, so the graph needs one.
      val suspendInit = node.metroGraphOrFail.suspendInitCallback() ?: return
      if (creationFunction?.isSuspend != true) {
        fail(
          LifecycleDiagnosticMessages.suspendInitNeedsSuspendFactory(
            graphName,
            suspendInit.name.asString(),
            creationFunction?.callableId,
          ),
        )
      }
    }

    /**
     * The function that creates this graph, if it has a factory. Dynamic graphs implement the
     * factory of the graph they replace.
     */
    private fun GraphNode.Local.creationFunction(): IrSimpleFunction? {
      val dynamicFactory = metroGraph?.generatedDynamicGraphData?.factoryImpl
      if (dynamicFactory != null) {
        val factoryType = dynamicFactory.superTypes.singleOrNull()?.classOrNull?.owner
        return factoryType?.singleAbstractFunction()
      }
      val factory = originalCreator ?: creator as? GraphNode.Creator.Factory
      return factory?.function
    }

    private fun computeDeclaredScopes(): Set<IrAnnotation> {
      return buildSet {
        val implicitScope =
          dependencyGraphAnno
            ?.classReferenceArgument(Symbols.Names.scope, fallbackIndex = 0)
            ?.let { scopeArg ->
              scopeArg.classType.rawTypeOrNull()?.let {
                aggregationScopes += it.classIdOrFail
              }
              // Create a synthetic SingleIn(scope)
              pluginContext.createIrBuilder(graphDeclaration.symbol).run {
                irCall(metroSymbols.metroSingleInConstructor).apply { arguments[0] = scopeArg }
              }
            }

        if (implicitScope != null) {
          add(IrAnnotation(implicitScope))
          val additionalScopeArgs =
            dependencyGraphAnno.classReferenceArrayArgument(
              Symbols.Names.additionalScopes,
              fallbackIndex = 1,
            )
          for (scopeArg in additionalScopeArgs) {
            scopeArg.classType.rawTypeOrNull()?.let {
              aggregationScopes += it.classIdOrFail
            }
            val newAnno =
              pluginContext.createIrBuilder(graphDeclaration.symbol).run {
                irCall(metroSymbols.metroSingleInConstructor).apply {
                  arguments[0] = scopeArg
                }
              }
            add(IrAnnotation(newAnno))
          }
        }
        addAll(graphDeclaration.scopeAnnotations())
      }
    }

    private fun buildCreator(diagnosticTag: String): GraphNode.Creator? {
      val bindingContainerFields = BitFieldBuilder()
      fun populateBindingContainerFields(parameters: Parameters) {
        for ((i, parameter) in parameters.regularParameters.withIndex()) {
          if (parameter.isIncludes) {
            val parameterClass = parameter.typeKey.type.classOrNull?.owner ?: continue

            linkDeclarationsInCompilation(graphDeclaration, parameterClass)

            // Check if the parameter is a binding container
            if (parameterClass.isBindingContainer()) {
              bindingContainerFields.set(i)
            }
          }
        }
      }

      val creator =
        if (graphDeclaration.origin.isSyntheticGeneratedGraph) {
          val ctor = graphDeclaration.primaryConstructor!!
          val ctorParams = ctor.parameters()
          populateBindingContainerFields(ctorParams)
          GraphNode.Creator.Constructor(
            graphDeclaration,
            graphDeclaration.primaryConstructor!!,
            ctorParams,
            bindingContainerFields.build(),
          )
        } else {
          // TODO since we already check this in FIR can we leave a more specific breadcrumb
          //  somewhere
          graphDeclaration.nestedClasses
            .singleOrNull { klass ->
              klass.isAnnotatedWithAny(metroSymbols.dependencyGraphFactoryAnnotations)
            }
            ?.let { factory ->
              // Validated in FIR so we can assume we'll find just one here
              val createFunction = factory.singleAbstractFunction()
              val parameters = createFunction.parameters()
              populateBindingContainerFields(parameters)
              GraphNode.Creator.Factory(
                factory,
                createFunction,
                parameters,
                bindingContainerFields.build(),
              )
            }
        }

      creator?.let { nonNullCreator ->
        for ((i, parameter) in nonNullCreator.parameters.regularParameters.withIndex()) {
          // Skip parent graph parameters (used by extension graphs as static nested classes)
          if (
            creator.function is IrConstructor && parameter.ir?.origin == Origins.ParentGraphParam
          ) {
            continue
          }

          if (parameter.isBindsInstance) {
            // Record if it's @GraphPrivate
            val irParam = parameter.ir
            if (irParam is IrValueParameter) {
              val isGraphPrivate =
                irParam.hasAnnotation(metroSymbols.classIds.graphPrivateAnnotation)
              if (isGraphPrivate) {
                graphPrivateKeys += parameter.typeKey
              }
            }
            continue
          }

          // It's an `@Includes` parameter
          val klass = parameter.typeKey.type.rawType()
          val sourceGraph = klass.sourceGraphIfMetroGraph

          checkGraphSelfCycle(graphDeclaration, graphTypeKey, bindingStack)

          // Add any included graph provider factories IFF it's a binding container
          val isDynamicContainer = parameter.ir?.origin == Origins.DynamicContainerParam
          if (isDynamicContainer) {
            dynamicBindingContainers += klass
            // Parameter's dynamism will be checked by its origin
            dynamicTypeKeys.getOrInit(parameter.typeKey)
          }
          val isRegularContainer = nonNullCreator.bindingContainersParameterIndices.isSet(i)
          val isContainer = isDynamicContainer || isRegularContainer
          if (isContainer) {
            // Include the container itself and all its transitively included containers
            val allContainers = bindingContainerResolver.resolve(sourceGraph)

            // If the parameter type is a generic binding container with concrete type arguments,
            // substitute type parameters in the container's provider factories and binds callables.
            val substitutedContainers =
              if (klass.typeParameters.isNotEmpty()) {
                val remapper = klass.deepRemapperFor(parameter.typeKey.type)
                allContainers.map { container ->
                  if (container.ir == klass) {
                    container.withTypeSubstitution(remapper)
                  } else {
                    container
                  }
                }
              } else {
                allContainers
              }

            bindingContainers += substitutedContainers
            resolvedBindingContainers += substitutedContainers

            // Track which transitively included containers be managed
            for (container in allContainers) {
              if (container.ir == klass) {
                // Don't mark the parameter class itself as managed since we're taking it as an
                // input
                continue
              } else if (!isDynamicContainer && container.canBeManaged) {
                managedBindingContainers += container.ir
              }
            }
            continue
          }

          // It's a graph-like
          val node =
            bindingStack.withEntry(
              IrBindingStack.Entry.injectedAt(graphContextKey, nonNullCreator.function),
            ) {
              val nodeKey =
                if (klass.origin.isSyntheticGeneratedGraph) {
                  klass
                } else {
                  sourceGraph
                }
              nodeCache.getOrComputeNode(nodeKey, bindingStack, diagnosticTag)
            }

          // Still tie to the parameter key because that's what gets the instance binding
          if (parameter.isIncludes) {
            includedGraphNodes[parameter.typeKey] = node
          } else if (parameter.ir?.origin == Origins.DynamicContainerParam) {
            // Do nothing, it'll be checked separately in IrGraphGen
          } else {
            reportCompilerBug("Unexpected parameter type for graph: $parameter")
          }
        }
      }

      return creator
    }

    /**
     * Checks an implicit graph extension factory function that FIR may not have seen.
     *
     * FIR checks members of graphs it sees in full. Interfaces contributed to graph extensions only
     * merge in IR, so this repeats the checks that would otherwise let a bad shape through. An
     * extension with a `@GraphExtension.Factory` must be created through it, and each parameter
     * needs exactly one `@Provides` or `@Includes`.
     */
    private fun validateImplicitExtensionFactory(
      function: IrSimpleFunction,
      extensionClass: IrClass,
    ) {
      val originalFunction =
        function.originalDeclarationIfOverride().expectAs<IrDeclarationWithName>()
      val memberName = originalFunction.fqNameWhenAvailable?.asString() ?: function.name.asString()
      val reportCandidates = sequenceOf(graphDeclaration.sourceGraphIfMetroGraph, originalFunction)

      val factory =
        extensionClass.nestedClasses.firstOrNull { nestedClass ->
          nestedClass.isAnnotatedWithAny(metroSymbols.classIds.graphExtensionFactoryAnnotations)
        }
      if (factory != null) {
        reportCompat(
          reportCandidates,
          MetroDiagnostics.GRAPH_EXTENSION_FACTORY_REQUIRED,
          "Graph extension '${extensionClass.kotlinFqName}' has a creator type " +
            "'${factory.kotlinFqName}' that must be used to create its instances. Expose an " +
            "accessor for '${factory.kotlinFqName}' instead of declaring '$memberName' with " +
            "parameters.",
        )
        exitProcessing()
      }

      val unsupported =
        when {
          function.typeParameters.isNotEmpty() -> "type parameters"
          function.contextParameters.isNotEmpty() -> "context parameters"
          function.extensionReceiverParameterCompat != null -> "extension receivers"
          else -> null
        }
      if (unsupported != null) {
        reportCompat(
          reportCandidates,
          MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
          "Graph extension factory functions may not have $unsupported.",
        )
        exitProcessing()
      }

      for (parameter in function.parameters().regularParameters) {
        val hasOneBindingAnnotation = parameter.isBindsInstance != parameter.isIncludes
        if (!hasOneBindingAnnotation) {
          reportCompat(
            reportCandidates,
            MetroDiagnostics.GRAPH_CREATORS_ERROR,
            "Graph extension factory function '$memberName' parameter '${parameter.name}' must " +
              "be annotated with exactly one @Includes or @Provides.",
          )
          exitProcessing()
        }
      }
    }

    /**
     * Reports graph extensions that this graph creates through more than one member when one of
     * those members has parameters.
     *
     * Metro generates one implementation of an extension per parent graph. An implicit factory's
     * parameters become that implementation's constructor parameters, so no other member can create
     * it. FIR reports this for members it sees. Members merged in IR only show up here.
     */
    private fun checkExtensionCreationMembers() {
      for ((typeKey, accessors) in graphExtensions) {
        val hasImplicitFactory = accessors.any { it.isImplicitFactory }
        val hasMultipleMembers = accessors.size > 1
        if (!hasImplicitFactory || !hasMultipleMembers) {
          continue
        }

        val memberNames = accessors.joinToString { accessor ->
          val declaration =
            accessor.accessor.ir.propertyIfAccessorCompat
              .originalDeclarationIfOverride()
              .expectAs<IrDeclarationWithName>()
          "'${declaration.fqNameWhenAvailable?.asString() ?: declaration.name.asString()}'"
        }
        val graphName = graphDeclaration.sourceGraphIfMetroGraph.kotlinFqName
        reportCompat(
          graphDeclaration.sourceGraphIfMetroGraph,
          MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
          "'$graphName' declares multiple members that create graph extension " +
            "'${typeKey.type.rawType().kotlinFqName}': $memberNames. A graph extension without a " +
            "@GraphExtension.Factory can only have one creation member in a parent graph when " +
            "that member has parameters. Remove all but one of them.",
        )
        exitProcessing()
      }
    }

    /**
     * Returns the factory function that callers use to create this synthetic graph, if any.
     *
     * An implicit factory function on the parent graph takes precedence. Otherwise this is the
     * extension's nested `@GraphExtension.Factory`. Its parameters point unused-input diagnostics
     * at the declarations users wrote.
     */
    private fun lookUpOriginalCreator(): GraphNode.Creator.Factory? {
      val implicitCreator = graphDeclaration.generatedGraphExtensionData?.implicitCreator
      if (implicitCreator != null) {
        return originalFactoryCreator(implicitCreator.parentAsClass, implicitCreator)
      }

      // Find the original factory interface in the parent graph
      val factory =
        graphDeclaration.sourceGraphIfMetroGraph.nestedClasses.singleOrNull { klass ->
          klass.isAnnotatedWithAny(metroSymbols.classIds.graphExtensionFactoryAnnotations)
        }
      if (factory == null) {
        return null
      }

      // Use cached creator if available, otherwise create and cache
      val cached = factory.cachedFactoryCreator
      if (cached != null) {
        return cached
      }
      return originalFactoryCreator(factory, factory.singleAbstractFunction()).also {
        factory.cachedFactoryCreator = it
      }
    }

    private fun originalFactoryCreator(
      type: IrClass,
      createFunction: IrSimpleFunction,
    ): GraphNode.Creator.Factory {
      val parameters = createFunction.parameters()
      // Compute binding container fields similar to buildCreator
      val bindingContainerFields = BitFieldBuilder()
      for ((i, parameter) in parameters.regularParameters.withIndex()) {
        if (parameter.isIncludes) {
          val parameterClass = parameter.typeKey.type.classOrNull?.owner ?: continue
          if (parameterClass.isBindingContainer()) {
            bindingContainerFields.set(i)
          }
        }
      }
      return GraphNode.Creator.Factory(
        type,
        createFunction,
        parameters,
        bindingContainerFields.build(),
      )
    }

    private fun checkGraphSelfCycle(
      graphDeclaration: IrClass,
      graphTypeKey: IrTypeKey,
      bindingStack: IrBindingStack,
    ) {
      if (bindingStack.entryFor(graphTypeKey) != null) {
        // TODO dagger doesn't appear to error for this case to model off of
        val title =
          if (bindingStack.entries.size == 1) {
            // If there's just one entry, specify that it's a self-referencing cycle for clarity
            buildText {
              append("${DiagnosticHeadlines.GRAPH_DEPENDENCY_CYCLE}: ")
              append(graphDeclaration.kotlinFqName.asString(), Style.EMPHASIS)
              append(" depends on itself")
            }
          } else {
            textOf(DiagnosticHeadlines.GRAPH_DEPENDENCY_CYCLE)
          }
        val diagnostic =
          MetroDiagnostic(
            id = MetroDiagnosticId.DEPENDENCY_CYCLE,
            severity = MetroSeverity.ERROR,
            title = title,
            sections = listOfNotNull(bindingStack.toTraceSection()),
          )
        metroContext.reportCompat(
          graphDeclaration,
          diagnostic.id.factory,
          metroContext.render(diagnostic).padForConsole(),
        )
        // In this case, we exit early as we have a self-cycle in the graph that deferring would
        // just loop
        exitProcessing()
      }
    }

    private data class QualifierMismatchEntry(
      val type: String,
      val declarationFqName: String,
      /** The qualifier on the final/overriding declaration (may be absent). */
      val actualQualifier: String,
      val overriddenSymbolFqName: String,
      /** The qualifier on the overridden declaration. */
      val expectedQualifier: String,
    )

    private val qualifierMismatches = mutableListOf<QualifierMismatchEntry>()

    /** An abstract override can replace a default implementation further up the hierarchy. */
    private fun IrSimpleFunction.hasInheritedImplementation(): Boolean {
      val effective = resolveFakeOverrideMaybeAbstract() ?: return false
      return effective.modality != Modality.ABSTRACT
    }

    /**
     * Returns the implicit assisted factory that [function] declares, or null if it has another
     * shape. [function] is a member function or a property getter.
     *
     * An abstract member is one when its return type is exactly a class with an `@AssistedInject`
     * constructor. A qualified property or no-arg function stays an ordinary accessor, because
     * users can provide an assisted class under a qualifier. FIR checks members declared in the
     * graph. Members inherited from supertypes or contributed interfaces only reach IR, so this
     * repeats the shape and parameter checks and stops processing on an error.
     */
    private fun implicitAssistedFactoryOrNull(
      function: IrSimpleFunction,
      annotations: MetroAnnotations<IrAnnotation>,
      reportDeclaration: IrDeclaration,
    ): ImplicitAssistedFactoryMember? {
      val returnType = function.returnType
      if (returnType.isMarkedNullable()) {
        return null
      }

      val targetClass = returnType.rawTypeOrNull() ?: return null
      val injectConstructor = targetClass.findAssistedInjectConstructorOrNull() ?: return null

      val qualifier = annotations.qualifier ?: function.qualifierAnnotation()
      val hasParameters = function.regularParameters.isNotEmpty()
      val isQualifiedAccessor = qualifier != null && !hasParameters
      if (isQualifiedAccessor) {
        return null
      }

      val property = function.correspondingPropertySymbol?.owner
      val originalFunction = function.overriddenSymbolsSequence().lastOrNull()?.owner ?: function
      val originalDeclaration =
        originalFunction.propertyIfAccessorCompat.expectAs<IrDeclarationWithName>()
      val memberFqName = originalDeclaration.fqNameWhenAvailable
      val memberName =
        if (memberFqName != null) {
          memberFqName.asString()
        } else {
          function.name.asString()
        }
      val reportCandidates = sequenceOf(graphDeclaration.sourceGraphIfMetroGraph, reportDeclaration)

      // Reject member shapes the generated implementation can't support.
      val shapeError =
        when {
          function.typeParameters.isNotEmpty() -> "cannot have type parameters"
          function.contextParameters.isNotEmpty() -> "cannot have context parameters"
          function.extensionReceiverParameterCompat != null -> "cannot have extension receivers"
          qualifier != null -> "cannot have qualifier annotations"
          annotations.isOptionalBinding -> "cannot be annotated with @OptionalBinding"
          function.isSuspend -> {
            "cannot be suspend. Use a suspend function on an @AssistedFactory instead"
          }
          property?.isVar == true -> "cannot be var"
          else -> null
        }
      if (shapeError != null) {
        reportCompat(
          reportCandidates,
          MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
          "Graph member '$memberName' returns @AssistedInject class " +
            "'${targetClass.kotlinFqName}' and $shapeError.",
        )
        exitProcessing()
      }

      // Match the member's parameters to the constructor's @Assisted parameters by assisted key.
      // The member's parameter and return types are already substituted for this graph.
      val memberKeys = function.toAssistedFactoryFunction(function).parameterKeys
      val constructorKeys =
        injectConstructor.assistedParameterKeys(targetClass.deepRemapperFor(returnType))
      val (memberKeySet, duplicateMemberKeys) = memberKeys.mapToSetWithDupes { it }
      val constructorKeySet = constructorKeys.toSet()
      val keysMatch = memberKeySet == constructorKeySet

      if (duplicateMemberKeys.isNotEmpty() || !keysMatch) {
        val message = buildString {
          if (property != null) {
            append("Graph property '$memberName' can't supply the @Assisted constructor ")
            append("parameters of '${targetClass.kotlinFqName}'. ")
            append("Declare a function with matching parameters instead.")
          } else {
            append("Graph function '$memberName' must have parameters that match the @Assisted ")
            append("constructor parameters of '${targetClass.kotlinFqName}' (name and type).")
          }
          appendAssistedKeys("Duplicate function parameters", duplicateMemberKeys)
          val memberLabel =
            if (property != null) {
              "property"
            } else {
              "function"
            }
          appendAssistedKeys("Missing from $memberLabel", constructorKeySet - memberKeySet)
          appendAssistedKeys("Missing from constructor", memberKeySet - constructorKeySet)
        }
        reportCompat(reportCandidates, MetroDiagnostics.ASSISTED_INJECTION_ERROR, message)
        exitProcessing()
      }

      return ImplicitAssistedFactoryMember(
        metroFunction = metroFunctionOf(function, annotations),
        targetType = returnType,
        argumentIndices =
          IntArray(constructorKeys.size) { i -> memberKeys.indexOf(constructorKeys[i]) },
      )
    }

    /** Once the inputs are known, keep existing bindings for eligible no-arg members. */
    private fun resolveAssistedAccessors(graph: GraphNode) {
      implicitAssistedFactories.removeAll { factory ->
        val isNoArg = factory.argumentIndices.isEmpty()
        if (!isNoArg || !graph.supplies(IrTypeKey(factory.targetType))) {
          return@removeAll false
        }

        val function = factory.metroFunction
        accessors += GraphAccessor(IrContextualTypeKey.from(function.ir), function, false)
        true
      }
    }

    /** An explicit binding takes precedence over constructing a new assisted instance. */
    private fun GraphNode.supplies(key: IrTypeKey): Boolean {
      for (graph in generateSequence(this) { it.parentGraph }) {
        if (graph !== this && key in graph.graphPrivateKeys) {
          continue
        }
        if (key in graph.directlyProvidedKeys || key in graph.includedGraphNodes) {
          return true
        }
        if (graph.includedGraphNodes.values.any { key in it.publicAccessors }) {
          return true
        }
      }

      return false
    }

    /**
     * Returns true if this no-arg member returns an unqualified class with an `@AssistedInject`
     * constructor and the compiled graph didn't record it as an ordinary accessor.
     */
    private fun MetroSimpleFunction.isImplicitAssistedFactoryAccessor(
      accessors: Set<String>,
    ): Boolean {
      if (ir.name.asString() in accessors) {
        return false
      }

      // The graph impl implements every member. Only members abstract in the source qualify.
      val hasDefaultImplementation =
        ir.overriddenSymbols.any { it.owner.hasInheritedImplementation() }
      if (hasDefaultImplementation) {
        return false
      }

      val returnType = ir.returnType
      if (returnType.isMarkedNullable()) {
        return false
      }

      val isQualified = annotations.qualifier != null || ir.qualifierAnnotation() != null
      if (isQualified) {
        return false
      }

      val targetClass = returnType.rawTypeOrNull() ?: return false
      return targetClass.findAssistedInjectConstructorOrNull() != null
    }

    private fun StringBuilder.appendAssistedKeys(
      label: String,
      keys: Collection<Parameter.AssistedParameterKey>,
    ) {
      if (keys.isEmpty()) {
        return
      }

      appendLine()
      append("  $label:")
      for (key in keys) {
        appendLine()
        append("    - ${key.assistedIdentifier}: ${key.typeKey.render(short = true)}")
      }
    }

    private fun reportQualifierMismatch(
      declaration: IrOverridableDeclaration<*>,
      expectedQualifier: IrAnnotation?,
      overriddenQualifier: IrAnnotation?,
      overriddenDeclaration: IrOverridableDeclaration<*>,
      isInjector: Boolean,
    ) {
      val type =
        when {
          isInjector -> "injector function"
          declaration is IrProperty ||
            (declaration as? IrSimpleFunction)?.isPropertyAccessor == true -> "accessor property"
          else -> "accessor function"
        }

      val declWithName =
        when (overriddenDeclaration) {
          is IrSimpleFunction ->
            overriddenDeclaration.propertyIfAccessorCompat.expectAs<IrDeclarationWithName>()
          is IrProperty -> overriddenDeclaration as IrDeclarationWithName
        }

      addQualifierMismatch(
        type = type,
        declarationName = "${declaration.fqNameWhenAvailable}",
        actualQualifier = expectedQualifier,
        overriddenName = "${declWithName.fqNameWhenAvailable}",
        expectedQualifier = overriddenQualifier,
      )
    }

    /**
     * Records each parameter of [callback] that drops or changes the qualifier of the matching
     * parameter in a callback it overrides. Kotlin doesn't inherit parameter annotations, so an
     * override repeats them like accessors and injectors do. An override can still add a qualifier.
     */
    private fun checkOverriddenQualifiers(callback: IrSimpleFunction) {
      for ((index, parameter) in callback.regularParameters.withIndex()) {
        val qualifier = parameter.qualifierAnnotation()
        for (overridden in callback.overriddenSymbolsSequence()) {
          val overriddenFunction = overridden.owner
          val overriddenParameter = overriddenFunction.regularParameters.getOrNull(index)
          val overriddenQualifier = overriddenParameter?.qualifierAnnotation() ?: continue
          if (qualifier == overriddenQualifier) {
            continue
          }
          addQualifierMismatch(
            type = "lifecycle callback parameter",
            declarationName = callback.parameterSignature(index),
            actualQualifier = qualifier,
            overriddenName = overriddenFunction.parameterSignature(index),
            expectedQualifier = overriddenQualifier,
          )
          // One report per parameter is enough, even if several overridden callbacks disagree.
          break
        }
      }
    }

    private fun addQualifierMismatch(
      type: String,
      declarationName: String,
      actualQualifier: IrAnnotation?,
      overriddenName: String,
      expectedQualifier: IrAnnotation?,
    ) {
      qualifierMismatches +=
        QualifierMismatchEntry(
          type = type,
          declarationFqName = declarationName,
          actualQualifier = actualQualifier?.let { "'$it'" } ?: "absent",
          overriddenSymbolFqName = overriddenName,
          expectedQualifier = expectedQualifier?.let { "'$it'" } ?: "none",
        )
      hasErrors = true
    }

    private fun flushQualifierMismatchErrors() {
      if (qualifierMismatches.isEmpty()) return
      val helpNote =
        Note.help("match the qualifier annotations on overrides with their overridden declarations")
      val diagnostic =
        if (qualifierMismatches.size == 1) {
          val e = qualifierMismatches[0]
          MetroDiagnostic(
            id = MetroDiagnosticId.QUALIFIER_OVERRIDE_MISMATCH,
            severity = MetroSeverity.ERROR,
            title =
              buildText {
                append("Overridden ${e.type} ")
                append(e.declarationFqName, Style.EMPHASIS)
                append(" must have the same qualifier annotations as the overridden ${e.type}")
              },
            sections =
              listOf(
                DiagnosticSection.Generic(
                  buildText {
                    append("The final ${e.type} qualifier is ")
                    append(e.actualQualifier, Style.ERROR)
                    append(" but overridden symbol ${e.overriddenSymbolFqName} has ")
                    append(e.expectedQualifier, Style.SUCCESS)
                  },
                ),
              ),
            notes = listOf(helpNote),
          )
        } else {
          MetroDiagnostic(
            id = MetroDiagnosticId.QUALIFIER_OVERRIDE_MISMATCH,
            severity = MetroSeverity.ERROR,
            title = textOf("Overridden declarations must have matching qualifier annotations"),
            sections =
              qualifierMismatches.map { e ->
                DiagnosticSection.Locations(
                  header =
                    buildText {
                      append("${e.type} ")
                      append(e.declarationFqName, Style.EMPHASIS)
                    },
                  items =
                    listOf(
                      LocatedItem(
                        location = null,
                        code = null,
                        description =
                          buildText {
                            append("expected: ")
                            append(e.expectedQualifier, Style.SUCCESS)
                            append(" (from ${e.overriddenSymbolFqName})")
                          },
                      ),
                      LocatedItem(
                        location = null,
                        code = null,
                        description =
                          buildText {
                            append("actual: ")
                            append(e.actualQualifier, Style.ERROR)
                          },
                      ),
                    ),
                )
              },
            notes = listOf(helpNote),
          )
        }
      reportCompat(
        sequenceOf(graphDeclaration.sourceGraphIfMetroGraph),
        diagnostic.id.factory,
        render(diagnostic).padForConsole(),
      )
      qualifierMismatches.clear()
    }

    private fun isValidBindsCallable(callable: BindsCallable): Boolean {
      if (callable.source != null) return true

      val targetClass = callable.rawTarget.type.rawTypeOrNull()
      val hasClassFactory =
        targetClass != null &&
          metroDeclarations.findClassFactory(
            targetClass,
            previouslyFoundConstructor = null,
            doNotErrorOnMissing = true,
          ) != null

      if (hasClassFactory) return true

      val target = callable.rawTarget.render(short = false)
      val message = buildString {
        append("[${MetroDiagnosticId.UNPROCESSED_UPSTREAM_DECLARATION.fullId}] ")
        append("Cannot use parameter-less @Binds for `$target` because the upstream ")
        appendLine("injected declaration was not processed by Metro.")
        appendLine()
        append("Run Metro's compiler for the upstream module.")
      }
      reportCompat(
        callable.function,
        MetroDiagnostics.UNPROCESSED_UPSTREAM_DECLARATION,
        message,
      )
      hasErrors = true
      return false
    }

    private fun addBindsCallable(callable: BindsCallable, isDynamic: Boolean) {
      if (!isValidBindsCallable(callable)) return

      if (callable.callableMetadata.annotations.isGraphPrivate) {
        graphPrivateKeys += callable.typeKey
      }

      val typeKey = callable.typeKey
      val existingIsDynamic = typeKey in dynamicTypeKeys
      if (isDynamic) {
        if (!existingIsDynamic) {
          bindsCallables[typeKey] = mutableListOf(callable)
        } else {
          bindsCallables.getAndAdd(typeKey, callable)
        }
        dynamicTypeKeys.getAndAdd(typeKey, callable)
      } else if (!existingIsDynamic) {
        bindsCallables.getAndAdd(typeKey, callable)
      }
    }

    private fun manageBindingContainer(container: BindingContainer) {
      linkDeclarationsInCompilation(graphDeclaration, container.ir)
      if (container.canBeManaged) {
        managedBindingContainers += container.ir
      }
    }

    context(traceScope: TraceScope)
    fun build(diagnosticTag: String): GraphNode {
      if (graphDeclaration.isExternalParent || !isGraph) {
        return buildExternalGraphOrBindingContainer()
      }

      val nonNullMetroGraph = metroGraph ?: graphDeclaration.metroGraphOrFail

      val declaredScopes = trace("Compute declared scopes") { computeDeclaredScopes() }
      scopes += declaredScopes
      val graphExtensionSupertypes = mutableSetOf<ClassId>()

      trace("Collect supertypes") {
        trace("Walk supertype annotations") {
          val graphExtensionFactoryClassIds = metroSymbols.classIds.graphExtensionFactoryAnnotations
          val scopeAnnotationClassIds = metroSymbols.scopeAnnotations
          // Cache meta-annotation checks per annotation class. The same annotation classes (e.g.
          // @Singleton, user scope annotations) tend to appear across many supertypes; without
          // this cache we'd re-walk each annotation class's own annotations to decide if it's a
          // scope marker on every supertype.
          val scopeMarkerCache = HashMap<IrClass, Boolean>()

          supertypes.forEachIndexed { i, type ->
            // Index 0 is this class, which we've already computed above
            if (i == 0) return@forEachIndexed
            val clazz = type.classOrFail.owner

            // Platform supertypes (kotlin.*, java.*, android.*, etc.) can't carry Metro scope
            // annotations or `@GraphExtension.Factory` markers — skip them before walking their
            // annotation list.
            if (clazz.classId?.isPlatformType() == true) return@forEachIndexed

            // Single pass over the class's annotations: collect scope annotations AND detect
            // @GraphExtension.Factory marker annotations in one walk (was previously two walks,
            // scopeAnnotations() + isAnnotatedWithAny()).
            var isExtensionFactory = false
            for (anno in clazz.annotationsCompat()) {
              val annoClass = anno.type.classOrNull?.owner ?: continue
              if (!isExtensionFactory) {
                val annoClassId = annoClass.classId
                if (annoClassId != null && annoClassId in graphExtensionFactoryClassIds) {
                  isExtensionFactory = true
                }
              }
              val isScopeMarker =
                scopeMarkerCache.getOrPut(annoClass) {
                  annoClass.isAnnotatedWithAny(scopeAnnotationClassIds)
                }
              if (isScopeMarker) {
                scopes += IrAnnotation(anno)
              }
            }
            if (isExtensionFactory) {
              graphExtensionSupertypes += clazz.classIdOrFail
            }
          }
        }

        // The findBindingContainer lookup can be expensive on first-touch (parses the class's
        // declarations). Tracing it separately and per-supertype makes the outliers visible.
        trace("Find supertype binding containers") {
          for (type in supertypes) {
            val clazz = type.classOrFail.owner
            // Platform types can never be binding containers; skip to avoid the per-call trace
            // span overhead and the first-touch cost inside findBindingContainer.
            if (clazz.classId?.isPlatformType() == true) continue
            trace("findBindingContainer ${clazz.name}") {
              metroDeclarations.findBindingContainer(clazz)?.let(bindingContainers::add)
            }
          }
        }
      }

      // Copy inherited scopes onto this graph for faster lookups downstream
      // Note this is only for scopes inherited from supertypes, not from extended parent graphs
      val inheritedScopes = (scopes - declaredScopes).map { it.ir }
      if (graphDeclaration.origin.isSyntheticGeneratedGraph) {
        // If it's a contributed/dynamic graph, just add it directly as these are not visible to
        // metadata anyway
        graphDeclaration.addAnnotationsCompat(inheritedScopes)
      } else {
        metadataDeclarationRegistrarCompat.addMetadataVisibleAnnotationsToElement(
          graphDeclaration,
          inheritedScopes,
        )
      }

      trace("Process declarations") {
        for (declaration in nonNullMetroGraph.declarations) {
          // Functions and properties only
          if (declaration !is IrOverridableDeclaration<*>) continue
          if (!declaration.isFakeOverride) continue
          if (
            declaration is IrFunction &&
              declaration.isCompilerIntrinsicOrAny(
                pluginContext.irBuiltIns,
                nonNullMetroGraph.isData,
              )
          ) {
            continue
          }
          // Metro implements close() on closeable graphs, so it's neither an accessor nor user
          // code.
          if (declaration is IrSimpleFunction && declaration.isGeneratedClose()) {
            if (declaration.hasInheritedImplementation() && needsIrLifecycleChecks) {
              reportCompat(
                graphDeclaration.sourceGraphIfMetroGraph,
                MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                LifecycleDiagnosticMessages.CLOSE_IS_GENERATED,
              )
              exitProcessing()
            }
            lifecycleClose = declaration
            continue
          }
          // Callbacks are found by their annotations first. A final callback inherited from another
          // module has no IR body, so the override checks below would take it for an accessor.
          if (declaration is IrSimpleFunction && addLifecycleCallbacks(declaration)) {
            continue
          }
          val annotations = metroAnnotationsOf(declaration)
          if (annotations.isProvides) continue

          // TODO it appears that on native compilations, which appear to complain if you don't
          //  implement fake overrides even if they have a default impl
          //  https://youtrack.jetbrains.com/issue/KT-83666
          val isBindsLike =
            annotations.isBinds || annotations.isMultibinds || annotations.isBindsOptionalOf
          val canDeferToDefaultImpl = !isBindsLike || !platform.usesKlib()

          when (declaration) {
            is IrSimpleFunction -> {
              // Could be an injector, accessor, or graph extension
              var isGraphExtension = false
              var isOptionalBinding = annotations.isOptionalBinding
              var hasDefaultImplementation = false
              var qualifierMismatchData: Triple<IrAnnotation?, IrAnnotation?, IrSimpleFunction>? =
                null

              val isInjectorCandidate =
                declaration.regularParameters.size == 1 && !annotations.isBinds

              // Single pass through overridden symbols
              if (canDeferToDefaultImpl) {
                for (overridden in declaration.overriddenSymbolsSequence()) {
                  if (overridden.owner.modality == Modality.OPEN || overridden.owner.body != null) {
                    if (!isOptionalBinding) {
                      isOptionalBinding =
                        metroAnnotationsOf(
                            overridden.owner,
                            EnumSet.of(MetroAnnotations.Kind.OptionalBinding),
                          )
                          .isOptionalBinding
                    }
                    hasDefaultImplementation = declaration.hasInheritedImplementation()
                    break
                  }

                  // Check for graph extension patterns
                  val overriddenParentClass = overridden.owner.parentClassOrNull ?: continue
                  val isGraphExtensionFactory =
                    overriddenParentClass.isAnnotatedWithAny(
                      metroSymbols.classIds.graphExtensionFactoryAnnotations,
                    )

                  if (isGraphExtensionFactory) {
                    isGraphExtension = true
                    // Only continue because we may ignore this if it has a default body in a parent
                    continue
                  }

                  // Check if return type is a @GraphExtension itself (i.e. no factory)
                  val returnType = overridden.owner.returnType
                  val returnClass = returnType.classOrNull?.owner
                  if (returnClass != null) {
                    val returnsExtensionOrExtensionFactory =
                      returnClass.isAnnotatedWithAny(
                        metroSymbols.classIds.allGraphExtensionAndFactoryAnnotations,
                      )
                    if (returnsExtensionOrExtensionFactory) {
                      isGraphExtension = true
                      // Only continue because we may ignore this if it has a default body in a
                      // parent
                      continue
                    }
                  }

                  // Check qualifier consistency for injectors and non-binds accessors
                  if (qualifierMismatchData == null && !isGraphExtension && !annotations.isBinds) {
                    val overriddenQualifier =
                      if (isInjectorCandidate) {
                        overridden.owner.regularParameters[0].qualifierAnnotation()
                      } else {
                        // Direct qualifier lookup, equivalent to reading .qualifier off a full
                        // classification but skips categorizing every other annotation kind.
                        overridden.owner.qualifierAnnotation()
                      }

                    if (overriddenQualifier != null) {
                      val expectedQualifier =
                        if (isInjectorCandidate) {
                          // For injectors, get the qualifier from the first parameter
                          declaration.regularParameters[0].qualifierAnnotation()
                        } else {
                          // We already classified `declaration` at the top of the loop; reuse it
                          // instead of re-running the full classifier here.
                          annotations.qualifier
                        }

                      if (overriddenQualifier != expectedQualifier) {
                        qualifierMismatchData =
                          Triple(expectedQualifier, overriddenQualifier, overridden.owner)
                      }
                    }
                  }
                }
              }

              if (hasDefaultImplementation && !isOptionalBinding) {
                continue
              }

              // Report qualifier mismatch error if found
              if (qualifierMismatchData != null) {
                val (expectedQualifier, overriddenQualifier, overriddenFunction) =
                  qualifierMismatchData
                reportQualifierMismatch(
                  declaration,
                  expectedQualifier,
                  overriddenQualifier,
                  overriddenFunction,
                  isInjectorCandidate,
                )
              }

              // Abstract members that return an @AssistedInject class create it directly.
              val canBeImplicitAssistedFactory =
                !isGraphExtension && !isBindsLike && !hasDefaultImplementation
              if (canBeImplicitAssistedFactory) {
                val implicitAssistedFactory =
                  implicitAssistedFactoryOrNull(declaration, annotations, declaration)
                if (implicitAssistedFactory != null) {
                  implicitAssistedFactories += implicitAssistedFactory
                  continue
                }
              }

              val isInjector = !isGraphExtension && isInjectorCandidate

              if (isInjector && !declaration.returnType.isUnit()) {
                // FIR checks this in explicit graphs but need to account for inherited functions
                // from supertypes. This branch is looking at a generated graph-impl override, so
                // prefer the source graph for diagnostics. The override may have a synthetic
                // location that is technically reportable but points at the start of the file.
                reportCompat(
                  sequenceOf(graphDeclaration.sourceGraphIfMetroGraph, declaration),
                  MetroDiagnostics.METRO_ERROR,
                  "Injector function ${declaration.kotlinFqName} must return Unit. Or, if it's not an injector, remove its parameter.",
                )
                exitProcessing()
              }

              if (isGraphExtension) {
                val metroFunction = metroFunctionOf(declaration, annotations)
                // if the class is a factory type, need to use its parent class
                val rawType = metroFunction.ir.returnType.rawType()
                val functionParent = rawType.parentClassOrNull

                val isGraphExtensionFactory =
                  rawType.isAnnotatedWithAny(metroSymbols.classIds.graphExtensionFactoryAnnotations)

                if (isGraphExtensionFactory) {
                  // For factories, add them to accessors so they participate in the binding graph
                  val factoryContextKey = IrContextualTypeKey.from(declaration)
                  accessors += GraphAccessor(factoryContextKey, metroFunction, false)

                  // Also track it as a graph extension for metadata purposes
                  val samMethod = rawType.singleAbstractFunction()
                  val graphExtensionType = samMethod.returnType
                  val graphExtensionTypeKey = IrTypeKey(graphExtensionType)
                  if (graphExtensionTypeKey != sourceGraphTypeKey) {
                    // Only add it to our graph extensions if it's not exposing itself
                    graphExtensions.getAndAdd(
                      graphExtensionTypeKey,
                      GraphExtensionAccessor(
                        accessor = metroFunction,
                        key = factoryContextKey,
                        isFactory = true,
                        isFactorySAM = false,
                      ),
                    )
                  }
                } else {
                  // Regular graph extension
                  val isSamFunction =
                    metroFunction.ir.overriddenSymbolsSequence().any {
                      it.owner.parentClassOrNull?.classId in graphExtensionSupertypes
                    }
                  val overridesFactoryFunction =
                    metroFunction.ir.overriddenSymbolsSequence().any {
                      it.owner.parentClassOrNull?.isAnnotatedWithAny(
                        metroSymbols.classIds.graphExtensionFactoryAnnotations,
                      ) == true
                    }
                  val isFactoryFunction = isSamFunction || overridesFactoryFunction
                  val hasParameters = declaration.regularParameters.isNotEmpty()
                  val isImplicitFactory = !isFactoryFunction && hasParameters
                  if (isImplicitFactory) {
                    validateImplicitExtensionFactory(declaration, rawType)
                  }

                  val contextKey =
                    if (
                      functionParent != null &&
                        functionParent.isAnnotatedWithAny(
                          metroSymbols.classIds.graphExtensionAnnotations,
                        )
                    ) {
                      IrContextualTypeKey(
                        IrTypeKey(functionParent.defaultType, functionParent.qualifierAnnotation()),
                      )
                    } else {
                      IrContextualTypeKey.from(declaration)
                    }
                  graphExtensions.getAndAdd(
                    contextKey.typeKey,
                    GraphExtensionAccessor(
                      metroFunction,
                      key = contextKey,
                      isFactory = false,
                      isFactorySAM = isSamFunction,
                      isImplicitFactory = isImplicitFactory,
                    ),
                  )
                }
                hasGraphExtensions = true
              } else if (isInjector) {
                // It's an injector
                val metroFunction = metroFunctionOf(declaration, annotations)
                // key is the injected type wrapped in MembersInjector
                val contextKey = IrContextualTypeKey.from(declaration.regularParameters[0])
                val memberInjectorTypeKey =
                  contextKey.typeKey.copy(contextKey.typeKey.type.wrapInMembersInjector())
                val finalContextKey = contextKey.withIrTypeKey(memberInjectorTypeKey)

                // Check if the target is constructor-injected. We need to do this in IR too because
                // FIR will miss inherited injectors. https://github.com/ZacSweers/metro/issues/1606
                val hasInjectConstructor =
                  declaration.regularParameters[0]
                    .type
                    .rawTypeOrNull()
                    ?.findInjectableConstructor(false) != null

                if (hasInjectConstructor) {
                  // If the original declaration is in our compilation, report it. Otherwise fall
                  // through to the nearest available declaration to report.
                  val originalDeclaration = declaration.overriddenSymbolsSequence().last().owner
                  if (originalDeclaration.parentAsClass != graphDeclaration) {
                    val isExternal = originalDeclaration.isExternalParent
                    val middle =
                      if (isExternal) {
                        val callableId = originalDeclaration.callableId
                        // It's an external declaration, so make it clear which function
                        "the inherited '${callableId.callableName}' inject function from '${callableId.classId!!.asFqNameString()}'"
                      } else {
                        "this inject function"
                      }
                    metroContext.reportCompat(
                      originalDeclaration.takeUnless { isExternal } ?: graphDeclaration,
                      MetroDiagnostics.SUSPICIOUS_MEMBER_INJECT_FUNCTION,
                      "Injected class '${declaration.regularParameters[0].type.classFqName!!.asString()}' is constructor-injected and can be instantiated by Metro directly, so $middle is unnecessary.",
                    )
                  }
                }
                injectors += InjectorFunction(finalContextKey, metroFunction)
              } else {
                // Accessor or binds
                val metroFunction = metroFunctionOf(declaration, annotations)
                val contextKey =
                  IrContextualTypeKey.from(declaration, hasDefaultOverride = isOptionalBinding)
                if (metroFunction.annotations.isBinds) {
                  if (metroContext.platform.usesKlib()) {
                    bindsFunctions += (metroFunction to contextKey)
                  }
                } else {
                  accessors += GraphAccessor(contextKey, metroFunction, isOptionalBinding)
                }
              }
            }

            is IrProperty -> {
              // Can only be an accessor, binds, or graph extension
              val getter = declaration.getter!!

              // A type parameter can be a binding key, but can't name an extension factory.
              val rawType = getter.returnType.rawTypeOrNull()
              val extensionFactory = rawType?.takeIf {
                it.isAnnotatedWithAny(metroSymbols.classIds.graphExtensionFactoryAnnotations)
              }
              var isGraphExtension = extensionFactory != null
              var hasDefaultImplementation = false
              var isOptionalBinding = annotations.isOptionalBinding
              var qualifierMismatchData: Triple<IrAnnotation?, IrAnnotation?, IrProperty>? = null

              // Single pass through overridden symbols
              if (extensionFactory == null) {
                for (overridden in declaration.overriddenSymbolsSequence()) {
                  if (canDeferToDefaultImpl) {
                    if (
                      overridden.owner.getter?.modality == Modality.OPEN ||
                        overridden.owner.getter?.body != null
                    ) {
                      if (!isOptionalBinding) {
                        isOptionalBinding =
                          metroAnnotationsOf(
                              overridden.owner,
                              EnumSet.of(MetroAnnotations.Kind.OptionalBinding),
                            )
                            .isOptionalBinding
                      }
                      hasDefaultImplementation = getter.hasInheritedImplementation()
                      break
                    }
                  }

                  // Check if return type is a @GraphExtension or its factory
                  val returnType = overridden.owner.getter?.returnType ?: continue
                  val returnClass = returnType.classOrNull?.owner
                  if (returnClass != null) {
                    val returnsExtension =
                      returnClass.isAnnotatedWithAny(
                        metroSymbols.classIds.graphExtensionAnnotations,
                      )
                    if (returnsExtension) {
                      isGraphExtension = true
                      // Don't break - continue checking qualifiers
                    }
                  }

                  // Check qualifier consistency for non-binds accessors
                  if (qualifierMismatchData == null && !isGraphExtension && !annotations.isBinds) {
                    val overriddenGetter = overridden.owner.getter ?: continue
                    val overriddenQualifier =
                      overriddenGetter.metroAnnotations(metroSymbols.classIds).qualifier

                    if (overriddenQualifier != null) {
                      val expectedQualifier = metroAnnotationsOf(getter).qualifier

                      if (overriddenQualifier != expectedQualifier) {
                        qualifierMismatchData =
                          Triple(expectedQualifier, overriddenQualifier, overridden.owner)
                      }
                    }
                  }
                }
              }

              if (hasDefaultImplementation && !isOptionalBinding) continue

              // Report qualifier mismatch error if found
              if (qualifierMismatchData != null) {
                val (expectedQualifier, overriddenQualifier, overriddenProperty) =
                  qualifierMismatchData
                reportQualifierMismatch(
                  declaration,
                  expectedQualifier,
                  overriddenQualifier,
                  overriddenProperty,
                  false, // properties are never injectors
                )
              }

              // Abstract properties that return an @AssistedInject class create it directly.
              val canBeImplicitAssistedFactory =
                !isGraphExtension && !isBindsLike && !hasDefaultImplementation
              if (canBeImplicitAssistedFactory) {
                val implicitAssistedFactory =
                  implicitAssistedFactoryOrNull(getter, annotations, declaration)
                if (implicitAssistedFactory != null) {
                  implicitAssistedFactories += implicitAssistedFactory
                  continue
                }
              }

              val metroFunction = metroFunctionOf(getter, annotations)
              val contextKey =
                IrContextualTypeKey.from(getter, hasDefaultOverride = isOptionalBinding)
              if (isGraphExtension) {
                if (extensionFactory != null) {
                  // For factories, add them to accessors so they participate in the binding graph
                  accessors += GraphAccessor(contextKey, metroFunction, false)

                  // Also track it as a graph extension for metadata purposes
                  val samMethod = extensionFactory.singleAbstractFunction()
                  val graphExtensionType = samMethod.returnType
                  val graphExtensionTypeKey = IrTypeKey(graphExtensionType)
                  if (graphExtensionTypeKey != sourceGraphTypeKey) {
                    // Only add it to our graph extensions if it's not exposing itself
                    graphExtensions.getAndAdd(
                      graphExtensionTypeKey,
                      GraphExtensionAccessor(
                        metroFunction,
                        key = contextKey,
                        isFactory = true,
                        isFactorySAM = false,
                      ),
                    )
                  }
                } else {
                  // Regular graph extension
                  val isSamFunction =
                    metroFunction.ir.overriddenSymbolsSequence().any {
                      it.owner.parentClassOrNull?.classId in graphExtensionSupertypes
                    }
                  val functionParent = rawType?.parentClassOrNull
                  val finalContextKey =
                    if (
                      functionParent != null &&
                        functionParent.isAnnotatedWithAny(
                          metroSymbols.classIds.graphExtensionAnnotations,
                        )
                    ) {
                      IrContextualTypeKey(
                        IrTypeKey(functionParent.defaultType, functionParent.qualifierAnnotation()),
                        hasDefault = isOptionalBinding,
                      )
                    } else {
                      contextKey
                    }
                  graphExtensions.getAndAdd(
                    finalContextKey.typeKey,
                    GraphExtensionAccessor(
                      metroFunction,
                      key = finalContextKey,
                      isFactory = false,
                      isFactorySAM = isSamFunction,
                    ),
                  )
                }
                hasGraphExtensions = true
              } else {
                if (metroFunction.annotations.isBinds) {
                  if (metroContext.platform.usesKlib()) {
                    bindsFunctions += (metroFunction to contextKey)
                  }
                } else {
                  accessors += GraphAccessor(contextKey, metroFunction, isOptionalBinding)
                }
              }
            }
          }
        }
      }

      // Extension impls are built from the first creation member, so check this before that.
      checkExtensionCreationMembers()

      val creator = trace("Build creator") { buildCreator(diagnosticTag) }

      // For synthetic graph extensions, also track the original factory creator
      // This allows referencing original parameter declarations for reporting unused inputs
      val originalCreator =
        if (graphDeclaration.origin.isSyntheticGeneratedGraph) {
          trace("Look up original creator") { lookUpOriginalCreator() }
        } else {
          null
        }

      // Add parent node if it's a generated graph extension
      if (graphDeclaration.origin == Origins.GeneratedGraphExtension) {
        val extension = graphDeclaration.generatedGraphExtensionData!!
        val parentGraphClass = extension.parentGraph
        val graphTypeKey = extension.typeKey
        checkGraphSelfCycle(graphDeclaration, graphTypeKey, bindingStack)

        // Add its parent node
        val node =
          bindingStack.withEntry(
            IrBindingStack.Entry.generatedExtensionAt(
              IrContextualTypeKey(graphTypeKey),
              parentGraphClass.kotlinFqName.asString(),
            ),
          ) {
            nodeCache.getOrComputeNode(parentGraphClass, bindingStack, diagnosticTag)
          }
        parentGraph = node

        // Propagate dynamic type keys from parent graph to this graph extension
        // This ensures dynamic bindings from createDynamicGraph are available to child extensions
        // Only propagate entries with actual callables (non-empty sets), not container type markers
        // (empty sets). Container type keys are added as markers at construction time but shouldn't
        // be propagated to child extensions, as doing so would cause the child to skip the parent
        // context binding for the container type (needed as a dispatch receiver for class-based
        // binding containers).
        if (node is GraphNode.Local) {
          for ((key, callables) in node.dynamicTypeKeys) {
            if (callables.isNotEmpty()) {
              dynamicTypeKeys.getOrInit(key).addAll(callables)
            }
          }
        }
      }

      // First, add explicitly declared binding containers from the annotation
      // (for both regular and generated graphs)
      // We compute transitives twice (heavily cached) as we want to process merging for all
      // transitively included containers
      val directDeclaredContainers =
        trace("Compute direct declared containers") {
          buildSet {
            val classRefs =
              dependencyGraphAnno
                ?.bindingContainerClasses(includeModulesArg = options.enableDaggerRuntimeInterop)
                .orEmpty()

            for (ref in classRefs) {
              val rawClass = ref.classType.rawTypeOrNull() ?: continue
              annotationDeclaredBindingContainers[IrTypeKey(rawClass)] = ref
              add(rawClass)
            }
          }
        }

      val resolvedContainers =
        trace("Resolve direct containers") {
          bindingContainerResolver.resolve(directDeclaredContainers)
        }
      bindingContainers += resolvedContainers
      resolvedBindingContainers += resolvedContainers
      resolvedContainers.forEach(::manageBindingContainer)

      var contributionDecisions = graphDeclaration.contributionDecisions.orEmpty()

      // For regular graphs (not generated extensions/dynamic), aggregate binding containers
      // from scopes using IrContributionMerger to handle merging. This can't be done in FIR
      // since we can't modify the annotation there
      if (!graphDeclaration.origin.isSyntheticGeneratedGraph && aggregationScopes.isNotEmpty()) {
        trace("Merge scope contributions") {
          val excludes =
            dependencyGraphAnno?.excludedClasses().orEmpty().mapNotNullToSet {
              it.classType.rawTypeOrNull()?.classId
            }

          // TODO it kinda sucks that we compute this in both FIR and IR? Maybe we can do this in
          // FIR
          //  and generate a hint/holder annotation on the graph impl
          val contributions =
            nodeCache.contributionMerger.computeContributions(
              primaryScope = aggregationScopes.first(),
              allScopes = aggregationScopes,
              excluded = excludes,
              callingDeclaration = graphDeclaration,
            )
          contributionDecisions = contributions?.contributionDecisions.orEmpty()
          val containers = contributions?.bindingContainers?.values.orEmpty()
          // Add binding containers from merged contributions (already filtered)
          bindingContainers +=
            containers
              .mapNotNull { metroDeclarations.findBindingContainer(it) }
              .onEach(::manageBindingContainer)
        }
      } else {
        // For generated graphs (extensions/dynamic), just resolve transitive containers
        // (no replacement filtering needed since already processed by IrContributionMerger when
        // they were generated)
      }

      // Resolve transitive binding containers
      val allMergedContainers =
        trace("Resolve transitive containers") {
          val unresolvedRoots = bindingContainers.mapNotNullToSet {
            if (it in resolvedBindingContainers) null else it.ir
          }
          val newlyResolved = bindingContainerResolver.resolve(unresolvedRoots)
          newlyResolved.forEach(::manageBindingContainer)
          resolvedBindingContainers + newlyResolved
        }

      trace("Process transitive containers") {
        for (resolvedContainer in allMergedContainers) {
          val declaration = resolvedContainer.ir
          // The factory's dispatch receiver must match the implemented graph type.
          // Use the same type arguments when calling the factory creator.
          val container =
            if (declaration == graphDeclaration && declaration.typeParameters.isNotEmpty()) {
              val supertype = supertypes.first { it.classOrNull == declaration.symbol }
              resolvedContainer.withTypeSubstitution(declaration.deepRemapperFor(supertype))
            } else {
              resolvedContainer
            }

          val isDynamicContainer = container.ir in dynamicBindingContainers
          for ((_, factory) in container.providerFactories) {
            if (factory.annotations.isGraphPrivate) {
              graphPrivateKeys += factory.typeKey
            }
            val typeKey = factory.typeKey
            // Dynamic containers should override non-dynamic ones with the same typeKey
            val existingIsDynamic = typeKey in dynamicTypeKeys
            if (isDynamicContainer) {
              if (!existingIsDynamic) {
                // Dynamic overrides non-dynamic - clear existing and add new
                providerFactories[typeKey] = mutableListOf(factory)
              } else {
                // Both are dynamic - add to list for duplicate detection
                providerFactories.getAndAdd(typeKey, factory)
              }
              dynamicTypeKeys.getAndAdd(typeKey, factory)
            } else if (!existingIsDynamic) {
              // Neither is dynamic - add to list for duplicate detection
              providerFactories.getAndAdd(typeKey, factory)
            }
          }

          container.bindsMirror?.let { bindsMirror ->
            for (callable in bindsMirror.bindsCallables) {
              addBindsCallable(callable, isDynamic = isDynamicContainer)
            }
            for (callable in bindsMirror.multibindsCallables) {
              if (callable.callableMetadata.annotations.isGraphPrivate) {
                graphPrivateKeys += callable.typeKey
              }
              multibindsCallables += callable
              if (isDynamicContainer) {
                dynamicTypeKeys.getAndAdd(callable.typeKey, callable)
              }
            }
            for (callable in bindsMirror.optionalKeys) {
              if (callable.callableMetadata.annotations.isGraphPrivate) {
                graphPrivateKeys += callable.typeKey
              }
              optionalKeys.getAndAdd(callable.typeKey, callable)
              if (isDynamicContainer) {
                dynamicTypeKeys.getAndAdd(callable.typeKey, callable)
              }
            }
          }

          // Record an IC lookup of the container class
          trackClassLookup(graphDeclaration, container.ir)
        }
      }

      return trace("Finalize GraphNode") {
        writeDiagnostic("bindingContainers", "${diagnosticTag}.txt") {
          allMergedContainers.joinToString("\n") { it.ir.classId.toString() }
        }

        val graphNode =
          GraphNode.Local(
            sourceGraph = graphDeclaration,
            supertypes = supertypes.toList(),
            includedGraphNodes = includedGraphNodes,
            graphExtensions = graphExtensions,
            lifecycleCallbacks = lifecycleCallbacks,
            lifecycleClose = lifecycleClose,
            scopes = scopes,
            aggregationScopes = aggregationScopes,
            bindsCallables = bindsCallables,
            bindsFunctions = bindsFunctions.map { it.first },
            multibindsCallables = multibindsCallables,
            optionalKeys = optionalKeys,
            providerFactories = providerFactories,
            accessors = accessors,
            injectors = injectors,
            implicitAssistedFactories = implicitAssistedFactories,
            creator = creator,
            originalCreator = originalCreator,
            parentGraph = parentGraph,
            bindingContainers = managedBindingContainers,
            annotationDeclaredBindingContainers = annotationDeclaredBindingContainers,
            dynamicTypeKeys = dynamicTypeKeys,
            contributionDecisions = contributionDecisions,
            typeKey = graphTypeKey,
            graphPrivateKeys = graphPrivateKeys,
            publishedBindsKeys =
              trace("Compute published binds keys") {
                computePublishedBindsKeys(graphPrivateKeys, bindsCallables)
              },
          )

        resolveAssistedAccessors(graphNode)
        validateLifecycle(graphNode)

        // Check after creating a node for access to recursive allDependencies
        trace("Check scope overlap with parents") {
          val overlapErrors = mutableSetOf<String>()
          for (depNode in graphNode.allParentGraphs.values) {
            // If any intersect, report an error to onError with the intersecting types (including
            // which parent it is coming from)
            val overlaps = scopes.intersect(depNode.scopes)
            if (overlaps.isNotEmpty()) {
              for (overlap in overlaps) {
                overlapErrors +=
                  "- ${overlap.render(short = false)} (from ancestor '${depNode.sourceGraph.kotlinFqName}')"
              }
            }
          }
          if (overlapErrors.isNotEmpty()) {
            metroContext.reportCompat(
              graphDeclaration,
              MetroDiagnostics.METRO_ERROR,
              buildString {
                appendLine(
                  "Graph extension '${graphNode.sourceGraph.sourceGraphIfMetroGraph.kotlinFqName}' has overlapping scope annotations with ancestor graphs':",
                )
                for (overlap in overlapErrors) {
                  appendLine(overlap)
                }
              },
            )
            exitProcessing()
          }
        }

        // Flush any batched qualifier mismatch errors
        flushQualifierMismatchErrors()

        // Exit after collecting all errors
        if (hasErrors) {
          exitProcessing()
        }

        graphNode
      }
    }

    private fun buildExternalGraphOrBindingContainer(): GraphNode {
      // Read metadata if this is an extendable graph
      val includedGraphNodes = mutableMapOf<IrTypeKey, GraphNode>()
      val accessorsToCheck =
        if (isGraph) {
          // It's just an external graph, just read the declared types from it
          graphDeclaration
            .metroGraphOrFail // Doesn't cover contributed graphs but they're not visible anyway
            .allCallableMembers(
              excludeInheritedMembers = false,
              excludeCompanionObjectMembers = true,
            )
        } else {
          // Track overridden symbols so that we dedupe merged overrides in the final class
          val seenSymbols = mutableSetOf<IrSymbol>()
          // TODO single supertype pass
          supertypes.asSequence().flatMap { type ->
            type
              .rawType()
              .allCallableMembers(
                excludeInheritedMembers = false,
                excludeCompanionObjectMembers = true,
                functionFilter = { it.symbol !in seenSymbols },
                propertyFilter = {
                  val getterSymbol = it.getter?.symbol
                  getterSymbol != null && getterSymbol !in seenSymbols
                },
              )
              .onEach { seenSymbols += it.ir.overriddenSymbolsSequence() }
          }
        }

      val accessorNames =
        metroGraph?.metroMetadata?.dependency_graph?.accessor_callable_names.orEmpty().toSet()
      accessors +=
        accessorsToCheck
          .filter { it.isAccessorCandidate }
          // A compiled graph's implicit assisted factory members create a new instance on each
          // call, so they aren't bindings.
          .filterNot { isGraph && it.isImplicitAssistedFactoryAccessor(accessorNames) }
          .map { metroFunction ->
            GraphAccessor(
              IrContextualTypeKey.from(metroFunction.ir),
              metroFunction,
              metroFunction.annotations.isOptionalBinding,
            )
          }

      // TODO only if annotated @BindingContainer?
      if (isGraph) {
        // The graph proto lists only its own factories, so load inherited factories from each
        // container.
        for (type in supertypes) {
          val declaration = type.classOrNull?.owner ?: continue
          // Skip the metrograph, it won't have custom nested factories
          if (declaration == metroGraph) continue
          metroDeclarations.findBindingContainer(declaration)?.let { bindingContainer ->
            for ((_, factory) in bindingContainer.providerFactories) {
              providerFactories.getAndAdd(factory.typeKey, factory)
            }

            bindingContainer.bindsMirror?.let { bindsMirror ->
              for (callable in bindsMirror.bindsCallables) {
                addBindsCallable(callable, isDynamic = false)
              }
              multibindsCallables += bindsMirror.multibindsCallables
              for (callable in bindsMirror.optionalKeys) {
                optionalKeys.getAndAdd(callable.typeKey, callable)
              }
            }
          }
        }
      } else {
        metroDeclarations.providerFactoriesFor(metroGraph ?: graphDeclaration).forEach {
          (typeKey, factory) ->
          providerFactories.getAndAdd(typeKey, factory)
        }
      }

      // Collect graph-private keys from provider factories and binds callables
      val externalGraphPrivateKeys = mutableSetOf<IrTypeKey>()
      for ((_, factories) in providerFactories) {
        for (factory in factories) {
          if (factory.annotations.isGraphPrivate) {
            externalGraphPrivateKeys += factory.typeKey
          }
        }
      }
      for ((_, callables) in bindsCallables) {
        for (callable in callables) {
          if (callable.callableMetadata.annotations.isGraphPrivate) {
            externalGraphPrivateKeys += callable.typeKey
          }
        }
      }
      for (callable in multibindsCallables) {
        if (callable.callableMetadata.annotations.isGraphPrivate) {
          externalGraphPrivateKeys += callable.typeKey
        }
      }

      val dependentNode =
        GraphNode.External(
          sourceGraph = graphDeclaration,
          supertypes = supertypes.toList(),
          includedGraphNodes = includedGraphNodes,
          scopes = scopes,
          aggregationScopes = aggregationScopes,
          providerFactories = providerFactories,
          accessors = accessors,
          bindsCallables = bindsCallables,
          multibindsCallables = multibindsCallables,
          optionalKeys = optionalKeys,
          parentGraph = parentGraph,
          graphPrivateKeys = externalGraphPrivateKeys,
          publishedBindsKeys = computePublishedBindsKeys(externalGraphPrivateKeys, bindsCallables),
        )

      return dependentNode
    }
  }
}

/**
 * Computes published binds keys: non-private `@Binds` whose source is `@GraphPrivate`. These are
 * exposed to child graphs as parent-resolved dependencies, since the child can't inherit and
 * re-resolve the `@Binds` (the private original binding wouldn't be available).
 */
private fun computePublishedBindsKeys(
  graphPrivateKeys: Set<IrTypeKey>,
  bindsCallables: Map<IrTypeKey, List<BindsCallable>>,
): Set<IrTypeKey> {
  if (graphPrivateKeys.isEmpty()) return emptySet()
  return buildSet {
    for ((_, callables) in bindsCallables) {
      val callable = callables.firstOrNull() ?: continue
      val source = callable.source
      if (
        !callable.callableMetadata.annotations.isGraphPrivate &&
          source != null &&
          source in graphPrivateKeys
      ) {
        add(callable.typeKey)
      }
    }
  }
}
