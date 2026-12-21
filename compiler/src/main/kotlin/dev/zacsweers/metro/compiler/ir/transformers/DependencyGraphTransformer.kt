// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.CompanionMode
import dev.zacsweers.metro.compiler.ExitProcessingException
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.MetroLogger
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.diagnostics.DiagnosticSection
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnostic
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnosticId
import dev.zacsweers.metro.compiler.diagnostics.MetroSeverity
import dev.zacsweers.metro.compiler.diagnostics.Note
import dev.zacsweers.metro.compiler.diagnostics.buildText
import dev.zacsweers.metro.compiler.exitProcessing
import dev.zacsweers.metro.compiler.expectAs
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.graph.AnalysisOutput
import dev.zacsweers.metro.compiler.graph.LifecycleDiagnosticMessages
import dev.zacsweers.metro.compiler.graph.LocationDiagnostic
import dev.zacsweers.metro.compiler.graph.analyzePreparedGraph
import dev.zacsweers.metro.compiler.graph.toText
import dev.zacsweers.metro.compiler.ir.DiagnosticBatcher
import dev.zacsweers.metro.compiler.ir.GraphToProcess
import dev.zacsweers.metro.compiler.ir.IrBindingContainerResolver
import dev.zacsweers.metro.compiler.ir.IrBoundTypeResolver
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrContributionData
import dev.zacsweers.metro.compiler.ir.IrContributionMerger
import dev.zacsweers.metro.compiler.ir.IrContributions
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrScope
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MetroDeclarations
import dev.zacsweers.metro.compiler.ir.MetroSimpleFunction
import dev.zacsweers.metro.compiler.ir.NOOP_TYPE_REMAPPER
import dev.zacsweers.metro.compiler.ir.ParentContext
import dev.zacsweers.metro.compiler.ir.ParentContextReader
import dev.zacsweers.metro.compiler.ir.ProviderFactory
import dev.zacsweers.metro.compiler.ir.RuntimeTracingAvailability
import dev.zacsweers.metro.compiler.ir.UsedKeyCollector
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.chunkSupertypesIfNeeded
import dev.zacsweers.metro.compiler.ir.computePromotedParents
import dev.zacsweers.metro.compiler.ir.copyParameterDefaultValues
import dev.zacsweers.metro.compiler.ir.copyTo
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.deepRemapperFor
import dev.zacsweers.metro.compiler.ir.finalizeFakeOverride
import dev.zacsweers.metro.compiler.ir.getOrCreateGraphFactoryImplClassShell
import dev.zacsweers.metro.compiler.ir.graph.BindingGraphGenerator
import dev.zacsweers.metro.compiler.ir.graph.BindingLookupCache
import dev.zacsweers.metro.compiler.ir.graph.BindingPropertyContext
import dev.zacsweers.metro.compiler.ir.graph.ChildGraphScopeInfo
import dev.zacsweers.metro.compiler.ir.graph.GraphNode
import dev.zacsweers.metro.compiler.ir.graph.GraphNodes
import dev.zacsweers.metro.compiler.ir.graph.IrBinding
import dev.zacsweers.metro.compiler.ir.graph.IrBindingGraph
import dev.zacsweers.metro.compiler.ir.graph.IrBindingStack
import dev.zacsweers.metro.compiler.ir.graph.IrGraphExtensionGenerator
import dev.zacsweers.metro.compiler.ir.graph.IrGraphGenerator
import dev.zacsweers.metro.compiler.ir.graph.expressions.BindingExpressionDecorator
import dev.zacsweers.metro.compiler.ir.graph.generatedGraphExtensionData
import dev.zacsweers.metro.compiler.ir.graph.irInitializedGraph
import dev.zacsweers.metro.compiler.ir.graph.originalDeclarationIfOverride
import dev.zacsweers.metro.compiler.ir.graph.suspendInitCallback
import dev.zacsweers.metro.compiler.ir.graphFactoryGetterOrNull
import dev.zacsweers.metro.compiler.ir.implements
import dev.zacsweers.metro.compiler.ir.irCallConstructorWithSameParameters
import dev.zacsweers.metro.compiler.ir.irExprBodySafe
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.ir.isExternalParent
import dev.zacsweers.metro.compiler.ir.metroDumpKotlinLike
import dev.zacsweers.metro.compiler.ir.metroGraphOrFail
import dev.zacsweers.metro.compiler.ir.nestedClassOrNull
import dev.zacsweers.metro.compiler.ir.overriddenSymbolsSequence
import dev.zacsweers.metro.compiler.ir.padForConsole
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.render
import dev.zacsweers.metro.compiler.ir.reportCompat
import dev.zacsweers.metro.compiler.ir.requireNestedClass
import dev.zacsweers.metro.compiler.ir.resolveOverriddenTypeIfAny
import dev.zacsweers.metro.compiler.ir.sourceGraphIfMetroGraph
import dev.zacsweers.metro.compiler.ir.stubExpressionBody
import dev.zacsweers.metro.compiler.ir.supportsTracing
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.toDiagnosticSpan
import dev.zacsweers.metro.compiler.ir.toUnknownLocationContext
import dev.zacsweers.metro.compiler.ir.trackClassLookup
import dev.zacsweers.metro.compiler.ir.writeDiagnostic
import dev.zacsweers.metro.compiler.isGraphImpl
import dev.zacsweers.metro.compiler.isSyntheticGeneratedGraph
import dev.zacsweers.metro.compiler.mapToSet
import dev.zacsweers.metro.compiler.parallelMap
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.diagnosticTag
import dev.zacsweers.metro.compiler.tracing.trace
import java.util.concurrent.ForkJoinPool
import org.jetbrains.kotlin.descriptors.ModuleDescriptor
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrOverridableDeclaration
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.overrides.FakeOverrideBuilderStrategy
import org.jetbrains.kotlin.ir.overrides.IrFakeOverrideBuilder
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.companionObject
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.getAllSuperclasses
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.isInterface
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.parentClassOrNull
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.util.remapTypes
import org.jetbrains.kotlin.name.ClassId

/**
 * Result of validating a dependency graph. Contains all information needed to generate the graph
 * implementation in a subsequent phase.
 */
internal data class ValidationResult(
  val graphClassId: ClassId,
  val node: GraphNode.Local,
  val bindingGraph: IrBindingGraph,
  val sealResult: IrBindingGraph.BindingGraphResult,
  val graphExtensionGenerator: IrGraphExtensionGenerator,
  /** Child graph validation results to generate after this graph. */
  val childValidationResults: List<ValidationResult>,
  val hasErrors: Boolean,
)

/** A reported error can stop a root and its extensions while other roots continue. */
private class GraphTree {
  var aborted = false
    private set

  inline fun <T> process(block: () -> T): T? {
    if (aborted) {
      return null
    }

    return try {
      block()
    } catch (_: ExitProcessingException) {
      aborted = true
      null
    }
  }
}

/**
 * One graph's state across the prepare, analyze and finish phases. Units keep compiler lookups and
 * IR changes on the main compiler thread.
 */
private class GraphUnit(
  val tree: GraphTree,
  val graphClassId: ClassId,
  val dependencyGraphDeclaration: IrClass,
  val parentContextReader: ParentContextReader?,
  val node: GraphNode.Local,
  val bindingGraph: IrBindingGraph,
  val graphExtensionGenerator: IrGraphExtensionGenerator,
  val children: List<GraphUnit>,
  /** Null when the graph has no extensions. Then there are no child results to merge. */
  val extensions: PreparedExtensions?,
) {
  var hasErrors = false

  /** Set by finish before this graph's parent starts preparing its seal. */
  lateinit var validation: ValidationResult
}

/** The seal retains the graph's adjacency and keys. Keep it only until this depth finishes. */
private class PreparedGraph(
  val unit: GraphUnit,
  val seal: IrBindingGraph.PreparedSeal,
  val childValidationResults: List<ValidationResult>,
)

/** Extension state a parent needs to merge its children's validation results. */
private class PreparedExtensions(
  val prebuiltExtensionGraphs: Map<IrTypeKey, IrClass>,
  val directExtensions: Set<IrTypeKey>,
  val collectors: List<UsedKeyCollector>,
)

/** Combines a child's validation result with the keys it requests from its parent. */
private data class ExtensionValidationTask(
  val contributedGraphKey: IrTypeKey,
  val contributedGraph: IrClass,
  val accessor: MetroSimpleFunction,
  val isDirectExtension: Boolean,
  val validation: ValidationResult,
  val usedContextKeys: Set<IrContextualTypeKey>,
  /** Bindings the child reads that this parent could build the same way. */
  val sharedReads: Map<IrTypeKey, Set<IrTypeKey?>>,
)

@Inject
@SingleIn(IrScope::class)
internal class DependencyGraphTransformer(
  context: IrMetroContext,
  private val contributionData: IrContributionData,
  private val contributionMerger: IrContributionMerger,
  private val metroDeclarations: MetroDeclarations,
  private val bindingContainerResolver: IrBindingContainerResolver,
  private val boundTypeResolver: IrBoundTypeResolver,
  private val bindingExpressionDecorator: BindingExpressionDecorator,
  private val runtimeTracingAvailability: RuntimeTracingAvailability,
  traceScope: TraceScope,
) : IrMetroContext by context, TraceScope by traceScope {

  private val bindingLookupCache = BindingLookupCache()

  private val graphNodes =
    GraphNodes(this, metroDeclarations, bindingContainerResolver, contributionMerger)

  private var reportedRuntimeTracingUnavailable = false

  internal fun processGraphs(graphs: List<GraphToProcess>) {
    if (options.parallelThreads > 0) {
      processGraphBatch(graphs)
    } else {
      // The default inline mode can release each tree before building the next one.
      for (graph in graphs) {
        processGraphBatch(listOf(graph))
      }
    }
  }

  private fun processGraphBatch(graphs: List<GraphToProcess>) {
    val roots = graphs.mapNotNull(::prepareRoot)
    analyzeGraphTrees(roots)

    // Parent properties must exist before child implementations can reference them.
    for (root in roots) {
      root.tree.process {
        if (!root.validation.hasErrors) {
          generateDependencyGraph(root.validation, parentBindingContext = null)
        }
      }
    }
  }

  /**
   * For graphs annotated with `@MergeContributionsInIr`, FIR skipped the contribution-supertype
   * merge entirely. IR-only class generation also skips FIR-hidden contribution markers so metadata
   * doesn't reference classes generated later. Run the merger here in IR and append the merged
   * supertypes onto the generated `$$Impl` so the binding graph builder picks them up via
   * `allSupertypesSequence`.
   */
  internal fun applyIrContributionMergeIfNeeded(
    graphDeclaration: IrClass,
    graphAnnotation: IrConstructorCall,
    metroGraph: IrClass,
  ) {
    if (
      !options.generateClassesInIr &&
        !graphDeclaration.hasAnnotation(MetroIds.ClassIds.mergeContributionsInIr)
    ) {
      return
    }

    val contributions =
      contributionMerger.computeContributions(graphAnnotation, graphDeclaration) ?: return
    if (contributions.supertypes.isEmpty()) {
      return
    }

    val promotedParents = computePromotedParents(contributions, metroGraph)
    metroGraph.superTypes +=
      chunkSupertypesIfNeeded(contributions.supertypes, metroGraph, promotedParents)
    // FIR2IR populated metroGraph's fake overrides before this transformer ran, so the contribution
    // accessors we just added through new supertypes (markers, promoted parents, or chunks) are
    // missing. Rebuilding reconciles existing fake overrides with the new supertype hierarchy so
    // Metro's downstream IR pipeline can discover the accessors and synthesize implementations,
    // without producing duplicates for members like equals that already had FIR2IR overrides bound
    // to a different supertype path.
    IrFakeOverrideBuilder(irTypeSystemContext, MetroFakeOverrideBuilderStrategy, emptyList())
      .buildFakeOverridesForClass(metroGraph, oldSignatures = false)
    reconcileContributionOverrides(metroGraph, contributions)

    contributions.supertypes.forEach { marker ->
      marker.rawTypeOrNull()?.let { trackClassLookup(graphDeclaration, it) }
    }
    promotedParents.values.forEach { parent ->
      parent.rawTypeOrNull()?.let { trackClassLookup(graphDeclaration, it) }
    }
  }

  private fun reconcileContributionOverrides(metroGraph: IrClass, contributions: IrContributions) {
    val contributionClasses = contributions.supertypes.mapNotNull { it.rawTypeOrNull() }
    if (contributionClasses.isEmpty()) return

    val graphProperties = metroGraph.properties.groupBy { it.name }
    for (contributionProperty in contributionClasses.flatMap { it.properties }) {
      val matchingProperties = graphProperties[contributionProperty.name] ?: continue
      val contributionGetter = contributionProperty.getter ?: continue
      for (graphProperty in matchingProperties) {
        val graphGetter = graphProperty.getter ?: continue
        if (!graphGetter.hasSameParameterSignature(contributionGetter)) {
          // Matching properties by name alone can add an invalid overriddenSymbols link between
          // getters with different signatures.
          //
          // Example:
          // `val spaces` and `val Database.spaces` have valid overloads `getSpaces()` and
          // `getSpaces(Database)`. The Database extension receiver becomes an extra JVM parameter.
          //
          // Linking these getters as overrides corrupts the IR and can make the JVM backend emit
          // `getSpaces(Database)` twice.
          // https://github.com/ZacSweers/metro/issues/3082
          continue
        }
        graphProperty.addOverriddenSymbol(contributionProperty.symbol)
        graphGetter.addOverriddenSymbol(contributionGetter.symbol)
        graphProperty.setter?.let { graphSetter ->
          contributionProperty.setter?.let { graphSetter.addOverriddenSymbol(it.symbol) }
        }
      }
    }

    val graphFunctions = metroGraph.functions.groupBy { it.name }
    for (contributionFunction in contributionClasses.flatMap { it.functions }) {
      val matchingFunctions = graphFunctions[contributionFunction.name] ?: continue
      matchingFunctions
        .filter { it.hasSameParameterSignature(contributionFunction) }
        .forEach { it.addOverriddenSymbol(contributionFunction.symbol) }
    }
  }

  private fun IrSimpleFunction.hasSameParameterSignature(other: IrSimpleFunction): Boolean {
    val parameters = nonDispatchParameters
    val otherParameters = other.nonDispatchParameters
    if (parameters.size != otherParameters.size) {
      return false
    }
    return parameters.zip(otherParameters).all { (parameter, otherParameter) ->
      parameter.kind == otherParameter.kind && parameter.type == otherParameter.type
    }
  }

  private fun <S : IrSymbol> IrOverridableDeclaration<S>.addOverriddenSymbol(symbol: S) {
    if (symbol !in overriddenSymbols) {
      overriddenSymbols += symbol
    }
  }

  /** Build the initial binding graphs for one root and its complete extension tree. */
  private fun prepareRoot(graph: GraphToProcess): GraphUnit? {
    val declaration = graph.declaration
    if (declaration.isExternalParent) {
      // An externally compiled graph already has a generated class.
      return null
    }

    val tree = GraphTree()
    val tag = declaration.kotlinFqName.shortName().asString()
    return try {
      tree.process {
        trace("[$tag] Prepare dependency graph") {
          prepareDependencyGraph(
            tree,
            declaration.classIdOrFail,
            declaration,
            graph.dependencyGraphAnno,
            graph.graphImpl,
            parentContextReader = null,
            declaration.diagnosticTag,
          )
        }
      }
    } finally {
      // Each child has collected its inherited bindings. Another root can use the same extension.
      bindingLookupCache.clearGraphTree()
    }
  }

  /**
   * Checks that the parent doesn't return an extension directly when its init callbacks suspend.
   *
   * Only the extension's suspend factory runs those callbacks. FIR reports a direct accessor on the
   * graphs it sees in full. An accessor that merges in IR, like one contributed to another
   * extension, only shows up here.
   */
  private fun validateExtensionInit(
    parent: GraphNode.Local,
    extension: ExtensionValidationTask,
  ): Boolean {
    if (!extension.isDirectExtension) {
      return true
    }
    val child = extension.validation.node
    val suspendInit = child.metroGraphOrFail.suspendInitCallback() ?: return true
    val accessors = parent.graphExtensions.getValue(extension.contributedGraphKey)
    val directAccessor = accessors.firstOrNull { it.isSimpleAccessor } ?: return true
    val declaration =
      directAccessor.accessor.ir.propertyIfAccessorCompat
        .originalDeclarationIfOverride()
        .expectAs<IrDeclarationWithName>()
    val parentGraph = parent.sourceGraph.sourceGraphIfMetroGraph
    val childGraph = child.sourceGraph.sourceGraphIfMetroGraph
    val owner = declaration.parentClassOrNull ?: parentGraph
    reportCompat(
      sequenceOf(declaration, parentGraph),
      metroDiagnostics.DEPENDENCY_GRAPH_ERROR,
      LifecycleDiagnosticMessages.suspendInitNeedsFactoryCall(
        accessor = "${owner.name}.${declaration.name}",
        child = childGraph.name.asString(),
        callback = suspendInit.name.asString(),
      ),
    )
    return false
  }

  /**
   * Checks ownership before a generated extension binding is added to the parent.
   *
   * A closeable parent has to be able to close the extensions it creates. A parent that isn't
   * closeable doesn't track them, so whoever creates one closes it. That's only allowed when no
   * graph above the parent is closeable, because closing that graph couldn't reach the extension.
   */
  private fun validateExtensionCloseability(
    parent: GraphNode.Local,
    bindings: IrBindingGraph,
    extension: ExtensionValidationTask,
  ): Boolean {
    val child = extension.validation.node
    val childClose = child.lifecycleClose ?: return true
    val parentClose = parent.lifecycleClose
    if (parentClose?.isSuspend == true) {
      return true
    }
    if (parentClose != null && !childClose.isSuspend) {
      return true
    }
    val closeableAncestor =
      if (parentClose == null) {
        closeableAncestorOf(parent)
      } else {
        null
      }
    val isSelfManaged = parentClose == null && closeableAncestor == null
    if (isSelfManaged) {
      return true
    }
    val key = extension.contributedGraphKey
    val createsChild =
      parent.graphExtensions.getValue(key).any { accessor ->
        if (accessor.isFactory) {
          val factory = bindings.findBinding(accessor.key.typeKey, allowLookup = true)
          factory is IrBinding.GraphExtensionFactory
        } else {
          // An existing binding supplies the extension from its original owner.
          bindings.findBinding(key, allowLookup = true) == null
        }
      }
    if (!createsChild) {
      return true
    }
    val parentGraph = parent.sourceGraph.sourceGraphIfMetroGraph
    val childGraph = child.sourceGraph.sourceGraphIfMetroGraph
    val message =
      if (closeableAncestor == null) {
        LifecycleDiagnosticMessages.parentCannotCloseExtension(
          parentGraph.name.asString(),
          childGraph.name.asString(),
          childClose.isSuspend,
        )
      } else {
        LifecycleDiagnosticMessages.parentBreaksCloseChain(
          parent = parentGraph.name.asString(),
          child = childGraph.name.asString(),
          ancestor = closeableAncestor.sourceGraph.sourceGraphIfMetroGraph.name.asString(),
          suspendClose = childClose.isSuspend,
        )
      }
    reportCompat(parentGraph, metroDiagnostics.DEPENDENCY_GRAPH_ERROR, message)
    return false
  }

  /** The nearest graph above [node] that Metro generates `close()` for, or null. */
  private fun closeableAncestorOf(node: GraphNode.Local): GraphNode.Local? {
    var ancestor = node.parentGraph
    while (ancestor != null) {
      if (ancestor is GraphNode.Local && ancestor.lifecycleClose != null) {
        return ancestor
      }
      ancestor = ancestor.parentGraph
    }
    return null
  }

  /**
   * Prepares a complete extension tree before analysis starts. Child results determine parent
   * roots, so binding population and analysis proceed in bottom-up batches afterward.
   *
   * Generated nodes stay attached to this tree through parent-first code generation.
   */
  context(traceScope: TraceScope)
  private fun prepareDependencyGraph(
    tree: GraphTree,
    graphClassId: ClassId,
    dependencyGraphDeclaration: IrClass,
    dependencyGraphAnno: IrConstructorCall,
    metroGraph: IrClass,
    parentContextReader: ParentContextReader?,
    diagnosticTag: String,
  ): GraphUnit {
    val node =
      graphNodes.getOrComputeNode(
        dependencyGraphDeclaration,
        IrBindingStack(
          dependencyGraphDeclaration,
          metroContext.loggerFor(MetroLogger.Type.GraphNodeConstruction),
        ),
        diagnosticTag,
        metroGraph,
        dependencyGraphAnno,
      ) as GraphNode.Local

    // Generate creator functions
    trace("Implement creator functions") {
      implementCreatorFunctions(node.sourceGraph, node.creator, metroGraph)
    }

    val bindingGraph =
      trace("Build binding graph") {
        BindingGraphGenerator(
            metroContext,
            this,
            node,
            metroDeclarations,
            contributionData,
            parentContextReader,
            bindingLookupCache,
            boundTypeResolver,
          )
          .generate()
      }

    val graphExtensionGenerator =
      IrGraphExtensionGenerator(
        metroContext,
        contributionMerger,
        bindingContainerResolver,
        node.sourceGraph.metroGraphOrFail,
      )

    val childGraphs = mutableListOf<GraphUnit>()
    var extensions: PreparedExtensions? = null

    // Before validating/sealing the parent graph, analyze contributed child graphs to
    // determine any parent-scoped static bindings that are required by children and
    // add synthetic roots for them so they are materialized in the parent.
    if (node.graphExtensions.isNotEmpty()) {
      // Collect parent-available scoped binding keys to match against
      // @Binds not checked because they cannot be scoped!
      // The binding graph above uses parentContextReader for parent lookups. Reusing that context
      // here would add this graph to its own parent lookup. Suspend analysis would then find the
      // binding in this graph again and repeat the same lookup forever.
      val parentKeys = linkedSetOf<IrTypeKey>()

      // This instance
      parentKeys.add(node.typeKey)

      // @Provides
      node.providerFactories.values.flatten().forEach { providerFactory ->
        // A generic provider's key is a pattern, which children can never request.
        val isGenericProvider =
          providerFactory is ProviderFactory.Metro && providerFactory.isGeneric
        if (isGenericProvider) {
          return@forEach
        }

        if (providerFactory.annotations.isScoped) {
          // skip @GraphPrivate bindings
          if (providerFactory.typeKey !in node.graphPrivateKeys) {
            parentKeys.add(providerFactory.typeKey)
          }
        }
      }

      // Instance bindings
      node.creator?.parameters?.regularParameters?.forEach { parameter ->
        // skip @GraphPrivate bindings
        if (parameter.typeKey !in node.graphPrivateKeys) {
          // Make both provides and includes available
          parentKeys.add(parameter.typeKey)
        }
      }

      // Children use the container instance owned by this graph.
      for (bindingContainer in node.bindingContainers) {
        val typeKey = IrTypeKey(bindingContainer)
        if (typeKey !in node.graphPrivateKeys) {
          parentKeys.add(typeKey)
        }
      }

      // Published @Binds keys: non-private @Binds whose source is @GraphPrivate are exposed to
      // child graphs as parent-resolved dependencies (the child can't inherit the @Binds alias
      // since it can't resolve the private source type).
      parentKeys.addAll(node.publishedBindsKeys)

      // Included graph dependencies. Only include the current level, transitively included ones
      // will already be in the parent context
      for (included in node.includedGraphNodes.values) {
        parentKeys.addAll(included.publicAccessors)
      }

      // Two passes on graph extensions
      // Shallow first pass to create any keys for non-factory-returning types
      val directExtensions = mutableSetOf<IrTypeKey>()
      for ((typeKey, accessors) in node.graphExtensions) {
        if (typeKey in bindingGraph) continue // Skip if already in graph

        for (extensionAccessor in accessors) {
          if (extensionAccessor.isFactory) {
            // It's a factory returner instead
            parentKeys.add(extensionAccessor.key.typeKey)
            continue
          }

          if (!extensionAccessor.isFactorySAM) {
            parentKeys.add(typeKey)
            directExtensions.add(typeKey)
          }
        }
      }

      // Transform the contributed graphs
      // Build each extension's implementation class before preparing its graph node.
      // This adds nested classes to the parent graph's declarations list, which must not
      // happen concurrently with iteration over that list during graph node construction.
      val prebuiltExtensionGraphs =
        node.graphExtensions.entries.associate { (contributedGraphKey, accessors) ->
          val accessor = accessors.first()
          contributedGraphKey to
            graphExtensionGenerator.getOrBuildGraphExtensionImpl(
              contributedGraphKey,
              node.sourceGraph,
              accessor.accessor,
              accessor.factoryFunction,
            )
        }

      // Each child records its parent requests separately during graph preparation.
      val ownership =
        ParentContext.KeyOwnership(
          ownerGraphKey = node.typeKey,
          receiverParameter = node.metroGraphOrFail.thisReceiverOrFail,
          isSuspend = bindingGraph::isTransitivelySuspendForChild,
          createsFreshInstances = bindingGraph::createsFreshInstancesForChild,
        )
      val parentContext =
        ParentContext(
          metroContext = metroContext,
          keyOwnership = parentKeys.associateWith { ownership },
          levelScopes = listOf(ParentContext.LevelInfo(node.scopes.toSet(), ownership)),
          currentParentGraph = node.metroGraphOrFail,
          ancestorReader = parentContextReader,
          graphPrivateKeys =
            buildSet {
              parentContextReader?.graphPrivateKeys()?.let(::addAll)
              addAll(node.graphPrivateKeys)
            },
          parentGraphKey = node.typeKey,
          declaresSameBinding = bindingGraph::declaresSameBindingAs,
        )

      val collectors =
        node.graphExtensions.entries.map { (contributedGraphKey, _) ->
          val contributedGraph = prebuiltExtensionGraphs.getValue(contributedGraphKey)
          val collector = UsedKeyCollector()
          val childTag = contributedGraph.kotlinFqName.shortName().asString()
          childGraphs +=
            trace("[$childTag] Prepare child graph") {
              prepareDependencyGraph(
                tree,
                contributedGraph.classIdOrFail,
                contributedGraph,
                contributedGraph.annotationsIn(metroSymbols.dependencyGraphAnnotations).single(),
                contributedGraph,
                parentContext.asReader(collector),
                diagnosticTag,
              )
            }
          collector
        }

      extensions = PreparedExtensions(prebuiltExtensionGraphs, directExtensions, collectors)
    }

    return GraphUnit(
      tree = tree,
      graphClassId = graphClassId,
      dependencyGraphDeclaration = dependencyGraphDeclaration,
      parentContextReader = parentContextReader,
      node = node,
      bindingGraph = bindingGraph,
      graphExtensionGenerator = graphExtensionGenerator,
      children = childGraphs,
      extensions = extensions,
    )
  }

  /** Merges validated children into [unit]'s binding graph. Runs on the main compiler thread. */
  private fun mergeChildResults(unit: GraphUnit, childValidationResults: List<ValidationResult>) {
    val extensions = unit.extensions
    if (extensions == null) {
      return
    }

    val node = unit.node
    val bindingGraph = unit.bindingGraph
    val prebuiltExtensionGraphs = extensions.prebuiltExtensionGraphs
    val directExtensions = extensions.directExtensions
    val collectors = extensions.collectors

    val extensionTasks =
      node.graphExtensions.entries.mapIndexed { index, (key, accessors) ->
        ExtensionValidationTask(
          contributedGraphKey = key,
          contributedGraph = prebuiltExtensionGraphs.getValue(key),
          accessor = accessors.first().accessor,
          isDirectExtension = key in directExtensions,
          validation = childValidationResults[index],
          usedContextKeys = collectors[index].keys(),
          sharedReads = collectors[index].sharedReads(),
        )
      }

    // Merge results sequentially
    for (task in extensionTasks) {
      if (task.validation.hasErrors) {
        unit.hasErrors = true
        continue
      }

      if (!validateExtensionCloseability(node, bindingGraph, task)) {
        unit.hasErrors = true
      }
      if (!validateExtensionInit(node, task)) {
        unit.hasErrors = true
      }

      if (task.isDirectExtension) {
        val binding =
          IrBinding.GraphExtension(
            typeKey = task.contributedGraphKey,
            parent = node.sourceGraph,
            accessor = task.accessor.ir,
            parentGraphKey = node.typeKey,
          )

        bindingGraph.addBinding(task.contributedGraphKey, binding, IrBindingStack.empty())

        bindingGraph.keep(
          binding.contextualTypeKey,
          IrBindingStack.Entry.generatedExtensionAt(
            binding.contextualTypeKey,
            node.sourceGraph.kotlinFqName.asString(),
            task.accessor.ir,
          ),
        )
      }

      writeDiagnostic(
        "parent-keys-used",
        { "${node.sourceGraph.name}-by-${task.contributedGraph.name}.txt" },
      ) {
        task.usedContextKeys.sortedBy { it.typeKey }.joinToString(separator = "\n")
      }

      for (contextKey in task.usedContextKeys) {
        bindingGraph.keep(contextKey, IrBindingStack.Entry.simpleTypeRef(contextKey))
        bindingGraph.reserveContextKey(contextKey)
      }

      for ((key, consumers) in task.sharedReads) {
        bindingGraph.reserveSharedRead(key, consumers)
      }
    }
  }

  /** Merges child results and prepares [unit]'s seal on the main compiler thread. */
  private fun prepareGraph(unit: GraphUnit): PreparedGraph {
    val node = unit.node
    val bindingGraph = unit.bindingGraph
    val dependencyGraphDeclaration = unit.dependencyGraphDeclaration
    val parentContextReader = unit.parentContextReader

    val childValidationResults = unit.children.map { it.validation }
    mergeChildResults(unit, childValidationResults)

    // Validate that no accessor exposes a @GraphPrivate binding
    if (node.graphPrivateKeys.isNotEmpty()) {
      val privateBindingErrors = DiagnosticBatcher()
      for (accessor in node.accessors) {
        val annotations = accessor.metroFunction.annotations
        val accessorDeclaresGraphPrivateMultibinds =
          annotations.isGraphPrivate && annotations.isMultibinds
        if (accessorDeclaresGraphPrivateMultibinds) {
          continue
        }
        if (accessor.contextKey.typeKey in node.graphPrivateKeys) {
          // Resolve to the source declaration (the user-authored property/function in the
          // interface, not the fake override in the generated impl class)
          val accessorIr = accessor.metroFunction.ir
          val sourceDeclaration: IrDeclaration =
            accessorIr.correspondingPropertySymbol?.owner?.resolveOverriddenTypeIfAny()
              ?: accessorIr.resolveOverriddenTypeIfAny()
          privateBindingErrors.add(
            factory = metroDiagnostics.PRIVATE_BINDING_ERROR,
            candidates = sequenceOf(sourceDeclaration, dependencyGraphDeclaration),
            message =
              "Cannot expose @GraphPrivate binding '${accessor.contextKey.typeKey.renderForDiagnostic(short = false)}' as a graph accessor. @GraphPrivate bindings are confined to the graph they are provided in.",
          )
        }
      }
      if (!privateBindingErrors.isEmpty) {
        privateBindingErrors.flush()
        unit.hasErrors = true
      }
    }

    val childGraphScopes =
      childValidationResults
        .filter { !it.hasErrors }
        .map { child ->
          ChildGraphScopeInfo(
            graphName = child.node.sourceGraph.sourceGraphIfMetroGraph.name.asString(),
            directlyProvidedKeys = child.node.directlyProvidedKeys,
            reachableKeys = child.sealResult.reachableKeys,
            scopeNames = child.node.aggregationScopes,
          )
        }

    if (runtimeTracingAvailability.isAvailable() && parentContextReader == null) {
      val tracerType = metroSymbols.tracer!!.defaultType
      val tracerContextKey = IrContextualTypeKey(IrTypeKey(tracerType))
      bindingGraph.keep(tracerContextKey, IrBindingStack.Entry.simpleTypeRef(tracerContextKey))
    }

    val preparedSeal =
      bindingGraph.prepareSeal(childGraphScopes) { errors ->
        val batcher = DiagnosticBatcher()
        for (error in errors) {
          batcher.add(
            factory = error.factory,
            candidates = sequenceOf(error.declaration, dependencyGraphDeclaration),
            message = error.message,
          )
        }
        batcher.flush()
      }

    return PreparedGraph(unit, preparedSeal, childValidationResults)
  }

  /** Maps the worker's result back to IR keys on the main compiler thread. */
  private fun finishGraph(prepared: PreparedGraph, output: AnalysisOutput): ValidationResult {
    val sealResult = prepared.seal.finish(output)
    val unit = prepared.unit
    val node = unit.node
    val bindingGraph = unit.bindingGraph
    val parentContextReader = unit.parentContextReader

    sealResult.reportUnusedInputs(unit.dependencyGraphDeclaration)

    if (sealResult.hasErrors) {
      unit.hasErrors = true
    }

    // Build validation result (may have errors - caller will check)
    val validationResult =
      ValidationResult(
        graphClassId = unit.graphClassId,
        node = node,
        bindingGraph = bindingGraph,
        sealResult = sealResult,
        graphExtensionGenerator = unit.graphExtensionGenerator,
        childValidationResults = prepared.childValidationResults,
        hasErrors = unit.hasErrors,
      )

    if (unit.hasErrors) {
      // Return early with errors - caller will handle
      return validationResult
    }

    // Mark bindings from enclosing parents to ensure they're generated there
    // Only applicable in graph extensions
    if (parentContextReader != null) {
      for (key in sealResult.reachableKeys) {
        val isSelfKey =
          key == node.typeKey || key == node.metroGraph?.generatedGraphExtensionData?.typeKey
        if (!isSelfKey && key in parentContextReader) {
          @Suppress("RETURN_VALUE_NOT_USED") parentContextReader.mark(key)
        }
      }
    }

    writeDiagnostic(
      "graph-dump",
      { "${node.sourceGraph.kotlinFqName.asString().replace(".", "-")}.txt" },
    ) {
      bindingGraph.dumpGraph(node.sourceGraph.kotlinFqName.asString(), short = false)
    }

    return validationResult
  }

  /**
   * Children determine which parent bindings to keep. Each depth must finish before we prepare the
   * next one. Independent trees can share a batch at every depth, including their roots.
   */
  private fun analyzeGraphTrees(roots: List<GraphUnit>) {
    val levels = mutableListOf<List<GraphUnit>>()
    var current = roots
    while (current.isNotEmpty()) {
      levels.add(current)
      current = current.flatMap { it.children }
    }

    val pool = irLazy { ForkJoinPool(options.parallelThreads) }
    try {
      for (level in levels.asReversed()) {
        analyzeLevel(level, pool)
      }
    } finally {
      if (pool.isInitialized()) {
        pool.value.shutdown()
      }
    }
  }

  /** Every batch joins before the pipeline can populate more bindings or touch compiler state. */
  private fun analyzeLevel(level: List<GraphUnit>, pool: Lazy<ForkJoinPool>) {
    val prepared = level.mapNotNull { unit -> unit.tree.process { prepareGraph(unit) } }

    // A sibling may have aborted the tree after another sibling prepared its seal.
    val active = prepared.filterNot { it.unit.tree.aborted }
    val inputs = active.map { it.seal.analysisInput }
    val outputs =
      if (inputs.size > 1 && options.parallelThreads > 0) {
        // The ambient trace scope is this transformer. Workers get only tracing and primitive
        // inputs.
        val workerTraceScope = TraceScope(tracer, category)
        inputs.parallelMap(pool.value) { input ->
          with(workerTraceScope) { analyzePreparedGraph(input) }
        }
      } else {
        inputs.map { analyzePreparedGraph(it) }
      }

    for ((index, graph) in active.withIndex()) {
      val unit = graph.unit
      unit.tree.process { unit.validation = finishGraph(graph, outputs[index]) }
    }
  }

  private fun IrBindingGraph.BindingGraphResult.reportUnusedInputs(graphDeclaration: IrClass) {
    // IR runs in CLI-only contexts, so IDE-only severities resolve to NONE here.
    val severity = options.unusedGraphInputsSeverity.resolve(isIde = false)
    if (!severity.isEnabled) return

    if (unusedKeys.isEmpty()) return

    val (diagnosticFactory, metroSeverity) =
      when (severity) {
        WARN -> metroDiagnostics.UNUSED_GRAPH_INPUT_WARNING to MetroSeverity.WARNING
        ERROR -> metroDiagnostics.UNUSED_GRAPH_INPUT_ERROR to MetroSeverity.ERROR
        // Already checked above, but for exhaustive when
        else -> return
      }

    val unusedGraphInputs = unusedKeys.values.filterNotNull().sortedBy { it.typeKey }

    data class UnusedInputReport(
      val message: String,
      val irElement: IrElement?,
      val reportableDeclaration: IrDeclaration?,
    )

    val reports = unusedGraphInputs.map { unusedBinding ->
      val sourceLocationAvailable =
        unusedBinding.irElement != null ||
          unusedBinding.reportableDeclaration?.toDiagnosticSpan() != null
      val unknownLocationContext =
        if (sourceLocationAvailable) {
          null
        } else {
          (unusedBinding.reportableDeclaration ?: graphDeclaration).toUnknownLocationContext(
            unusedBinding.typeKey,
            subject = "graph input",
          )
        }
      val notes = buildList {
        // Show a hint of what direct node is including this, if any
        unusedBinding.typeKey.type.rawTypeOrNull()?.let { containerClass ->
          // Intermediate containers may have been visited without caching their own closure.
          val transitivelyIncluded =
            bindingContainerResolver.resolve(containerClass).mapToSet { it.typeKey }
          val transitivelyUsed =
            sortedKeys.intersect(transitivelyIncluded).minus(unusedBinding.typeKey)
          if (transitivelyUsed.isNotEmpty()) {
            add(
              Note.help(
                buildText {
                  append("the following binding containers are used and transitively included by ")
                  append(unusedBinding.typeKey.toText())
                  append(", consider including them directly instead: ")
                  transitivelyUsed.sorted().forEachIndexed { index, key ->
                    if (index > 0) append(", ")
                    append(key.toText())
                  }
                },
              ),
            )
          }
        }
        unknownLocationContext?.notes?.let(::addAll)
      }
      val diagnostic =
        MetroDiagnostic(
          id = MetroDiagnosticId.UNUSED_GRAPH_INPUTS,
          severity = metroSeverity,
          title =
            buildText {
              append("Graph input ")
              append(unusedBinding.typeKey.toText())
              append(" is unused and can be removed")
            },
          sections =
            if (unknownLocationContext == null) {
              emptyList()
            } else {
              listOf(
                DiagnosticSection.Locations(
                  header = null,
                  items =
                    listOf(
                      LocationDiagnostic(
                          location = LocationDiagnostic.NO_SOURCE_LOCATION,
                          description = null,
                          locationContext = unknownLocationContext.description,
                          notes = unknownLocationContext.notes,
                        )
                        .toLocatedItem(),
                    ),
                ),
              )
            },
          notes = notes,
        )
      UnusedInputReport(
        render(diagnostic),
        unusedBinding.irElement,
        unusedBinding.reportableDeclaration,
      )
    }

    // Partition: reports with irElement can be reported directly (unique per element)
    // Reports without irElement need batching by declaration
    val (withElement, withoutElement) = reports.partition { it.irElement != null }
    for (report in withElement) {
      with(compatContext) {
        diagnosticReporter.reportAt(
          report.irElement!!,
          graphDeclaration.file,
          diagnosticFactory,
          report.message.padForConsole(),
        )
      }
    }

    if (withoutElement.isNotEmpty()) {
      val graphDeclarationSource =
        if (graphDeclaration.origin.isGraphImpl) {
          graphDeclaration.getAllSuperclasses().find {
            it.isAnnotatedWithAny(metroSymbols.classIds.graphExtensionAnnotations)
          }
        } else {
          graphDeclaration
        }

      val batcher = DiagnosticBatcher()
      for (report in withoutElement) {
        batcher.add(
          factory = diagnosticFactory,
          candidates = sequenceOf(report.reportableDeclaration, graphDeclarationSource),
          message = report.message,
          includeDeclarationContext = false,
        )
      }
      batcher.flush()
    }
  }

  /**
   * Generates a dependency graph implementation from a validated [ValidationResult].
   *
   * This phase runs after all graphs have been validated. It generates parent graphs first, then
   * children, so that children can resolve property access tokens against the parent's finalized
   * [BindingPropertyContext].
   *
   * @param validationResult The validation result to generate
   * @param parentBindingContext Parent graph's binding property context for hierarchical lookup.
   *   Null for root graphs.
   */
  context(traceScope: TraceScope)
  private fun generateDependencyGraph(
    validationResult: ValidationResult,
    parentBindingContext: BindingPropertyContext?,
  ) {
    val node = validationResult.node
    val metroGraph = node.metroGraphOrFail

    trace("[${metroGraph.kotlinFqName.shortName().asString()}] Generate graph") {
      try {
        reportRuntimeTracingUnavailableOnce(metroGraph)
        // Generate this graph's implementation. The generator's constructor does non-trivial
        // work (name-allocator preallocation over graph properties/nested classes), so trace it
        // separately from generate() to keep that cost visible instead of an opaque leading gap.
        val generator =
          trace("Construct IrGraphGenerator") {
            IrGraphGenerator(
              metroContext = metroContext,
              traceScope = this,
              diagnosticTag = metroGraph.diagnosticTag,
              graphNodesByClass = graphNodes::get,
              node = node,
              graphClass = metroGraph,
              bindingGraph = validationResult.bindingGraph,
              sealResult = validationResult.sealResult,
              metroDeclarations = metroDeclarations,
              graphExtensionGenerator = validationResult.graphExtensionGenerator,
              bindingExpressionDecorator = bindingExpressionDecorator,
              runtimeTracingAvailability = runtimeTracingAvailability,
              parentBindingContext = parentBindingContext,
            )
          }
        val bindingPropertyContext = generator.generate()

        // Generate child graphs with this graph's binding context as their parent
        for (childResult in validationResult.childValidationResults) {
          generateDependencyGraph(childResult, parentBindingContext = bindingPropertyContext)
        }
      } catch (e: Exception) {
        if (e is ExitProcessingException) {
          // Implement unimplemented overrides to reduce noise in failure output
          // Otherwise compiler may complain that these are invalid bytecode
          implementCreatorFunctions(
            node.sourceGraph,
            node.creator,
            node.sourceGraph.metroGraphOrFail,
          )

          node.accessors
            .asSequence()
            .map { it.metroFunction.ir }
            .plus(node.injectors.map { it.metroFunction.ir })
            .plus(node.bindsCallables.values.flatten().map { it.callableMetadata.function })
            .plus(node.graphExtensions.flatMap { it.value }.map { it.accessor.ir })
            .plus(listOfNotNull(node.lifecycleClose))
            .filterNot { it.isExternalParent }
            .forEach { function ->
              with(function) {
                val declarationToFinalize =
                  propertyIfAccessorCompat.expectAs<IrOverridableDeclaration<*>>()
                if (declarationToFinalize.isFakeOverride) {
                  declarationToFinalize.finalizeFakeOverride(
                    metroGraph.thisReceiverOrFail.copyTo(this),
                  )
                  body =
                    if (returnType != pluginContext.irBuiltIns.unitType) {
                      stubExpressionBody(
                        "Graph transform failed. If you're seeing this at runtime, it means that the Metro compiler plugin reported a compiler error but kotlinc for some reason didn't fail the build!",
                      )
                    } else {
                      pluginContext.createIrBuilder(symbol).run {
                        irBlockBody { +irReturn(irGetObject(pluginContext.irBuiltIns.unitClass)) }
                      }
                    }
                }
              }
            }
          throw e
        }
        throw AssertionError(
            "Code gen exception while processing ${node.sourceGraph.classIdOrFail}. ${e.message}",
            e,
          )
          .apply {
            // Don't fill in the stacktrace here as it's not relevant to the issue
            setStackTrace(emptyArray())
          }
      }
    }

    metroGraph.dumpToMetroLog()

    writeDiagnostic(
      "graph-dumpKotlin",
      { "${node.sourceGraph.kotlinFqName.asString().replace(".", "-")}.kt" },
    ) {
      with(compatContext) { metroGraph.metroDumpKotlinLike() }
    }
  }

  private fun reportRuntimeTracingUnavailableOnce(metroGraph: IrClass) {
    val reason = runtimeTracingAvailability.unavailableReason ?: return
    if (!options.enableRuntimeTracing || !platform.supportsTracing()) return
    if (!reportedRuntimeTracingUnavailable) {
      reportCompat(metroGraph, metroDiagnostics.METRO_TRACE_ERROR, reason)
      reportedRuntimeTracingUnavailable = true
    }
    exitProcessing()
  }

  /** Completes root graph creator bodies for the selected companion mode. */
  private fun implementCreatorFunctions(
    sourceGraph: IrClass,
    creator: GraphNode.Creator?,
    metroGraph: IrClass,
  ) {
    // Graph extensions have no static creators and may have no companion object. Dynamic graphs
    // implement their creators elsewhere.
    if (sourceGraph.origin.isSyntheticGeneratedGraph) {
      return
    }
    val mode = options.companionMode
    val generatesCompanionCreators = mode.generatesCompanionCreators
    val companion =
      if (generatesCompanionCreators) {
        sourceGraph.companionObject()
      } else {
        null
      }
    val factoryCreator = creator?.expectAsOrNull<GraphNode.Creator.Factory>()

    // The hidden factory remains available in every mode for first-class factory intrinsics.
    val factoryImpl = factoryCreator?.type?.graphFactoryImplClass()
    val companionCreator =
      if (factoryCreator != null && factoryImpl != null) {
        implementGraphFactoryCreators(factoryCreator, factoryImpl, companion, metroGraph)
      } else if (companion != null) {
        val invokeCreator =
          companion.functions.single {
            it.origin == Origins.MetroGraphCreatorsObjectInvokeDeclaration
          }
        implementGraphConstructorCall(invokeCreator, metroGraph)
        invokeCreator
      } else {
        null
      }

    if (mode.generatesBlockCreators) {
      implementCompanionBlockCreator(
        sourceGraph,
        factoryCreator,
        factoryImpl,
        companionCreator,
        metroGraph,
      )
    }
    companion?.dumpToMetroLog()
  }

  /** Implements the hidden factory and, when there is one, the companion's creator. */
  private fun implementGraphFactoryCreators(
    creator: GraphNode.Creator.Factory,
    factoryImpl: IrClass,
    companion: IrClass?,
    metroGraph: IrClass,
  ): IrSimpleFunction? {
    // Implement the SAM in the factory's hidden `Impl` object. IR-generated factory objects inherit
    // it as a fake override.
    val factoryOverride =
      factoryImpl.functions.single {
        it.origin == Origins.MetroGraphCreatorsObjectInvokeDeclaration ||
          creator.function.symbol in it.overriddenSymbolsSequence()
      }
    implementGraphConstructorCall(factoryOverride, metroGraph)
    if (companion == null) {
      return null
    }

    val companionImplementsFactory =
      creator.type.isInterface && companion.implements(creator.type.classIdOrFail)
    if (companionImplementsFactory) {
      // Implement the interface creator function directly in this companion object
      val companionCreator =
        companion.functions.single {
          it.origin == Origins.MetroGraphCreatorsObjectInvokeDeclaration
        }
      implementGraphConstructorCall(companionCreator, metroGraph)
      return companionCreator
    }

    val factoryGetter =
      companion.graphFactoryGetterOrNull(creator.type)
        ?: reportCompilerBug("No factory() getter on ${companion.kotlinFqName}")
    // Implement the factory() function to return the hidden factory instance. User-defined
    // factory() bodies stay intact.
    if (factoryGetter.origin == Origins.MetroGraphFactoryCompanionGetter) {
      factoryGetter.body =
        pluginContext.createIrBuilder(factoryGetter.symbol).run {
          irExprBodySafe(irGetObject(factoryImpl.symbol))
        }
    }
    return factoryGetter
  }

  /**
   * Gives [function] a body that calls [target] on the [receiver] object. It passes its own
   * parameters and type parameters through.
   */
  private fun implementForwardingCall(
    function: IrSimpleFunction,
    target: IrSimpleFunction,
    receiver: IrClass,
  ) {
    function.body =
      pluginContext.createIrBuilder(function.symbol).run {
        irExprBodySafe(
          irInvoke(
            callee = target.symbol,
            dispatchReceiver = irGetObject(receiver.symbol),
            args = function.nonDispatchParameters.map { irGet(it) },
            typeArgs = function.typeParameters.map { it.defaultType },
          ),
        )
      }
  }

  /**
   * Gives a graph creator a body that calls the graph's constructor. Inherited factory methods are
   * finalized first. A suspend creator also runs the graph's suspend init callbacks before it
   * returns the graph.
   */
  private fun implementGraphConstructorCall(function: IrSimpleFunction, metroGraph: IrClass) {
    if (function.isFakeOverride) {
      function.finalizeFakeOverride(function.parentAsClass.thisReceiverOrFail)
    }
    function.body =
      pluginContext.createIrBuilder(function.symbol).run {
        irExprBodySafe(
          irInitializedGraph(
            graph = metroGraph,
            construction =
              irCallConstructorWithSameParameters(function, metroGraph.primaryConstructor!!.symbol),
            isSuspendCreator = function.isSuspend,
          ),
        )
      }
  }

  /** Completes the receiverless creator declared by modes that require companion blocks. */
  private fun implementCompanionBlockCreator(
    sourceGraph: IrClass,
    factoryCreator: GraphNode.Creator.Factory?,
    factoryImpl: IrClass?,
    companionCreator: IrSimpleFunction?,
    metroGraph: IrClass,
  ) {
    val staticCreator =
      sourceGraph.functions.single {
        it.origin == Origins.MetroGraphCreatorsObjectInvokeDeclaration ||
          it.origin == Origins.MetroGraphFactoryCompanionGetter
      }
    val constructsGraph = staticCreator.origin == Origins.MetroGraphCreatorsObjectInvokeDeclaration

    // Compatibility creators delegate to a companion creator of the same kind. A companion that
    // implements the graph only has factory(), so that graph's creator constructs it directly.
    val canonicalFunction =
      if (options.companionMode == CompanionMode.COMPATIBILITY) {
        companionCreator?.takeIf { it.origin == staticCreator.origin }
      } else {
        null
      }

    if (canonicalFunction != null) {
      val canonicalCompanion = canonicalFunction.parentAsClass
      if (factoryCreator != null && constructsGraph) {
        copyGraphCreatorDefaults(staticCreator, factoryCreator, canonicalCompanion)
      }

      implementForwardingCall(staticCreator, canonicalFunction, canonicalCompanion)
    } else if (constructsGraph) {
      if (factoryCreator != null) {
        val hiddenFactory =
          checkNotNull(factoryImpl) {
            "No hidden factory found for ${factoryCreator.type.kotlinFqName}"
          }
        copyGraphCreatorDefaults(staticCreator, factoryCreator, hiddenFactory)
      }
      implementGraphConstructorCall(staticCreator, metroGraph)
    } else {
      // Abstract-class factories expose factory() and return the hidden factory singleton.
      val hiddenFactory =
        checkNotNull(factoryImpl) { "No hidden factory found for ${sourceGraph.kotlinFqName}" }
      staticCreator.body =
        pluginContext.createIrBuilder(staticCreator.symbol).run {
          irExprBodySafe(irGetObject(hiddenFactory.symbol))
        }
    }

    // Kotlin's class serializer omits FIR extension members in the static scope.
    metadataDeclarationRegistrarCompat.registerFunctionAsMetadataVisible(staticCreator)
  }

  /** Copies factory defaults to a static creator. [receiver] replaces `this` in copied defaults. */
  private fun copyGraphCreatorDefaults(
    staticCreator: IrSimpleFunction,
    factoryCreator: GraphNode.Creator.Factory,
    receiver: IrClass,
  ) {
    val targetParameters = staticCreator.regularParameters
    if (targetParameters.none { it.defaultValue != null }) {
      return
    }
    val factoryFunction = factoryCreator.function
    val declarations =
      sequenceOf(factoryFunction) + factoryFunction.overriddenSymbolsSequence().map { it.owner }
    for (declaration in declarations) {
      // FIR only gives the creator defaults declared in the graph's file. Other files can come
      // from a previous build's output during incremental compilation.
      if (declaration.fileOrNull != staticCreator.fileOrNull) {
        continue
      }
      copyParameterDefaultValues(
        providerFunction = declaration,
        sourceMetroParameters = factoryCreator.parameters,
        sourceParameters = declaration.regularParameters,
        targetParameters = targetParameters,
        containerParameter = null,
        preserveAllDefaults = true,
        receiverExpression = {
          pluginContext.createIrBuilder(staticCreator.symbol).irGetObject(receiver.symbol)
        },
      )
    }
    // Inherited defaults can use a generic supertype's type parameters, like `emptyList<T>()`.
    // Those parameters aren't in scope on the static creator, so substitute the factory's type
    // arguments.
    val factoryClass = factoryCreator.type
    val remapper = factoryClass.deepRemapperFor(factoryClass.defaultType)
    if (remapper !== NOOP_TYPE_REMAPPER) {
      for (parameter in targetParameters) {
        parameter.defaultValue?.remapTypes(remapper)
      }
    }
  }

  private fun IrClass.graphFactoryImplClass(): IrClass {
    nestedClassOrNull(MetroIds.Names.Impl)?.let {
      return it
    }

    return if (options.generateClassesInIr) {
      getOrCreateGraphFactoryImplClassShell()
    } else {
      requireNestedClass(MetroIds.Names.Impl)
    }
  }
}

private object MetroFakeOverrideBuilderStrategy :
  FakeOverrideBuilderStrategy.BindToPrivateSymbols() {
  override fun postProcessGeneratedFakeOverride(
    fakeOverride: IrOverridableDeclaration<*>,
    clazz: IrClass,
  ) {}

  override fun shouldSeeInternals(
    thisModule: ModuleDescriptor,
    memberModule: ModuleDescriptor,
  ): Boolean = thisModule.shouldSeeInternalsOf(memberModule)
}
