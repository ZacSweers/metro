// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import androidx.collection.IntObjectMap
import androidx.collection.MutableIntObjectMap
import androidx.collection.emptyIntObjectMap
import dev.zacsweers.metro.compiler.DEFAULT_KEYS_PER_GRAPH_SHARD
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.decapitalizeUS
import dev.zacsweers.metro.compiler.expectAs
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MemberNamer
import dev.zacsweers.metro.compiler.ir.MetroDeclarations
import dev.zacsweers.metro.compiler.ir.RuntimeTracingAvailability
import dev.zacsweers.metro.compiler.ir.allocateName
import dev.zacsweers.metro.compiler.ir.asCanonicalProviderKey
import dev.zacsweers.metro.compiler.ir.buildBlockBody
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.createMetroMetadata
import dev.zacsweers.metro.compiler.ir.doubleCheck
import dev.zacsweers.metro.compiler.ir.extensionReceiverParameterCompat
import dev.zacsweers.metro.compiler.ir.finalizeFakeOverride
import dev.zacsweers.metro.compiler.ir.forEachFieldRead
import dev.zacsweers.metro.compiler.ir.graph.expressions.BindingExpressionDecorator
import dev.zacsweers.metro.compiler.ir.graph.expressions.BindingExpressionGenerator
import dev.zacsweers.metro.compiler.ir.graph.expressions.GraphBindingExpressionScope
import dev.zacsweers.metro.compiler.ir.graph.expressions.GraphExpressionGenerator
import dev.zacsweers.metro.compiler.ir.graph.expressions.GraphTraceContextAccessor
import dev.zacsweers.metro.compiler.ir.graph.expressions.ProviderExpressionOrigin
import dev.zacsweers.metro.compiler.ir.graph.expressions.ProviderExpressionRequest
import dev.zacsweers.metro.compiler.ir.graph.sharding.IrGraphShardGenerator
import dev.zacsweers.metro.compiler.ir.graph.sharding.MultibindingShards
import dev.zacsweers.metro.compiler.ir.graph.sharding.Shard
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardBinding
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardExpressionContext
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardResult
import dev.zacsweers.metro.compiler.ir.instanceFactory
import dev.zacsweers.metro.compiler.ir.irExprBodySafe
import dev.zacsweers.metro.compiler.ir.irGetProperty
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.lookupClass
import dev.zacsweers.metro.compiler.ir.metroGraphOrFail
import dev.zacsweers.metro.compiler.ir.metroMetadata
import dev.zacsweers.metro.compiler.ir.parameters.Parameter
import dev.zacsweers.metro.compiler.ir.parameters.remapTypes
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.reportCompat
import dev.zacsweers.metro.compiler.ir.requireSimpleType
import dev.zacsweers.metro.compiler.ir.setDispatchReceiver
import dev.zacsweers.metro.compiler.ir.sourceGraphIfMetroGraph
import dev.zacsweers.metro.compiler.ir.suspendDoubleCheck
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.toIrType
import dev.zacsweers.metro.compiler.ir.toProto
import dev.zacsweers.metro.compiler.ir.transformers.addMemberInjection
import dev.zacsweers.metro.compiler.ir.typeAsProviderArgument
import dev.zacsweers.metro.compiler.ir.usesKlib
import dev.zacsweers.metro.compiler.ir.withIrBuilder
import dev.zacsweers.metro.compiler.ir.wrapInProvider
import dev.zacsweers.metro.compiler.ir.wrapInSuspendProvider
import dev.zacsweers.metro.compiler.ir.writeDiagnostic
import dev.zacsweers.metro.compiler.isSyntheticGeneratedGraph
import dev.zacsweers.metro.compiler.letIf
import dev.zacsweers.metro.compiler.newName
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.suffixIfNot
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.DescriptorVisibility
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.builders.IrBlockBodyBuilder
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.builders.declarations.addProperty
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irDelegatingConstructorCall
import org.jetbrains.kotlin.ir.builders.irExprBody
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.builders.irNull
import org.jetbrains.kotlin.ir.builders.irSetField
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrOverridableDeclaration
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrSetField
import org.jetbrains.kotlin.ir.irAttribute
import org.jetbrains.kotlin.ir.symbols.IrFieldSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.copyTo
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isSubtypeOf
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.util.statements
import org.jetbrains.kotlin.load.java.JavaDescriptorVisibilities
import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.platform.jvm.isJvm

internal typealias PropertyInitializer =
  IrBuilderWithScope.(thisReceiver: IrValueParameter, key: IrTypeKey) -> IrExpression

internal typealias InitStatement =
  IrBuilderWithScope.(thisReceiver: IrValueParameter) -> IrStatement

private const val TRACE_KIND_ACCESSOR = "Accessor"
private const val TRACE_KIND_MEMBER_INJECTOR = "Member Injector"
private const val TRACE_KIND_ASSISTED_FACTORY = "Assisted Factory"

internal class IrGraphGenerator(
  metroContext: IrMetroContext,
  traceScope: TraceScope,
  private val diagnosticTag: String,
  private val graphNodesByClass: (ClassId) -> GraphNode?,
  private val node: GraphNode.Local,
  private val graphClass: IrClass,
  private val bindingGraph: IrBindingGraph,
  private val sealResult: IrBindingGraph.BindingGraphResult,
  private val metroDeclarations: MetroDeclarations,
  private val graphExtensionGenerator: IrGraphExtensionGenerator,
  private val bindingExpressionDecorator: BindingExpressionDecorator,
  private val runtimeTracingAvailability: RuntimeTracingAvailability,
  /** Parent graph's binding property context for hierarchical lookup. Null for root graphs. */
  parentBindingContext: BindingPropertyContext?,
) : IrMetroContext by metroContext, TraceScope by traceScope {

  // A marker init block at the very top: Kotlin runs class initializers in declaration order,
  // so this records the moment the first user-written initializer fires. Anything the trace of
  // `Construct IrGraphGenerator` attributes to time _before_ this span is the JVM/kotlinc
  // primary-constructor-param binding + interface-delegation setup + call-site argument
  // evaluation (e.g. `validationResult.bindingGraph` accessors) — typically first-touch
  // amortization on the first graph visited in the compile.
  init {
    trace("IrGraphGenerator init entered") { /* marker only */ }
  }

  private val propertyNameAllocator =
    trace("Init propertyNameAllocator") {
      NameAllocator(mode = NameAllocator.Mode.COUNT).apply {
        // Preallocate any existing property and field names in this graph
        for (property in node.metroGraphOrFail.properties) {
          reserveName(property.name.asString())
        }
        // Also reserve property names whose JVM getter has the same name as a function in this
        // graph. For example, the getter of `foo` is `getFoo()`, so it clashes with an accessor
        // `fun getFoo(): Foo`.
        for (function in node.metroGraphOrFail.functions) {
          if (function.nonDispatchParameters.isNotEmpty()) continue
          val functionName = function.name.asString()
          val suffix = functionName.removePrefix("get")
          for (name in setOf(functionName, suffix, suffix.decapitalizeUS())) {
            if (name.isNotEmpty() && JvmAbi.getterName(name) == functionName) {
              reserveName(name)
            }
          }
        }
      }
    }

  private val classNameAllocator =
    trace("Init classNameAllocator") {
      NameAllocator(mode = NameAllocator.Mode.COUNT).apply {
        // Preallocate any existing nested class names in this graph
        for (declaration in graphClass.nestedClasses) {
          reserveName(declaration.name.asString())
        }
      }
    }

  private var convertedProviderKeys: Set<IrContextualTypeKey> = emptySet()
  private val functionNameAllocators = mutableMapOf<IrClass, NameAllocator>()
  private val multibindingShards = MultibindingShards(this, graphClass, classNameAllocator)

  private fun functionNamesFor(owner: IrClass): NameAllocator =
    functionNameAllocators.getOrPut(owner) {
      NameAllocator(mode = NameAllocator.Mode.COUNT).apply {
        // Reserve existing function names before adding init and multibinding helpers.
        for (function in owner.functions) {
          reserveName(function.name.asString())
        }
      }
    }

  private val bindingPropertyContext =
    trace("Init bindingPropertyContext") {
      BindingPropertyContext(
        bindingGraph,
        sealResult.sortedKeys,
        graphKey = node.typeKey,
        parent = parentBindingContext,
      )
    }

  private val graphMetadataReporter =
    trace("Init graphMetadataReporter") { GraphMetadataReporter(this@IrGraphGenerator) }

  private val codegenStats = if (reportsDir != null) GraphMetadataReporter.CodegenStats() else null

  @IgnorableReturnValue
  fun IrProperty.initFinal(body: IrBuilderWithScope.() -> IrExpression): IrProperty = apply {
    backingField?.apply {
      isFinal = true
      initializer = createIrBuilder(symbol).run { irExprBody(body()) }
      return@apply
    }
    getter?.apply { this.body = createIrBuilder(symbol).run { irExprBodySafe(body()) } }
  }

  @IgnorableReturnValue
  fun IrProperty.initFinal(expression: IrExpression): IrProperty = apply {
    backingField?.apply {
      isFinal = true
      initializer = createIrBuilder(symbol).run { irExprBody(expression) }
      return@apply
    }
    getter?.apply { this.body = createIrBuilder(symbol).run { irExprBodySafe(expression) } }
  }

  /**
   * Graph extensions may reserve property names for their linking, so if they've done that we use
   * the precomputed property rather than generate a new one.
   */
  private fun IrClass.createBindingProperty(
    contextKey: IrContextualTypeKey,
    name: Name,
    type: IrType,
    propertyKind: PropertyKind,
    visibility: DescriptorVisibility = DescriptorVisibilities.PRIVATE,
  ): IrProperty {
    val property = addProperty {
      this.name = propertyNameAllocator.newName(name)
      this.visibility = visibility
    }
      .apply {
        graphPropertyData = GraphPropertyData(contextKey, type)
        contextKey.typeKey.qualifier?.ir?.let { addAnnotationCompat(it.deepCopyWithSymbols()) }
      }

    return property.ensureInitialized(propertyKind, type)
  }

  fun generate(): BindingPropertyContext {
    with(graphClass) {
      val ctor = primaryConstructor!!
      val constructorStatements = mutableListOf<InitStatement>()
      val thisReceiverParameter = thisReceiverOrFail

      // Set up parent graph property for extension graphs
      val (parentGraphParam, parentGraphInstanceProperty) =
        trace("Setup parent graph property") { setupParentGraphProperty(ctor) }

      // Build the ancestor graph properties map for shard expression context
      val ancestorGraphProperties =
        trace("Build ancestor graph properties") {
          buildAncestorGraphProperties(parentGraphInstanceProperty)
        }

      // Register the parent graph instance property in the binding context (if present)
      trace("Register parent graph property") {
        registerParentGraphPropertyToBindingPropertyContext(
          parentGraphParam,
          parentGraphInstanceProperty,
        )
      }

      // Collect bindings and their dependencies for provider property ordering
      val (initOrder, cachedProviderContextKeys) = collectBindingProperties()

      // Process non-graph creator parameters first so the tracer input is available when the
      // runtime trace context property is initialized below.
      trace("Process creator parameters") {
        processCreatorParameters(
          ctor,
          thisReceiverParameter,
          cachedProviderContextKeys,
          processGraphDependencies = false,
          traceContextProperty = null,
        )
      }

      // Create managed binding containers instance properties if used
      trace("Process binding containers") {
        processBindingContainers(thisReceiverParameter, cachedProviderContextKeys)
      }

      // Set up this graph's self-binding property
      trace("Setup this-graph property") { setupThisGraphProperty(thisReceiverParameter) }

      val traceContextProperty =
        trace("Setup runtime trace context property") {
          setupRuntimeTraceContextProperty(
            thisReceiverParameter,
            ancestorGraphProperties,
            parentGraphInstanceProperty,
          )
        }

      // Included graph dependencies can need local provider fields for child graph access. Those
      // provider initializers need the runtime trace context, so they run after the trace context
      // property exists.
      trace("Process graph dependency parameters") {
        processCreatorParameters(
          ctor,
          thisReceiverParameter,
          cachedProviderContextKeys,
          processGraphDependencies = true,
          traceContextProperty = traceContextProperty,
        )
      }

      val expressionGeneratorFactory =
        trace("Create expression generator factory") {
          createExpressionGeneratorFactory(ancestorGraphProperties, traceContextProperty)
        }

      // Filter bindings that need properties
      val collectedBindings =
        trace("Filter to IR properties") { initOrder.filterOnlyIrProperties() }
      codegenStats?.providerProperties = collectedBindings.size
      codegenStats?.scopedProviderProperties = collectedBindings.count { it.binding.isScoped() }

      // Convert collected bindings to ShardBinding for shard generator
      val shardBindings = trace("Map to shard bindings") { collectedBindings.mapToShardBindings() }

      // Generate shards (or graph-as-shard) with properties
      val shardResult =
        trace("Generate shards") {
          IrGraphShardGenerator(
              context = metroContext,
              graphClass = graphClass,
              shardBindings = shardBindings,
              plannedGroups = sealResult.shardGroups,
              bindingGraph = bindingGraph,
              propertyNameAllocator = propertyNameAllocator,
              classNameAllocator = classNameAllocator,
            )
            .generateShards(diagnosticTag = diagnosticTag)
        }

      if (shardResult != null) {
        multibindingShards.registerShards(shardResult)

        // Create shard field properties on the main class (only for nested shards)
        val shardFields = trace("Create shard fields") { createShardFieldProperties(shardResult) }

        // Register shard properties in bindingPropertyContext
        trace("Register shard properties") {
          shardResult.registerProperties(bindingPropertyContext, shardFields)
        }

        // Process each shard (property initialization and constructor code)
        trace("Process shards") {
          processShards(
            shardResult = shardResult,
            shardFields = shardFields,
            ancestorGraphProperties = ancestorGraphProperties,
            expressionGeneratorFactory = expressionGeneratorFactory,
            thisReceiverParameter = thisReceiverParameter,
            constructorStatements = constructorStatements,
          )
        }

        // For nested shards, add shard instantiation to main constructor
        trace("Init shard fields") {
          initShardFields(shardResult, shardFields, constructorStatements)
        }
      }

      val lifecycleStateProperty =
        node.lifecycleClose?.let {
          val stateClass = metroSymbols.graphLifecycleState
          addSimpleInstanceProperty(
            propertyNameAllocator.newName("metroLifecycle"),
            IrTypeKey(stateClass.defaultType),
          ) {
            irCallConstructor(stateClass.constructors.single(), emptyList())
          }
        }
      graphClass.lifecycleStateField = lifecycleStateProperty?.backingField
      val lifecycle =
        IrGraphLifecycleGenerator(
          context = metroContext,
          node = node,
          bindingGraph = bindingGraph,
          expressionGeneratorFactory = expressionGeneratorFactory,
          stateField = graphClass.lifecycleStateField,
          parentGraphParam = parentGraphParam,
          parentGraphField = parentGraphInstanceProperty?.backingField,
        )
      trace("Generate lifecycle init") { lifecycle.implementInitFunction() }

      trace("Implement overrides") {
        node.implementOverrides(expressionGeneratorFactory, constructorStatements)
      }

      // Add extra constructor statements
      trace("Finalize constructor body") {
        with(ctor) {
          val originalBody = checkNotNull(body)
          buildBlockBody {
            with(lifecycle) { irCheckParentOpen()?.let { +it } }
            +originalBody.statements
            constructorStatements.forEach { statement -> +statement(thisReceiverParameter) }
            with(lifecycle) { finishConstructor(thisReceiverParameter) }
          }
        }
      }

      trace("Generate lifecycle close") { lifecycle.implementClose() }

      // A collection can need its own shards even when all binding properties fit in the graph.
      val propertyShards = shardResult?.takeUnless { it.isGraphAsShard }?.shards?.size ?: 0
      val shardCount = propertyShards + multibindingShards.additionalShardCount
      codegenStats?.shards = shardCount
      if (shardCount == 0 && shardResult != null) {
        warnIfShardingThresholdNotReached(shardBindings.size)
      }

      if (!graphClass.origin.isSyntheticGeneratedGraph) {
        trace("Generate Metro metadata") {
          // Finally, generate metadata
          // Use only the graph's own provider factories (not those from binding containers)
          // for metadata. Binding container factories are resolved independently by consumers.
          val ownProviderFactories =
            metroDeclarations
              .findBindingContainer(node.sourceGraph)
              ?.providerFactories
              ?.values
              .orEmpty()
              .toSet()
          val graphProto =
            node.toProto(
              bindingGraph = bindingGraph,
              ownProviderFactories = ownProviderFactories,
              generateClassesInIr = options.generateClassesInIr,
              companionMode = options.companionMode,
            )
          val metroMetadata = createMetroMetadata(dependency_graph = graphProto)

          writeDiagnostic(
            "graph-metadata",
            { "${node.sourceGraph.kotlinFqName.asString().replace(".", "-")}.kt" },
          ) {
            metroMetadata.toString()
          }

          // Write the metadata to the metroGraph class, as that's what downstream readers are
          // looking at and is the most complete view
          graphClass.metroMetadata = metroMetadata
          (graphNodesByClass(node.sourceGraph.classIdOrFail) as? GraphNode.Local)?.let {
            it.proto = graphProto
          }
        }
      }
      graphMetadataReporter.write(node, bindingGraph, sealResult, codegenStats)
    }
    if (platform.isJvm()) {
      graphClass.relaxPrivateFieldsForJvm()
    }
    return bindingPropertyContext
  }

  /**
   * Makes the private fields of this graph and its generated nested classes package-private.
   *
   * Shards, switching providers, and child graphs read these fields from other classes. The JVM
   * backend would otherwise add a synthetic accessor method for every private field read that way.
   * Other backends keep private fields because they validate Kotlin backing fields as private.
   */
  private fun IrClass.relaxPrivateFieldsForJvm() {
    for (declaration in declarations) {
      when (declaration) {
        is IrProperty -> declaration.backingField?.relaxPrivateVisibility()
        is IrField -> declaration.relaxPrivateVisibility()
        is IrClass -> declaration.relaxPrivateFieldsForJvm()
        else -> {}
      }
    }
  }

  private fun IrField.relaxPrivateVisibility() {
    if (visibility == DescriptorVisibilities.PRIVATE) {
      visibility = JavaDescriptorVisibilities.PACKAGE_VISIBILITY
    }
  }

  private val suspendFactoryGenerator by lazy {
    GraphSuspendFactoryGenerator(this, graphClass, bindingGraph)
  }

  private fun createExpressionGeneratorFactory(
    ancestorGraphProperties: Map<IrTypeKey, List<IrProperty>>,
    traceContextProperty: IrProperty?,
  ): GraphExpressionGenerator.Factory {
    return GraphExpressionGenerator.Factory(
      newMultibindingChunk = ::newMultibindingChunk,
      context = this@IrGraphGenerator,
      traceScope = this@IrGraphGenerator,
      node = node,
      bindingPropertyContext = bindingPropertyContext,
      ancestorGraphProperties = ancestorGraphProperties,
      traceContextProperty = traceContextProperty,
      bindingGraph = bindingGraph,
      metroDeclarations = metroDeclarations,
      graphExtensionGenerator = graphExtensionGenerator,
      codegenStats = codegenStats,
      bindingExpressionDecorator = bindingExpressionDecorator,
      suspendFactoryGenerator = suspendFactoryGenerator,
    )
  }

  /**
   * Declares an empty multibinding helper for code in [receiver]. It's a private member of
   * [receiver] unless sharding moves it to another class as a static function.
   */
  private fun newMultibindingChunk(receiver: IrClass, entryCount: Int): IrSimpleFunction {
    val owner = multibindingShards.ownerFor(receiver, entryCount)
    val isLocal = owner == receiver

    // Calling a static helper on another shard never reads that shard during initialization.
    return owner.addFunction(
      functionNamesFor(owner).newName("addMultibindingChunk"),
      irBuiltIns.unitType,
      visibility =
        if (isLocal) {
          DescriptorVisibilities.PRIVATE
        } else {
          DescriptorVisibilities.INTERNAL
        },
      isStatic = !isLocal,
    )
  }

  private fun warnIfShardingThresholdNotReached(bindingCount: Int) {
    // Only warn when the user explicitly changed the threshold and expected sharding to occur.
    val threshold = options.keysPerGraphShard
    if (!options.enableGraphSharding || threshold == DEFAULT_KEYS_PER_GRAPH_SHARD) {
      return
    }

    reportCompat(
      graphClass,
      MetroDiagnostics.METRO_WARNING,
      "Graph sharding is configured with keysPerGraphShard=$threshold, " +
        "but graph '${graphClass.name.asString()}' has only $bindingCount bindings " +
        "(threshold is $threshold), so sharding is not applied.",
    )
  }

  private fun IrClass.setupRuntimeTraceContextProperty(
    thisReceiverParameter: IrValueParameter,
    ancestorGraphProperties: Map<IrTypeKey, List<IrProperty>>,
    parentGraphInstanceProperty: IrProperty?,
  ): IrProperty? {
    if (!runtimeTracingAvailability.isAvailable()) return null

    val metroTraceContext = metroSymbols.metroTraceContext!!
    val traceContextType = metroTraceContext.defaultType
    val bootstrapExpressionGeneratorFactory =
      createExpressionGeneratorFactory(
        ancestorGraphProperties = ancestorGraphProperties,
        traceContextProperty = null,
      )

    return addSimpleInstanceProperty(
        name = "metroTraceContext",
        typeKey = IrTypeKey(traceContextType),
        fieldType = traceContextType,
      ) {
        val parentTraceContext =
          parentRuntimeTraceContextChild(
            thisReceiverParameter = thisReceiverParameter,
            parentGraphInstanceProperty = parentGraphInstanceProperty,
            traceContextType = traceContextType,
          )
        if (parentTraceContext != null) {
          return@addSimpleInstanceProperty parentTraceContext
        }

        val tracerExpression =
          bootstrapExpressionGeneratorFactory
            .create(thisReceiverParameter)
            .generateTracerBindingCode()
        irCallConstructor(metroTraceContext.constructors.first { it.owner.isPrimary }, emptyList())
          .apply {
            // tracer
            arguments[0] = tracerExpression
            // category
            arguments[1] = irString("dev.zacsweers.metro")
            // graphName
            arguments[2] = irString(runtimeTraceGraphName())
            // graphPath
            arguments[3] = irString(runtimeTraceGraphPath())
          }
      }
      .also { runtimeTraceContextProperty = it }
  }

  /**
   * Builds `this.parent.metroTraceContext.child(graphName)` for generated graph extensions.
   *
   * Extension impls already store their parent graph instance. When the parent graph has a
   * generated trace context, using `child()` reuses the same AndroidX tracer and derives this
   * extension's graph path from the parent context.
   */
  private fun IrBuilderWithScope.parentRuntimeTraceContextChild(
    thisReceiverParameter: IrValueParameter,
    parentGraphInstanceProperty: IrProperty?,
    traceContextType: IrType,
  ): IrExpression? {
    val parentGraphProperty = parentGraphInstanceProperty ?: return null
    val childFunction = metroSymbols.metroTraceContextChild!!
    val parentGraphClass = parentGraphProperty.backingField?.type?.rawTypeOrNull() ?: return null
    val parentTraceContextProperty = parentGraphClass.runtimeTraceContextProperty ?: return null
    val parentGraph = irGetProperty(irGet(thisReceiverParameter), parentGraphProperty)
    val parentTraceContext = irGetProperty(parentGraph, parentTraceContextProperty)
    return irInvoke(
      dispatchReceiver = parentTraceContext,
      callee = childFunction,
      typeHint = traceContextType,
      args = listOf(irString(runtimeTraceGraphName())),
    )
  }

  private fun runtimeTraceGraphName(): String {
    return node.originalTypeKey.render(
      short = true,
      includeQualifier = false,
      useRelativeClassNames = true,
    )
  }

  private fun runtimeTraceGraphPath(): String {
    val graphPath = generateSequence<GraphNode>(node) { it.parentGraph }.toList().asReversed()
    return graphPath.joinToString(separator = "/") {
      it.originalTypeKey.render(
        short = true,
        includeQualifier = false,
        useRelativeClassNames = true,
      )
    }
  }

  /** Emits a zero-duration runtime trace event for a generated graph API call. */
  private fun IrBuilderWithScope.traceGeneratedGraphEntryPoint(
    thisReceiverParameter: IrValueParameter,
    function: IrSimpleFunction,
    contextualTypeKey: IrContextualTypeKey,
    kind: String,
    returnType: IrType,
    expression: IrBuilderWithScope.() -> IrExpression,
  ): IrExpression {
    if (contextualTypeKey.isRuntimeTracingInfra) return expression()
    val traceContextProperty = graphClass.runtimeTraceContextProperty ?: return expression()
    val callableName = runtimeTraceCallableName(function)
    return irBlock(resultType = returnType) {
      +runtimeTraceInstant(
        thisReceiverParameter = thisReceiverParameter,
        traceContextProperty = traceContextProperty,
        name = runtimeTraceEntryPointName(callableName),
        callableName = callableName,
        contextualTypeKey = contextualTypeKey,
        kind = kind,
      )
      +expression()
    }
  }

  /** Emits a zero-duration runtime trace event for a generated `Unit` graph API call. */
  private fun IrBlockBodyBuilder.traceGeneratedGraphEntryPoint(
    thisReceiverParameter: IrValueParameter,
    function: IrSimpleFunction,
    contextualTypeKey: IrContextualTypeKey,
    kind: String,
    content: IrBlockBodyBuilder.() -> Unit,
  ) {
    if (contextualTypeKey.isRuntimeTracingInfra) {
      content()
      return
    }
    val traceContextProperty = graphClass.runtimeTraceContextProperty
    if (traceContextProperty == null) {
      content()
      return
    }
    val callableName = runtimeTraceCallableName(function)
    +runtimeTraceInstant(
      thisReceiverParameter = thisReceiverParameter,
      traceContextProperty = traceContextProperty,
      name = runtimeTraceEntryPointName(callableName),
      callableName = callableName,
      contextualTypeKey = contextualTypeKey,
      kind = kind,
    )
    content()
  }

  /**
   * Builds `this.metroTraceContext.instant(name, callable, qualifier, type, contextualType, kind)`.
   */
  private fun IrBuilderWithScope.runtimeTraceInstant(
    thisReceiverParameter: IrValueParameter,
    traceContextProperty: IrProperty,
    name: String,
    callableName: String,
    contextualTypeKey: IrContextualTypeKey,
    kind: String,
  ): IrExpression {
    val traceContext = irGetProperty(irGet(thisReceiverParameter), traceContextProperty)
    val qualifier = contextualTypeKey.runtimeTraceQualifier()
    val type = contextualTypeKey.runtimeTraceType()
    val contextualType = contextualTypeKey.runtimeTraceContextualType()
    return irInvoke(
      dispatchReceiver = traceContext,
      callee = metroSymbols.metroTraceContextInstant!!,
      typeHint = irBuiltIns.unitType,
      args =
        listOf(
          // name
          irString(name),
          // callable
          irString(callableName),
          // qualifier
          nullableString(qualifier),
          // type
          irString(type),
          // contextualType
          nullableString(contextualType),
          // kind
          nullableString(kind),
        ),
    )
  }

  private fun IrBuilderWithScope.nullableString(value: String?): IrExpression {
    return if (value == null) {
      irNull()
    } else {
      irString(value)
    }
  }

  private fun runtimeTraceEntryPointName(callableName: String): String {
    return "${runtimeTraceGraphName()}.$callableName"
  }

  private fun runtimeTraceCallableName(function: IrSimpleFunction): String {
    val declaration = function.propertyIfAccessorCompat
    return if (declaration is IrProperty) {
      declaration.name.asString()
    } else {
      function.name.asString()
    }
  }

  /**
   * Sets up the parent graph instance property for extension graphs.
   *
   * Extension graphs (static nested classes) have a ParentGraphParam-origin parameter as their
   * first constructor parameter. This creates a property to store the parent graph instance, which
   * is needed so that shards can access parent graph bindings via
   * `this.graph.parentGraphImpl.shard.property`.
   *
   * @return A pair of (parentGraphParam, parentGraphInstanceProperty), both null for root graphs
   */
  private fun IrClass.setupParentGraphProperty(
    ctor: IrConstructor,
  ): Pair<IrValueParameter?, IrProperty?> {
    val parentGraphParam =
      ctor.regularParameters.getOrNull(0)?.takeIf { it.origin == Origins.ParentGraphParam }

    val parentGraphInstanceProperty: IrProperty? =
      if (parentGraphParam != null) {
        val parentGraphType = parentGraphParam.type
        addProperty {
          name =
            propertyNameAllocator
              .allocateName(memberNamer, MemberNamer.Kind.INSTANCE) {
                parentGraphParam.name.asString()
              }
              .asName()
          visibility = DescriptorVisibilities.PRIVATE
        }
          .apply {
            addBackingFieldCompat {
              type = parentGraphType
              visibility = DescriptorVisibilities.PRIVATE
            }
              .apply {
                initializer = createIrBuilder(symbol).run { irExprBody(irGet(parentGraphParam)) }
              }
          }
          .also {
            // Store on the graph class so child extensions can access it
            graphClass.parentGraphInstanceProperty = it
          }
      } else {
        null
      }

    return parentGraphParam to parentGraphInstanceProperty
  }

  /**
   * Indexes each captured ancestor by the key used by binding lookup.
   *
   * @param parentGraphInstanceProperty The property storing the parent graph instance, or null for
   *   root graphs
   * @return Map from ancestor graph type key to property chain for accessing it
   */
  private fun buildAncestorGraphProperties(
    parentGraphInstanceProperty: IrProperty?,
  ): Map<IrTypeKey, List<IrProperty>> {
    if (parentGraphInstanceProperty == null) return emptyMap()

    val parentImplType = parentGraphInstanceProperty.backingField!!.type
    val parentImplClass = parentImplType.rawTypeOrNull()

    return buildMap {
      node.parentGraph?.let { parent ->
        put(parent.typeKey, listOf(parentGraphInstanceProperty))
      }

      // For chained extensions, copy parent's ancestor chains with our property prepended.
      // This avoids walking the chain - parent already computed its ancestors.
      parentImplClass?.ancestorGraphPropertiesMap?.let { parentAncestors ->
        for ((ancestorKey, ancestorChain) in parentAncestors) {
          put(ancestorKey, listOf(parentGraphInstanceProperty) + ancestorChain)
        }
      }
    }
      .also {
        // Store on graph class so child extensions can access it
        graphClass.ancestorGraphPropertiesMap = it
      }
  }

  /**
   * Registers the parent graph instance property in the binding context.
   *
   * Registers under both the impl type and the interface type, since bindings may reference either
   * (factory methods typically take the interface type).
   */
  private fun registerParentGraphPropertyToBindingPropertyContext(
    parentGraphParam: IrValueParameter?,
    parentGraphInstanceProperty: IrProperty?,
  ) {
    if (parentGraphInstanceProperty == null || parentGraphParam == null) return

    // Register under both the impl type and the interface type
    val parentImplTypeKey = IrTypeKey(parentGraphParam.type)
    bindingPropertyContext.put(IrContextualTypeKey(parentImplTypeKey), parentGraphInstanceProperty)

    // Also register under the source graph (interface) type if different
    val parentImplClass = parentGraphParam.type.rawTypeOrNull()
    val parentInterfaceClass = parentImplClass?.sourceGraphIfMetroGraph
    if (parentInterfaceClass != null && parentInterfaceClass != parentImplClass) {
      val parentInterfaceTypeKey = IrTypeKey(parentInterfaceClass)
      bindingPropertyContext.put(
        IrContextualTypeKey(parentInterfaceTypeKey),
        parentGraphInstanceProperty,
      )
    }
  }

  /**
   * Adds a bound instance property and, when provider access is reused, a cached provider wrapper.
   *
   * Creates properties for types that are bound as instances (e.g., @BindsInstance parameters,
   * binding containers). Single provider usages are generated ad hoc from the instance property.
   */
  private fun IrClass.addBoundInstanceProperty(
    typeKey: IrTypeKey,
    name: Name,
    thisReceiverParameter: IrValueParameter,
    contextualTypeKey: IrContextualTypeKey = IrContextualTypeKey.create(typeKey),
    cachedProviderContextKeys: Set<IrContextualTypeKey>,
    initializer:
      IrBuilderWithScope.(thisReceiver: IrValueParameter, typeKey: IrTypeKey) -> IrExpression,
  ) {
    // Don't add it if it's not used
    if (typeKey !in sealResult.reachableKeys) return

    val instanceProperty =
      createBindingProperty(
          contextualTypeKey,
          memberNamer
            .suggest(MemberNamer.Kind.INSTANCE) {
              name.decapitalizeUS().suffixIfNot("Instance").asString()
            }
            .asName(),
          typeKey.type,
          PropertyKind.FIELD,
        )
        .initFinal { initializer(thisReceiverParameter, typeKey) }

    bindingPropertyContext.put(contextualTypeKey, instanceProperty)

    addCachedInstanceProviderProperty(
      typeKey,
      contextualTypeKey,
      instanceProperty,
      thisReceiverParameter,
      cachedProviderContextKeys,
    )
  }

  /** Adds a provider property wrapping [instanceProperty] if provider access to it is cached. */
  private fun IrClass.addCachedInstanceProviderProperty(
    typeKey: IrTypeKey,
    contextualTypeKey: IrContextualTypeKey,
    instanceProperty: IrProperty,
    thisReceiverParameter: IrValueParameter,
    cachedProviderContextKeys: Set<IrContextualTypeKey>,
  ) {
    val providerContextKey = contextualTypeKey.wrapInProvider()
    if (providerContextKey !in cachedProviderContextKeys) return
    if (providerContextKey in bindingPropertyContext) return

    val providerInitializer =
      createIrBuilder(thisReceiverParameter.symbol).run {
        instanceFactory(
          typeKey.type,
          irGetProperty(irGet(thisReceiverParameter), instanceProperty),
        )
      }
    val providerProperty =
      createBindingProperty(
          providerContextKey,
          memberNamer
            .suggest(MemberNamer.Kind.PROVIDER) {
              instanceProperty.name.suffixIfNot("Provider").asString()
            }
            .asName(),
          providerInitializer.type,
          PropertyKind.FIELD,
        )
        .initFinal(providerInitializer)
    bindingPropertyContext.put(providerContextKey, providerProperty)
  }

  /**
   * Processes creator parameters and sets up bound instance properties.
   *
   * Handles @BindsInstance parameters, binding containers, dynamic parameters, and graph
   * dependencies from the creator's constructor parameters.
   */
  private fun IrClass.processCreatorParameters(
    ctor: IrConstructor,
    thisReceiverParameter: IrValueParameter,
    cachedProviderContextKeys: Set<IrContextualTypeKey>,
    processGraphDependencies: Boolean,
    traceContextProperty: IrProperty?,
  ) {
    val creator = node.creator ?: return

    for ((i, param) in creator.parameters.regularParameters.withIndex()) {
      // Find matching ctor param by name. Skip parent graph params - they're handled above.
      if (i == 0 && param.ir?.origin == Origins.ParentGraphParam) continue

      val isBindsInstance = param.isBindsInstance

      // TODO if we copy the annotations over in FIR we can skip this creator lookup all together
      val irParam = ctor.regularParameters[i]

      val isDynamic = irParam.origin == Origins.DynamicContainerParam
      val isBindingContainer = creator.bindingContainersParameterIndices.isSet(i)
      val isGraphDependency = !isBindsInstance && !isBindingContainer && !isDynamic
      if (isGraphDependency != processGraphDependencies) continue

      if (!isGraphDependency) {
        if (!isDynamic && param.typeKey in node.dynamicTypeKeys) {
          // Don't add it if there's a dynamic replacement
          continue
        }
        addBoundInstanceProperty(
          param.typeKey,
          param.name,
          thisReceiverParameter,
          contextualTypeKey = param.contextualTypeKey,
          cachedProviderContextKeys = cachedProviderContextKeys,
        ) { _, _ ->
          irGet(irParam)
        }
      } else {
        // It's a graph dep. Add all its accessors as available keys and point them at
        // this constructor parameter for provider property initialization
        processGraphDependencyParameter(
          param,
          irParam,
          thisReceiverParameter,
          cachedProviderContextKeys,
          traceContextProperty,
        )
      }
    }
  }

  /**
   * Processes a graph dependency parameter from the creator.
   *
   * Sets up instance and provider properties for included graph dependencies.
   */
  private fun IrClass.processGraphDependencyParameter(
    param: Parameter,
    irParam: IrValueParameter,
    thisReceiverParameter: IrValueParameter,
    cachedProviderContextKeys: Set<IrContextualTypeKey>,
    traceContextProperty: IrProperty?,
  ) {
    val graphDep =
      node.includedGraphNodes[param.typeKey]
        ?: reportCompilerBug("Undefined graph node ${param.typeKey}")

    // Don't add it if it's not used
    if (param.typeKey !in sealResult.reachableKeys) return

    val graphDepProperty =
      addSimpleInstanceProperty(
        propertyNameAllocator.allocateName(memberNamer, MemberNamer.Kind.INSTANCE) {
          graphDep.sourceGraph.name.asString() + "Instance"
        },
        param.typeKey,
      ) {
        irGet(irParam)
      }
    // Link both the graph typekey and the (possibly-impl type)
    bindingPropertyContext.put(IrContextualTypeKey(param.typeKey), graphDepProperty)
    bindingPropertyContext.put(IrContextualTypeKey(graphDep.typeKey), graphDepProperty)

    // Expose the graph dep as a provider property only if it was reserved by a child graph.
    val graphDepProviderContextKey =
      param.contextualTypeKey.asCanonicalProviderKey(usesSuspendProvider = false)
    // Only create the provider property if it was reserved (requested by a child graph)
    if (bindingGraph.isContextKeyReserved(graphDepProviderContextKey)) {
      val providerInitializer =
        createIrBuilder(thisReceiverParameter.symbol).run {
          val provider =
            instanceFactory(
              param.typeKey.type,
              irGetProperty(irGet(thisReceiverParameter), graphDepProperty),
            )

          val graphDecorator =
            bindingExpressionDecorator.forGraph(
              GraphBindingExpressionScope(
                GraphTraceContextAccessor(
                  context = this@IrGraphGenerator,
                  thisReceiver = thisReceiverParameter,
                  traceContextProperty = traceContextProperty,
                  shardContext = null,
                ),
              ),
            )

          // Later reads use ProviderExpressionOrigin.ProviderProperty and intentionally skip
          // decoration, so this initializer is where the local @Includes provider gets traced.
          graphDecorator.decorateProviderExpression(
            provider,
            ProviderExpressionRequest(
              contextualTypeKey = graphDepProviderContextKey,
              bindingKind = "BoundInstance",
              origin = ProviderExpressionOrigin.NewExpression,
            ),
          )
        }

      val providerWrapperProperty =
        createBindingProperty(
          graphDepProviderContextKey,
          memberNamer
            .suggest(MemberNamer.Kind.PROVIDER) {
              graphDepProperty.name.suffixIfNot("Provider").asString()
            }
            .asName(),
          providerInitializer.type,
          PropertyKind.FIELD,
        )

      // Link both the graph typekey and the (possibly-impl type)
      bindingPropertyContext.put(
        param.contextualTypeKey.canonicalize(),
        providerWrapperProperty.initFinal(providerInitializer),
      )
      bindingPropertyContext.put(IrContextualTypeKey(graphDep.typeKey), providerWrapperProperty)
    }

    if (graphDep is GraphNode.Local && graphDep.hasExtensions) {
      // Reuse the instance property above rather than storing the same parameter twice.
      addCachedInstanceProviderProperty(
        param.typeKey,
        IrContextualTypeKey.create(param.typeKey),
        graphDepProperty,
        thisReceiverParameter,
        cachedProviderContextKeys,
      )
    }
  }

  /** Creates used managed container instances declared by this graph. */
  private fun IrClass.processBindingContainers(
    thisReceiverParameter: IrValueParameter,
    cachedProviderContextKeys: Set<IrContextualTypeKey>,
  ) {
    node.bindingContainers
      .sortedBy { it.kotlinFqName.asString() }
      .forEach { clazz ->
        val typeKey = IrTypeKey(clazz)
        if (typeKey !in node.dynamicTypeKeys) {
          // Only add if not replaced with a dynamic instance
          addBoundInstanceProperty(
            IrTypeKey(clazz),
            clazz.name,
            thisReceiverParameter,
            cachedProviderContextKeys = cachedProviderContextKeys,
          ) { _, _ ->
            // Can't use primaryConstructor here because it may be a Java dagger Module in interop
            val noArgConstructor = clazz.constructors.first { it.parameters.isEmpty() }
            irCallConstructor(noArgConstructor.symbol, emptyList())
          }
        }
      }
  }

  /**
   * Sets up a provider property for this graph's self-binding if a child graph reserved one.
   *
   * Scalar self-binding requests don't need a property. They read the graph receiver directly.
   */
  private fun IrClass.setupThisGraphProperty(thisReceiverParameter: IrValueParameter) {
    // Don't add it if it's not used
    if (node.typeKey !in sealResult.reachableKeys) return

    // Expose the graph as a provider property if it's used or reserved
    val thisGraphProviderType = metroSymbols.metroProvider.typeWith(node.typeKey.type)
    val thisGraphProviderContextKey =
      IrContextualTypeKey.create(
        node.typeKey,
        isWrappedInProvider = true,
        rawType = thisGraphProviderType,
      )
    if (bindingGraph.isContextKeyReserved(thisGraphProviderContextKey)) {
      val providerInitializer =
        createIrBuilder(thisReceiverParameter.symbol).run {
          instanceFactory(node.typeKey.type, irGet(thisReceiverParameter))
        }
      val property =
        createBindingProperty(
          thisGraphProviderContextKey,
          memberNamer.suggest(MemberNamer.Kind.PROVIDER) { "thisGraphInstanceProvider" }.asName(),
          providerInitializer.type,
          PropertyKind.FIELD,
        )

      bindingPropertyContext.put(
        thisGraphProviderContextKey,
        property.initFinal(providerInitializer),
      )
    }
  }

  /**
   * Collects bindings and their dependencies for provider property ordering.
   *
   * Uses [BindingPropertyCollector] to determine which bindings need properties and in what order
   * they should be initialized.
   */
  private fun collectBindingProperties(): BindingPropertyCollector.Result =
    trace("Collect binding properties") {
      // Injector roots are specifically from inject() functions - they don't create
      // MembersInjector instances, so their dependencies are scalar accesses
      val injectorRoots = mutableSetOf<IrContextualTypeKey>()

      // Collect roots (accessors + injectors + implicit assisted factory dependencies) for refcount
      // tracking
      val roots = buildList {
        node.accessors.mapTo(this) { it.contextKey }
        for (injector in node.injectors) {
          add(injector.contextKey)
          injectorRoots.add(injector.contextKey)
        }
        addAll(bindingGraph.implicitAssistedFactoryRootKeys())
      }
      val providerRequests = buildList {
        addAll(roots)
        for (key in sealResult.sortedKeys) {
          if (key in sealResult.reachableKeys) {
            val binding = bindingGraph.requireBinding(key)
            if (bindingPropertyContext.reusableBinding(binding.contextualTypeKey) == null) {
              addAll(binding.dependencies)
            }
          }
        }
      }
      convertedProviderKeys =
        providerRequests.filterTo(linkedSetOf()) { key ->
          val binding = bindingGraph.findBinding(key.typeKey)
          val passesThrough = binding is IrBinding.GraphDependency && binding.canPassThrough(key)
          val hasBinding = binding != null && binding !is IrBinding.Absent
          val needsLocalProvider = hasBinding && !passesThrough
          needsLocalProvider && metroSymbols.providerTypeConverter.needsCachedConversion(key)
        }
      // Lifecycle callbacks resolve their parameters directly instead of calling an accessor. They
      // count as ordinary reads so a binding they share with accessors still gets a property.
      val lifecycleParameterKeys =
        node.lifecycleCallbacks.flatMap { callback -> callback.parameters.map { it.key } }
      BindingPropertyCollector(
          metroContext = metroContext,
          graph = bindingGraph,
          sortedKeys = sealResult.sortedKeys,
          roots = roots,
          injectorRoots = injectorRoots,
          extraKeeps = bindingGraph.keeps().toList() + lifecycleParameterKeys,
          cachedRequests =
            if (options.forceProviderGetters) {
              emptyMap()
            } else {
              convertedProviderKeys.associateWith {
                it.asCanonicalProviderKey(usesSuspendProvider = false)
              }
            },
          deferredTypes = sealResult.deferredTypes,
          reachableKeys = sealResult.reachableKeys,
          reuseBinding = { bindingPropertyContext.reusableBinding(it) != null },
          accessorsCanShareCode = !runtimeTracingAvailability.isAvailable(),
        )
        .collect()
        .also { result ->
          // Forced getters keep every conversion as a getter, so only cached conversions are
          // pruned.
          if (!options.forceProviderGetters) {
            // A factory that takes the canonical provider never reads a conversion.
            convertedProviderKeys = convertedProviderKeys intersect result.usedCachedRequests
          }
        }
    }

  /**
   * Filters collected bindings to only those that need properties.
   *
   * Excludes bound instances, aliases, and parent graph bindings that don't need duplicated
   * properties.
   */
  private fun List<BindingPropertyCollector.CollectedProperty>.filterOnlyIrProperties():
    List<BindingPropertyCollector.CollectedProperty> =
    asSequence()
      .filterNot { (binding, _) ->
        // Don't generate properties for anything already provided in provider/instance
        // properties (i.e. bound instance types)
        binding.contextualTypeKey in bindingPropertyContext ||
          // We don't generate properties for these even though we do track them in dependencies
          // above, it's just for propagating their aliased type in sorting
          binding is IrBinding.Alias ||
          // BoundInstance bindings use receivers (thisReceiver for self, token for parents)
          binding is IrBinding.BoundInstance ||
          // Parent graph bindings don't need duplicated properties
          (binding is IrBinding.GraphDependency && binding.token != null)
      }
      .toList()
      .also { propertyBindings ->
        writeDiagnostic("keys-providerProperties", "${diagnosticTag}.txt") {
          propertyBindings.joinToString("\n") { it.binding.typeKey.toString() }
        }
        writeDiagnostic("keys-scopedProviderProperties", "${diagnosticTag}.txt") {
          propertyBindings
            .filter { it.binding.isScoped() }
            .joinToString("\n") { it.binding.typeKey.toString() }
        }
      }

  /** Converts collected bindings to [ShardBinding] for the shard generator. */
  private fun List<BindingPropertyCollector.CollectedProperty>.mapToShardBindings():
    List<ShardBinding> {
    val canonicalBindings = map { collectedProperty ->
      val (binding, propertyType, collectedContextKey, collectedIsProviderType, switchingId) =
        collectedProperty
      val isDeferred = binding.typeKey in sealResult.deferredTypes
      val metadata =
        computeBindingMetadata(binding, propertyType, collectedContextKey, collectedIsProviderType)
      ShardBinding(
        binding = binding,
        typeKey = binding.typeKey,
        contextKey = metadata.contextKey,
        propertyKind = metadata.propertyKind,
        irType = metadata.irType,
        nameHint = metadata.nameHint,
        kind = metadata.kind,
        isScoped = metadata.isScoped,
        isDeferred = isDeferred,
        switchingId = switchingId,
      )
    }
    val conversions = convertedProviderKeys.map { key ->
      val binding = bindingGraph.requireBinding(key)
      val propertyKind =
        if (options.forceProviderGetters) {
          PropertyKind.GETTER
        } else {
          PropertyKind.FIELD
        }
      ShardBinding(
        binding = binding,
        typeKey = key.typeKey,
        contextKey = key,
        propertyKind = propertyKind,
        irType = key.toIrType(),
        nameHint = "${binding.nameHint.decapitalizeUS()}ConvertedProvider".asName(),
        kind = MemberNamer.Kind.PROVIDER,
        isScoped = false,
      )
    }
    val bindingsByKey = (canonicalBindings + conversions).groupByTo(linkedMapOf()) { it.typeKey }
    return buildList {
      for (key in sealResult.sortedKeys) {
        addAll(bindingsByKey.remove(key).orEmpty())
      }
      addAll(bindingsByKey.values.flatten())
    }
  }

  /**
   * Creates shard field properties on the main class for nested shards.
   *
   * Returns a map from shard index to the property used to access that shard. Returns empty map for
   * graph-as-shard mode.
   */
  private fun IrClass.createShardFieldProperties(
    shardResult: ShardResult,
  ): IntObjectMap<IrProperty> =
    if (!shardResult.isGraphAsShard) {
      val result = MutableIntObjectMap<IrProperty>(shardResult.shards.size)
      shardResult.shards.forEach { shard ->
        val shardField = addProperty {
          name = propertyNameAllocator.newName("shard${shard.index + 1}").asName()
          visibility = DescriptorVisibilities.INTERNAL
        }
          .apply {
            addBackingFieldCompat {
              type = shard.shardClass.typeWith()
              visibility = DescriptorVisibilities.PRIVATE
            }
          }
        result[shard.index] = shardField
      }
      result
    } else {
      emptyIntObjectMap()
    }

  /** Adds shard instantiation statements to the constructor for nested shards. */
  private fun initShardFields(
    shardResult: ShardResult,
    shardFields: IntObjectMap<IrProperty>,
    constructorStatements: MutableList<InitStatement>,
  ) {
    if (shardResult.isGraphAsShard) return

    for (shardInfo in shardResult.shards) {
      val shardField = shardFields[shardInfo.index]!!
      constructorStatements.add { graphThisReceiver ->
        irSetField(
          irGet(graphThisReceiver),
          shardField.backingField!!,
          irCallConstructor(shardInfo.shardClass.primaryConstructor!!.symbol, emptyList()).apply {
            // Pass graph instance if shard needs it for cross-shard access
            if (shardInfo.graphParam != null) {
              arguments[0] = irGet(graphThisReceiver)
            }
          },
        )
      }
    }
  }

  /**
   * Processes all shards, generating property initializers and constructor code.
   *
   * For each shard:
   * - Creates shard expression context for property access
   * - Collects property initializers
   * - Handles deferred properties with setDelegate calls
   * - Applies chunking logic for large shards
   */
  private fun processShards(
    shardResult: ShardResult,
    shardFields: IntObjectMap<IrProperty>,
    ancestorGraphProperties: Map<IrTypeKey, List<IrProperty>>,
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
    thisReceiverParameter: IrValueParameter,
    constructorStatements: MutableList<InitStatement>,
  ) {
    for (shard in shardResult.shards) {
      trace("Process shard ${shard.shardClass.name}") {
        processShard(
          shard = shard,
          shardFields = shardFields,
          ancestorGraphProperties = ancestorGraphProperties,
          expressionGeneratorFactory = expressionGeneratorFactory,
          thisReceiverParameter = thisReceiverParameter,
          constructorStatements = constructorStatements,
        )
      }
    }

    if (!shardResult.isGraphAsShard) {
      removeUnreadGraphProperties(shardResult.shards)
    }
  }

  /** Processes a single shard, generating its property initializers and constructor code. */
  private fun processShard(
    shard: Shard,
    shardFields: IntObjectMap<IrProperty>,
    ancestorGraphProperties: Map<IrTypeKey, List<IrProperty>>,
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
    thisReceiverParameter: IrValueParameter,
    constructorStatements: MutableList<InitStatement>,
  ) {
    val targetThisReceiver = shard.shardClass.thisReceiverOrFail

    // Create shard expression context for property access (only for nested shards)
    val shardExprContext =
      if (!shard.isGraphAsShard) {
        ShardExpressionContext(
          graphProperty = shard.graphProperty,
          shardThisReceiver = targetThisReceiver,
          currentShardIndex = shard.index,
          shardFields = shardFields,
          ancestorGraphProperties = ancestorGraphProperties,
        )
      } else {
        null
      }

    // Collected IDs also cover shared included-accessor providers in normal mode.
    val hasSwitchingBindings = shard.properties.values.any { it.shardBinding.switchingId != null }
    val switchingProviders =
      if (hasSwitchingBindings) {
        trace("Generate switching providers") {
          val switchingBindings =
            shard.properties.values
              .filter { it.shardBinding.switchingId != null }
              .map { propertyInfo ->
                val binding = bindingGraph.requireBinding(propertyInfo.shardBinding.typeKey)
                SwitchingProviderGenerator.SwitchingBinding(
                  id = propertyInfo.shardBinding.switchingId!!,
                  binding = binding,
                  contextKey = propertyInfo.shardBinding.contextKey,
                )
              }
          val (suspendingBindings, synchronousBindings) =
            switchingBindings.partition { it.binding.isSuspendInGraph }
          GeneratedSwitchingProviders(
            synchronous =
              SwitchingProviderGenerator(
                  metroContext = metroContext,
                  graphOrShardClass = shard.shardClass,
                  switchingBindings = synchronousBindings,
                  isSuspend = false,
                  expressionGeneratorFactory = expressionGeneratorFactory,
                  shardExprContext = shardExprContext,
                  classNameAllocator = shard.classNameAllocator,
                )
                .generate(),
            suspending =
              SwitchingProviderGenerator(
                  metroContext = metroContext,
                  graphOrShardClass = shard.shardClass,
                  switchingBindings = suspendingBindings,
                  isSuspend = true,
                  expressionGeneratorFactory = expressionGeneratorFactory,
                  shardExprContext = shardExprContext,
                  classNameAllocator = shard.classNameAllocator,
                )
                .generate(),
          )
        }
      } else {
        GeneratedSwitchingProviders(synchronous = null, suspending = null)
      }

    // Code that runs in a nested shard's constructor reads the graph from its constructor parameter
    // instead of the field. Field initializers only run there when they aren't chunked into
    // separate init functions.
    val shardGraphParam = shard.graphParam
    val constructorExprContext =
      if (shardExprContext != null && shardGraphParam != null) {
        shardExprContext.withGraphValue(shardGraphParam)
      } else {
        shardExprContext
      }
    val fieldPropertyCount = shard.properties.values.count { it.property.backingField != null }
    val fieldInitsRunInConstructor = fieldPropertyCount <= options.statementsPerInitFun
    val fieldInitExprContext =
      if (fieldInitsRunInConstructor) {
        constructorExprContext
      } else {
        shardExprContext
      }

    // Collect property initializers for this shard
    val shardPropertyInitializers = mutableListOf<Pair<IrProperty, PropertyInitializer>>()
    val shardPropertiesToTypeKeys = mutableMapOf<IrProperty, IrTypeKey>()
    val shardDeferredProperties = mutableListOf<DeferredPropertyInfo>()

    trace("Collect shard property initializers") {
      collectShardPropertyInitializers(
        shard = shard,
        shardExprContext = shardExprContext,
        fieldInitContext = fieldInitExprContext,
        expressionGeneratorFactory = expressionGeneratorFactory,
        shardPropertyInitializers = shardPropertyInitializers,
        shardPropertiesToTypeKeys = shardPropertiesToTypeKeys,
        shardDeferredProperties = shardDeferredProperties,
        switchingProviders = switchingProviders,
      )
    }

    // Getter-only shards still need to initialize their graph reference.
    val needsConstructorBody = shardPropertyInitializers.isNotEmpty() || !shard.isGraphAsShard
    if (needsConstructorBody) {
      trace("Generate shard chunking") {
        generateShardChunking(
          shard = shard,
          // Deferred setDelegate calls always run in the shard constructor.
          shardExprContext = constructorExprContext,
          expressionGeneratorFactory = expressionGeneratorFactory,
          shardPropertyInitializers = shardPropertyInitializers,
          shardPropertiesToTypeKeys = shardPropertiesToTypeKeys,
          shardDeferredProperties = shardDeferredProperties,
          switchingProviders = switchingProviders,
          thisReceiverParameter = thisReceiverParameter,
          constructorStatements = constructorStatements,
        )
      }
    }

    // For graph-as-shard, add deferred setDelegate calls after property inits
    if (shard.isGraphAsShard && shardDeferredProperties.isNotEmpty()) {
      trace("Add graph-as-shard deferred statements") {
        addGraphAsShardDeferredStatements(
          shardDeferredProperties = shardDeferredProperties,
          switchingProviders = switchingProviders,
          expressionGeneratorFactory = expressionGeneratorFactory,
          constructorStatements = constructorStatements,
        )
      }
    }
  }

  /**
   * Removes each shard's `graph` property when nothing outside its constructor reads it. The
   * constructor reads its parameter instead. A multibinding helper in another shard can be the only
   * reader of the field, so check the whole graph after generating all the shards.
   */
  private fun removeUnreadGraphProperties(shards: List<Shard>) {
    val unread = mutableMapOf<IrFieldSymbol, Shard>()
    for (shard in shards) {
      val field = shard.graphProperty?.backingField ?: continue
      unread[field.symbol] = shard
    }

    if (unread.isEmpty()) {
      return
    }

    graphClass.forEachFieldRead { unread.remove(it) }

    for (shard in unread.values) {
      shard.removeGraphProperty()
    }
  }

  private fun Shard.removeGraphProperty() {
    val property = graphProperty ?: return
    val graphField = property.backingField ?: return
    val constructorBody = shardClass.primaryConstructor?.body as? IrBlockBody ?: return

    constructorBody.statements.removeAll { it is IrSetField && it.symbol == graphField.symbol }
    shardClass.declarations.remove(property)
    graphProperty = null
  }

  /** Collects property initializers for a single shard. */
  private fun collectShardPropertyInitializers(
    shard: Shard,
    shardExprContext: ShardExpressionContext?,
    fieldInitContext: ShardExpressionContext?,
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
    shardPropertyInitializers: MutableList<Pair<IrProperty, PropertyInitializer>>,
    shardPropertiesToTypeKeys: MutableMap<IrProperty, IrTypeKey>,
    shardDeferredProperties: MutableList<DeferredPropertyInfo>,
    switchingProviders: GeneratedSwitchingProviders,
  ) {
    for ((contextKey, propertyInfo) in shard.properties) {
      val shardBinding = propertyInfo.shardBinding
      val binding = shardBinding.binding
      val isProviderType = contextKey.isWrappedInProvider
      val isScoped = shardBinding.isScoped
      val isDeferred = shardBinding.isDeferred
      val switchingId = shardBinding.switchingId

      val isSuspendBinding = binding.isSuspendInGraph(contextKey)
      val requiresDoubleCheck = isScoped && (isProviderType || isSuspendBinding)

      context(scope: IrBuilderWithScope)
      fun IrExpression.applyScoping(): IrExpression {
        return if (requiresDoubleCheck) {
          if (isSuspendBinding) {
            suspendDoubleCheck(metroSymbols, binding.typeKey)
          } else {
            doubleCheck(metroSymbols, binding.typeKey)
          }
        } else {
          this
        }
      }

      val storesProvider = shardBinding.propertyKind == PropertyKind.FIELD
      val returnsSuspendProvider = contextKey.isWrappedInSuspendProvider
      val usesSuspendProvider = isSuspendBinding && (storesProvider || returnsSuspendProvider)
      val accessType =
        if (usesSuspendProvider) {
          // Suspend bindings with FIELD properties use SuspendProvider<T>
          // Property getters cannot suspend, so return a SuspendProvider<T> instead.
          BindingExpressionGenerator.AccessType.SUSPEND_PROVIDER
        } else if (isProviderType) {
          BindingExpressionGenerator.AccessType.PROVIDER
        } else {
          BindingExpressionGenerator.AccessType.INSTANCE
        }

      val property = propertyInfo.property

      if (contextKey in convertedProviderKeys) {
        fun IrBuilderWithScope.convertedProvider(thisReceiver: IrValueParameter): IrExpression {
          val providerKey = contextKey.asCanonicalProviderKey(usesSuspendProvider = false)
          val expressionContext =
            if (property.backingField == null) {
              shardExprContext
            } else {
              fieldInitContext
            }
          val provider =
            expressionGeneratorFactory
              .create(thisReceiver, shardContext = expressionContext)
              .generateBindingCode(
                binding,
                providerKey,
                BindingExpressionGenerator.AccessType.PROVIDER,
              )
          return typeAsProviderArgument(
            contextKey,
            provider,
            isAssisted = false,
            isGraphInstance = false,
            actualIsSuspendProvider = false,
          )
        }
        if (property.backingField == null) {
          val getter = property.getter!!
          getter.body =
            createIrBuilder(getter.symbol).run {
              irExprBodySafe(convertedProvider(getter.dispatchReceiverParameter!!))
            }
        } else {
          shardPropertiesToTypeKeys[property] = binding.typeKey
          shardPropertyInitializers +=
            property to
              { thisReceiver, _ ->
                convertedProvider(thisReceiver)
              }
        }
        continue
      }

      // Handle getter properties directly (no chunking needed).
      // The binding-code generation is eager here, so trace it per-property to see outliers.
      if (property.backingField == null) {
        trace("Init getter ${property.name}") {
          property.getter!!.apply {
            body =
              createIrBuilder(symbol).run {
                val initExpr =
                  expressionGeneratorFactory
                    .create(dispatchReceiverParameter!!, shardContext = shardExprContext)
                    .generateBindingCode(
                      binding = binding,
                      contextualTypeKey = contextKey,
                      accessType = accessType,
                      fieldInitKey = contextKey.typeKey,
                    )
                    .applyScoping()
                irExprBodySafe(initExpr)
              }
          }
        }
        continue
      }

      // For field properties, add to initializers list for potential chunking
      shardPropertiesToTypeKeys[property] = binding.typeKey

      if (isDeferred) {
        // Deferred properties are initialized with empty DelegateFactory()
        // (or SuspendDelegateFactory() for suspend bindings), then setDelegate is called
        // after all properties in this shard are initialized.
        val deferredType = contextKey.typeKey.type
        val delegateCtor =
          if (isSuspendBinding) {
            metroSymbols.metroSuspendDelegateFactoryConstructor
          } else {
            metroSymbols.metroDelegateFactoryConstructor
          }
        val init: PropertyInitializer = { _, _ ->
          irInvoke(
            callee = delegateCtor,
            typeHint = delegateCtor.owner.returnType.rawType().typeWith(deferredType),
            typeArgs = listOf(deferredType),
          )
        }
        shardPropertyInitializers += property to init
        shardDeferredProperties +=
          DeferredPropertyInfo(contextKey.typeKey, property, switchingId, isSuspendBinding)
      } else {
        val switchingProvider = switchingProviders.forBinding(isSuspendBinding)
        val initExpression: PropertyInitializer =
          if (switchingId != null && switchingProvider != null) {
            { thisReceiver: IrValueParameter, _: IrTypeKey ->
              switchingProvider
                .construct(this, thisReceiver, contextKey.typeKey.type, switchingId)
                .applyScoping()
            }
          } else {
            { thisReceiver: IrValueParameter, fieldInitKey: IrTypeKey ->
              expressionGeneratorFactory
                .create(thisReceiver, shardContext = fieldInitContext)
                .generateBindingCode(
                  binding,
                  contextualTypeKey = contextKey,
                  accessType = accessType,
                  fieldInitKey = fieldInitKey,
                )
                .applyScoping()
            }
          }

        val isLargeMultibinding =
          binding is IrBinding.Multibinding &&
            binding.sourceBindings.size > options.multibindingGetterThreshold
        if (isLargeMultibinding) {
          val initializerProperty =
            shard.shardClass.createBindingProperty(
              contextKey,
              property.name.suffixIfNot("Initializer"),
              property.backingField!!.type,
              PropertyKind.GETTER,
            )
          val getter = initializerProperty.getter!!
          getter.body =
            createIrBuilder(getter.symbol).run {
              val expression =
                expressionGeneratorFactory
                  .create(getter.dispatchReceiverParameter!!, shardContext = shardExprContext)
                  .generateBindingCode(binding, contextKey, accessType, contextKey.typeKey)
                  .applyScoping()
              irExprBodySafe(expression)
            }
          shardPropertyInitializers +=
            property to
              { thisReceiver, _ ->
                irGetProperty(irGet(thisReceiver), initializerProperty)
              }
        } else {
          shardPropertyInitializers += property to initExpression
        }
      }
    }
  }

  /** Applies chunking logic to shard property initializers. */
  private fun generateShardChunking(
    shard: Shard,
    shardExprContext: ShardExpressionContext?,
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
    shardPropertyInitializers: List<Pair<IrProperty, PropertyInitializer>>,
    shardPropertiesToTypeKeys: Map<IrProperty, IrTypeKey>,
    shardDeferredProperties: List<DeferredPropertyInfo>,
    switchingProviders: GeneratedSwitchingProviders,
    thisReceiverParameter: IrValueParameter,
    constructorStatements: MutableList<InitStatement>,
  ) {
    val mustChunkInits = shardPropertyInitializers.size > options.statementsPerInitFun

    // Helper to generate setDelegate calls for deferred properties in this shard
    fun IrBuilderWithScope.generateDeferredSetDelegateCalls(
      thisReceiver: IrValueParameter,
    ): List<IrStatement> = buildList {
      for ((deferredTypeKey, deferredProperty, switchingId, isSuspend) in shardDeferredProperties) {
        val binding = bindingGraph.requireBinding(deferredTypeKey)
        val companion =
          if (isSuspend) metroSymbols.metroSuspendDelegateFactoryCompanion
          else metroSymbols.metroDelegateFactoryCompanion
        val setDelegate =
          if (isSuspend) metroSymbols.metroSuspendDelegateFactorySetDelegate
          else metroSymbols.metroDelegateFactorySetDelegate
        val wrappedContextKey =
          if (isSuspend) binding.contextualTypeKey.wrapInSuspendProvider()
          else binding.contextualTypeKey.wrapInProvider()
        add(
          irInvoke(
            dispatchReceiver = irGetObject(companion),
            callee = setDelegate,
            typeArgs = listOf(deferredTypeKey.type),
            args =
              listOf(
                irGetProperty(irGet(thisReceiver), deferredProperty),
                generateProviderExpression(
                  binding = binding,
                  contextKey = wrappedContextKey,
                  switchingId = switchingId,
                  switchingProviders = switchingProviders,
                  thisReceiver = thisReceiver,
                  shardExprContext = shardExprContext,
                  expressionGeneratorFactory = expressionGeneratorFactory,
                  fieldInitKey = deferredTypeKey,
                  applyScoping = binding.isScoped(),
                ),
              ),
          ),
        )
      }
    }

    if (mustChunkInits) {
      trace("Generate chunked inits") {
        // Init functions share the shard's name allocator with multibinding helpers.
        generateChunkedInits(
          shard = shard,
          shardFunctionNameAllocator = functionNamesFor(shard.shardClass),
          shardPropertyInitializers = shardPropertyInitializers,
          shardPropertiesToTypeKeys = shardPropertiesToTypeKeys,
          generateDeferredSetDelegateCalls = { thisReceiver ->
            generateDeferredSetDelegateCalls(thisReceiver)
          },
          constructorStatements = constructorStatements,
        )
      }
    } else {
      trace("Generate direct inits") {
        generateDirectInits(
          shard = shard,
          shardPropertyInitializers = shardPropertyInitializers,
          shardPropertiesToTypeKeys = shardPropertiesToTypeKeys,
          thisReceiverParameter = thisReceiverParameter,
          generateDeferredSetDelegateCalls = { thisReceiver ->
            generateDeferredSetDelegateCalls(thisReceiver)
          },
        )
      }
    }
  }

  /** Applies chunked initialization for large shards. */
  private fun generateChunkedInits(
    shard: Shard,
    shardFunctionNameAllocator: NameAllocator,
    shardPropertyInitializers: List<Pair<IrProperty, PropertyInitializer>>,
    shardPropertiesToTypeKeys: Map<IrProperty, IrTypeKey>,
    generateDeferredSetDelegateCalls: IrBuilderWithScope.(IrValueParameter) -> List<IrStatement>,
    constructorStatements: MutableList<InitStatement>,
  ) {
    val chunks =
      buildList<InitStatement> {
          shardPropertyInitializers.forEach { (property, init) ->
            val typeKey = shardPropertiesToTypeKeys.getValue(property)
            add { thisReceiver ->
              irSetField(irGet(thisReceiver), property.backingField!!, init(thisReceiver, typeKey))
            }
          }
        }
        .chunked(options.statementsPerInitFun)

    val targetThisReceiver = shard.shardClass.thisReceiverOrFail

    val initFunctionsToCall = chunks.map { statementsChunk ->
      val initName = shardFunctionNameAllocator.newName("init")
      shard.shardClass
        .addFunction(initName, irBuiltIns.unitType, visibility = DescriptorVisibilities.PRIVATE)
        .apply {
          val localReceiver = targetThisReceiver.copyTo(this)
          setDispatchReceiver(localReceiver)
          buildBlockBody {
            for (statement in statementsChunk) {
              +statement(localReceiver)
            }
          }
        }
    }
    codegenStats?.run { shardedInitFunctions += initFunctionsToCall.size }

    if (shard.isGraphAsShard) {
      // For graph-as-shard, add init calls to main constructor
      constructorStatements += buildList {
        initFunctionsToCall.forEach { initFunction ->
          add { dispatchReceiver ->
            irInvoke(dispatchReceiver = irGet(dispatchReceiver), callee = initFunction.symbol)
          }
        }
      }
    } else {
      // For nested shard, add init calls to shard constructor
      shard.shardClass.buildShardConstructor {
        // Initialize graph property field from constructor parameter (if needed)
        shard.graphProperty?.backingField?.let { graphBackingField ->
          +irSetField(irGet(targetThisReceiver), graphBackingField, irGet(shard.graphParam!!))
        }
        initFunctionsToCall.forEach { initFunction ->
          +irInvoke(dispatchReceiver = irGet(targetThisReceiver), callee = initFunction.symbol)
        }
        // Add setDelegate calls for deferred properties in this shard
        generateDeferredSetDelegateCalls(targetThisReceiver).forEach { +it }
      }
    }
  }

  /** Applies direct initialization for small shards. */
  private fun generateDirectInits(
    shard: Shard,
    shardPropertyInitializers: List<Pair<IrProperty, PropertyInitializer>>,
    shardPropertiesToTypeKeys: Map<IrProperty, IrTypeKey>,
    thisReceiverParameter: IrValueParameter,
    generateDeferredSetDelegateCalls: IrBuilderWithScope.(IrValueParameter) -> List<IrStatement>,
  ) {
    if (shard.isGraphAsShard) {
      // For graph-as-shard, use initFinal (field initializer)
      shardPropertyInitializers.forEach { (property, init) ->
        property.initFinal {
          val typeKey = shardPropertiesToTypeKeys.getValue(property)
          init(thisReceiverParameter, typeKey)
        }
      }
    } else {
      // For nested shard, set fields in constructor body
      shard.shardClass.buildShardConstructor {
        val targetThisReceiver = shard.shardClass.thisReceiverOrFail

        // Initialize graph property field from constructor parameter (if needed)
        shard.graphProperty?.backingField?.let { graphBackingField ->
          +irSetField(irGet(targetThisReceiver), graphBackingField, irGet(shard.graphParam!!))
        }
        for ((property, init) in shardPropertyInitializers) {
          val typeKey = shardPropertiesToTypeKeys.getValue(property)
          +irSetField(
            irGet(targetThisReceiver),
            property.backingField!!,
            init(targetThisReceiver, typeKey),
          )
        }
        // Add setDelegate calls for deferred properties in this shard
        generateDeferredSetDelegateCalls(targetThisReceiver).forEach { +it }
      }
    }
  }

  private fun IrClass.buildShardConstructor(body: IrBlockBodyBuilder.() -> Unit = {}) {
    val shardConstructor = primaryConstructor!!
    shardConstructor.buildBlockBody {
      +irDelegatingConstructorCall(irBuiltIns.anyClass.owner.primaryConstructor!!)
      body()
    }
  }

  /** Adds deferred setDelegate statements for graph-as-shard mode. */
  private fun addGraphAsShardDeferredStatements(
    shardDeferredProperties: List<DeferredPropertyInfo>,
    switchingProviders: GeneratedSwitchingProviders,
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
    constructorStatements: MutableList<InitStatement>,
  ) {
    constructorStatements +=
      shardDeferredProperties.map { (deferredTypeKey, deferredProperty, switchingId, isSuspend) ->
        val initStatement: InitStatement = { thisReceiver ->
          val binding = bindingGraph.requireBinding(deferredTypeKey)
          val companion =
            if (isSuspend) metroSymbols.metroSuspendDelegateFactoryCompanion
            else metroSymbols.metroDelegateFactoryCompanion
          val setDelegate =
            if (isSuspend) metroSymbols.metroSuspendDelegateFactorySetDelegate
            else metroSymbols.metroDelegateFactorySetDelegate
          val wrappedContextKey =
            if (isSuspend) binding.contextualTypeKey.wrapInSuspendProvider()
            else binding.contextualTypeKey.wrapInProvider()
          irInvoke(
            dispatchReceiver = irGetObject(companion),
            callee = setDelegate,
            typeArgs = listOf(deferredTypeKey.type),
            args =
              listOf(
                irGetProperty(irGet(thisReceiver), deferredProperty),
                generateProviderExpression(
                  binding = binding,
                  contextKey = wrappedContextKey,
                  switchingId = switchingId,
                  switchingProviders = switchingProviders,
                  thisReceiver = thisReceiver,
                  shardExprContext = null,
                  expressionGeneratorFactory = expressionGeneratorFactory,
                  fieldInitKey = deferredTypeKey,
                  applyScoping = binding.isScoped(),
                ),
              ),
          )
        }
        initStatement
      }
  }

  /**
   * Returns true if this binding must be resolved in a suspend context in this graph. Either it's
   * directly provided by a `suspend fun` or it transitively depends on one (unwrapped). Drives all
   * suspend-flavored codegen decisions: `SuspendProvider<T>` field storage, `SuspendDoubleCheck`
   * scoping, and `SuspendDelegateFactory` cycle-breaking.
   */
  private val IrBinding.isSuspendInGraph: Boolean
    get() = isSuspend || bindingGraph.isTransitivelySuspend(typeKey)

  private fun IrBinding.isSuspendInGraph(contextKey: IrContextualTypeKey): Boolean {
    // Building a map of suspend providers doesn't invoke its contributions.
    if (this is IrBinding.Multibinding && contextKey.isMapSuspendProvider) {
      return false
    }
    return isSuspendInGraph
  }

  /** Computes binding metadata for property generation. */
  private fun computeBindingMetadata(
    binding: IrBinding,
    propertyType: PropertyKind,
    collectedContextKey: IrContextualTypeKey,
    collectedIsProviderType: Boolean,
  ): BindingMetadata {
    val key = binding.typeKey
    val isProviderType = collectedIsProviderType
    val isSuspendBinding = binding.isSuspendInGraph(collectedContextKey)

    val isProviderGetter = propertyType == PropertyKind.GETTER && isProviderType
    val requiresProviderWrapper = propertyType == PropertyKind.FIELD || isProviderGetter

    // A getter returns a suspend provider so its caller can invoke it in a suspend context.
    val usesSuspendProvider = isSuspendBinding && requiresProviderWrapper
    val finalContextKey =
      if (usesSuspendProvider) {
        collectedContextKey.wrapInSuspendProvider()
      } else {
        collectedContextKey.letIf(isProviderType) { it.wrapInProvider() }
      }
    val suffix: String
    val kind: MemberNamer.Kind
    val irType =
      if (binding is IrBinding.ConstructorInjected && binding.isAssisted) {
        suffix = "Factory"
        kind = MemberNamer.Kind.FACTORY
        binding.classFactory.factoryClass.typeWith()
      } else if (propertyType == PropertyKind.GETTER || binding is IrBinding.Multibinding) {
        if (isProviderType) {
          suffix =
            if (usesSuspendProvider) {
              "SuspendProvider"
            } else {
              "Provider"
            }
          kind = MemberNamer.Kind.PROVIDER
        } else {
          suffix = ""
          kind = MemberNamer.Kind.INSTANCE
        }
        finalContextKey.toIrType()
      } else if (isSuspendBinding) {
        // Suspend bindings use SuspendProvider<T> for field storage
        suffix = "SuspendProvider"
        kind = MemberNamer.Kind.PROVIDER
        metroSymbols.metroSuspendProvider.typeWith(key.type)
      } else {
        suffix = "Provider"
        kind = MemberNamer.Kind.PROVIDER
        metroSymbols.metroProvider.typeWith(key.type)
      }

    return BindingMetadata(
      propertyKind = propertyType,
      contextKey = finalContextKey,
      irType = irType,
      nameHint = binding.nameHint.decapitalizeUS().suffixIfNot(suffix).asName(),
      kind = kind,
      isScoped = binding.isScoped(),
    )
  }

  // Helper to compute binding metadata
  data class BindingMetadata(
    val propertyKind: PropertyKind,
    val contextKey: IrContextualTypeKey,
    val irType: IrType,
    val nameHint: Name,
    val kind: MemberNamer.Kind,
    val isScoped: Boolean,
  )

  /**
   * The generated switching provider classes for one graph or shard.
   *
   * @property synchronous Dispatches bindings resolved in a regular context.
   * @property suspending Dispatches bindings that must be resolved in a suspend context.
   */
  private data class GeneratedSwitchingProviders(
    val synchronous: SwitchingProviderGenerator.SwitchingProvider?,
    val suspending: SwitchingProviderGenerator.SwitchingProvider?,
  ) {
    fun forBinding(isSuspend: Boolean): SwitchingProviderGenerator.SwitchingProvider? =
      if (isSuspend) suspending else synchronous
  }

  /**
   * Info for deferred properties that need setDelegate calls. Includes the switchingId so that
   * deferred bindings can also use the appropriate switching provider when switching providers are
   * enabled.
   */
  data class DeferredPropertyInfo(
    val typeKey: IrTypeKey,
    val property: IrProperty,
    val switchingId: Int?,
    /** True when the bound type is suspend; the delegate is a SuspendDelegateFactory then. */
    val isSuspend: Boolean,
  )

  /**
   * Generates a provider expression that either uses the binding's switching provider (when
   * switching providers are enabled and the binding is eligible) or falls back to direct provider
   * generation.
   *
   * This is used for both regular property initialization and setDelegate calls for deferred
   * bindings, ensuring consistent behavior between the two paths.
   */
  context(scope: IrBuilderWithScope)
  private fun generateProviderExpression(
    binding: IrBinding,
    contextKey: IrContextualTypeKey,
    switchingId: Int?,
    switchingProviders: GeneratedSwitchingProviders,
    thisReceiver: IrValueParameter,
    shardExprContext: ShardExpressionContext?,
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
    fieldInitKey: IrTypeKey,
    applyScoping: Boolean,
  ): IrExpression =
    with(scope) {
      val isSuspendBinding = binding.isSuspendInGraph(contextKey)
      val switchingProvider = switchingProviders.forBinding(isSuspendBinding)
      val providerExpr =
        if (switchingId != null && switchingProvider != null) {
          switchingProvider.construct(this, thisReceiver, binding.typeKey.type, switchingId)
        } else {
          val accessType =
            if (isSuspendBinding) {
              BindingExpressionGenerator.AccessType.SUSPEND_PROVIDER
            } else {
              BindingExpressionGenerator.AccessType.PROVIDER
            }
          expressionGeneratorFactory
            .create(thisReceiver, shardContext = shardExprContext)
            .generateBindingCode(
              binding = binding,
              contextualTypeKey = contextKey,
              accessType = accessType,
              fieldInitKey = fieldInitKey,
            )
        }

      return if (applyScoping) {
        if (isSuspendBinding) {
          providerExpr.suspendDoubleCheck(metroSymbols, binding.typeKey)
        } else {
          providerExpr.doubleCheck(metroSymbols, binding.typeKey)
        }
      } else {
        providerExpr
      }
    }

  /**
   * Implements [member] by calling the target's generated factory with the member's arguments. The
   * factory instance comes from the same code path as an `@AssistedFactory` binding's delegate
   * factory, so it reads the target's dependencies from the graph's properties and shards.
   */
  private fun implementImplicitAssistedFactory(
    member: ImplicitAssistedFactoryMember,
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
  ) {
    val targetBinding = bindingGraph.implicitAssistedFactoryTarget(member)
    val irFunction = member.metroFunction.ir
    val declarationToFinalize =
      irFunction.propertyIfAccessorCompat.expectAs<IrOverridableDeclaration<*>>()
    if (declarationToFinalize.isFakeOverride) {
      declarationToFinalize.finalizeFakeOverride(graphClass.thisReceiverOrFail)
    }

    val thisReceiver = irFunction.dispatchReceiverParameter!!
    val memberParameters = irFunction.regularParameters
    irFunction.body =
      withIrBuilder(irFunction.symbol) {
        irExprBodySafe(
          traceGeneratedGraphEntryPoint(
            thisReceiverParameter = thisReceiver,
            function = irFunction,
            contextualTypeKey = targetBinding.contextualTypeKey,
            kind = TRACE_KIND_ASSISTED_FACTORY,
            returnType = irFunction.returnType,
          ) {
            val targetFactory =
              expressionGeneratorFactory
                .create(thisReceiver)
                .generateBindingCode(
                  targetBinding,
                  contextualTypeKey = targetBinding.contextualTypeKey,
                  accessType = BindingExpressionGenerator.AccessType.INSTANCE,
                )
            irInvoke(
              dispatchReceiver = targetFactory,
              callee = targetBinding.classFactory.invokeFunctionSymbol,
              typeHint = irFunction.returnType,
              args = member.argumentIndices.map { index -> irGet(memberParameters[index]) },
            )
          },
        )
      }
  }

  // TODO add asProvider support?
  private fun IrClass.addSimpleInstanceProperty(
    name: String,
    typeKey: IrTypeKey,
    fieldType: IrType = typeKey.type,
    initializerExpression: IrBuilderWithScope.() -> IrExpression,
  ): IrProperty = addProperty {
    this.name = name.decapitalizeUS().asName()
    this.visibility = DescriptorVisibilities.PRIVATE
  }
    .apply { this.addBackingFieldCompat { this.type = fieldType } }
    .initFinal { initializerExpression() }

  private fun GraphNode.Local.implementOverrides(
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
    constructorStatements: MutableList<InitStatement>,
  ) {
    // When several accessors request the same key and return type, later ones call the first. That
    // keeps the binding's code in one place without a separate private getter. Traced graphs skip
    // this so each accessor still reports its own entry point. The return type matters because
    // interop accessors with the same key can convert the value differently.
    val canShareAccessors = graphClass.runtimeTraceContextProperty == null
    val firstAccessors = mutableMapOf<Pair<IrContextualTypeKey, IrType>, IrSimpleFunction>()
    val accessorProviders = mutableMapOf<Pair<IrContextualTypeKey, IrType>, IrProperty>()

    // Implement abstract getters for accessors
    for ((contextualTypeKey, function, isOptionalDep) in accessors) {
      val binding = bindingGraph.findBinding(contextualTypeKey.typeKey)

      if (isOptionalDep && binding == null) {
        continue // Just use its default impl
      } else if (binding == null) {
        // Should never happen
        reportCompilerBug("No binding found for $contextualTypeKey")
      }

      val irFunction = function.ir
      irFunction.apply {
        val declarationToFinalize =
          irFunction.propertyIfAccessorCompat.expectAs<IrOverridableDeclaration<*>>()
        if (declarationToFinalize.isFakeOverride) {
          declarationToFinalize.finalizeFakeOverride(graphClass.thisReceiverOrFail)
        }
        val accessorKey = contextualTypeKey to irFunction.returnType
        val firstAccessor = firstAccessors[accessorKey]
        if (canShareAccessors && firstAccessor != null) {
          body =
            withIrBuilder(symbol) {
              irExprBodySafe(
                irInvoke(
                  dispatchReceiver = irGet(irFunction.dispatchReceiverParameter!!),
                  callee = firstAccessor.symbol,
                  typeHint = irFunction.returnType,
                ),
              )
            }
          return@apply
        }
        firstAccessors[accessorKey] = irFunction

        fun IrBuilderWithScope.accessorExpression(thisReceiver: IrValueParameter): IrExpression {
          return typeAsProviderArgument(
            contextualTypeKey,
            expressionGeneratorFactory
              .create(thisReceiver)
              .generateBindingCode(binding, contextualTypeKey = contextualTypeKey),
            isAssisted = false,
            isGraphInstance = false,
            actualIsSuspendProvider =
              BindingExpressionGenerator.AccessType.of(contextualTypeKey).isSuspendProvider,
          )
        }

        val providerProperty = bindingPropertyContext.get(contextualTypeKey)
        val hasStoredProvider =
          providerProperty?.property?.backingField != null &&
            providerProperty.storedKey.isWrappedInProvider
        val convertsProvider =
          contextualTypeKey.wrappedType is WrappedType.Provider &&
            providerProperty
              ?.storedKey
              ?.toIrType()
              ?.isSubtypeOf(irFunction.returnType, irTypeSystemContext) == false
        val passesThroughGraphDependency =
          binding is IrBinding.GraphDependency && binding.canPassThrough(contextualTypeKey)
        val needsConvertedProvider = hasStoredProvider && convertsProvider
        val cacheConvertedProvider = needsConvertedProvider && !options.forceProviderGetters
        val accessorProvider =
          if (cacheConvertedProvider && !passesThroughGraphDependency) {
            accessorProviders.getOrPut(accessorKey) {
              val property =
                graphClass.createBindingProperty(
                  contextualTypeKey,
                  memberNamer
                    .suggest(MemberNamer.Kind.PROVIDER) {
                      "${binding.nameHint.decapitalizeUS()}AccessorProvider"
                    }
                    .asName(),
                  irFunction.returnType,
                  PropertyKind.FIELD,
                )
              // Convert after the graph's provider fields and shards have been initialized.
              constructorStatements += { thisReceiver ->
                irSetField(
                  irGet(thisReceiver),
                  property.backingField!!,
                  accessorExpression(thisReceiver),
                )
              }
              property
            }
          } else {
            null
          }
        body =
          withIrBuilder(symbol) {
            irExprBodySafe(
              traceGeneratedGraphEntryPoint(
                thisReceiverParameter = irFunction.dispatchReceiverParameter!!,
                function = irFunction,
                contextualTypeKey = contextualTypeKey,
                kind = TRACE_KIND_ACCESSOR,
                returnType = irFunction.returnType,
              ) {
                val thisReceiver = irFunction.dispatchReceiverParameter!!
                if (accessorProvider != null) {
                  irGetProperty(irGet(thisReceiver), accessorProvider)
                } else {
                  accessorExpression(thisReceiver)
                }
              },
            )
          }
      }
    }

    // Implement abstract injectors
    injectors.forEach { (contextKey, overriddenFunction) ->
      val typeKey = contextKey.typeKey
      overriddenFunction.ir.apply {
        finalizeFakeOverride(graphClass.thisReceiverOrFail)
        val targetParam = regularParameters[0]
        val binding = bindingGraph.requireBinding(contextKey) as IrBinding.MembersInjected

        // Extract the type from MembersInjector<T>
        val wrappedType =
          typeKey.copy(typeKey.type.requireSimpleType(targetParam).arguments[0].typeOrFail)
        val injectionTraceKey = IrContextualTypeKey(wrappedType)

        // We don't get a MembersInjector instance/provider from the graph. Instead, we call
        // all the target inject functions directly
        body =
          createIrBuilder(symbol).irBlockBody {
            traceGeneratedGraphEntryPoint(
              thisReceiverParameter = overriddenFunction.ir.dispatchReceiverParameter!!,
              function = overriddenFunction.ir,
              contextualTypeKey = injectionTraceKey,
              kind = TRACE_KIND_MEMBER_INJECTOR,
            ) {
              val targetClass = graphClass.lookupClass(binding.targetClassId)!!.owner
              val injectFunctions =
                metroDeclarations.findAllInjectorsFor(targetClass).flatMap {
                  it.declaredInjectFunctions.toList()
                }
              addMemberInjection(
                callingFunction = this@apply,
                instanceReceiver = targetParam,
                injectFunctions = injectFunctions,
              ) { unmappedParameters, typeRemapper ->
                val parameters = unmappedParameters.remapTypes(typeRemapper)
                buildList {
                  for (parameter in parameters.regularParameters) {
                    val paramBinding = bindingGraph.requireBinding(parameter.contextualTypeKey)
                    if (paramBinding is IrBinding.Absent) {
                      if (parameters.regularParameters.size > 1) {
                        reportCompilerBug(
                          "Unexpected multiple parameters for member injection: $contextKey",
                        )
                      }
                      // Leave the property's default value intact when its binding is absent.
                      return@addMemberInjection null
                    } else {
                      add(
                        typeAsProviderArgument(
                          parameter.contextualTypeKey,
                          expressionGeneratorFactory
                            .create(overriddenFunction.ir.dispatchReceiverParameter!!)
                            .generateBindingCode(
                              paramBinding,
                              contextualTypeKey = parameter.contextualTypeKey,
                            ),
                          isAssisted = false,
                          isGraphInstance = false,
                          actualIsSuspendProvider =
                            BindingExpressionGenerator.AccessType.of(parameter.contextualTypeKey)
                              .isSuspendProvider,
                        ),
                      )
                    }
                  }
                }
              }
            }
          }
      }
    }

    // Implement implicit assisted factory members
    for (member in implicitAssistedFactories) {
      implementImplicitAssistedFactory(member, expressionGeneratorFactory)
    }

    // Binds stub bodies are implemented in BindsMirrorClassTransformer on the original
    // declarations. KLIB backends still need the generated graph impl to satisfy inherited
    // abstract members during deserialization.
    if (metroContext.platform.usesKlib() && bindsFunctions.isNotEmpty()) {
      for (function in bindsFunctions) {
        // Note we can't source this from the node.bindsCallables as those are pointed at their
        // original declarations and we need to implement their fake overrides here
        val irFunction = function.ir
        irFunction.apply {
          val declarationToFinalize =
            propertyIfAccessorCompat.expectAs<IrOverridableDeclaration<*>>()
          if (declarationToFinalize.isFakeOverride) {
            declarationToFinalize.finalizeFakeOverride(graphClass.thisReceiverOrFail)
          }
          // This override is the graph impl's concrete implementation of the inherited @Binds
          // member. @Binds is an identity conversion from the source parameter to the declared
          // return type, so emit that body directly rather than a placeholder stub. KLIB backends
          // deserialize and validate these inherited members before later Metro mirror code can
          // cover for them.
          val sourceParameter =
            extensionReceiverParameterCompat ?: regularParameters.singleOrNull() ?: continue
          body = createIrBuilder(symbol).run { irExprBodySafe(irGet(sourceParameter)) }
        }
      }
    }

    // Implement bodies for contributed graphs
    // Sort by keys when generating so they have deterministic ordering
    for ((typeKey, functions) in graphExtensions) {
      functions.forEach { extensionAccessor ->
        val function = extensionAccessor.accessor
        val irFunction = function.ir
        irFunction.apply {
          val declarationToFinalize =
            irFunction.propertyIfAccessorCompat.expectAs<IrOverridableDeclaration<*>>()
          if (declarationToFinalize.isFakeOverride) {
            declarationToFinalize.finalizeFakeOverride(graphClass.thisReceiverOrFail)
          }

          if (extensionAccessor.isFactory) {
            // Handled in regular accessors
          } else {
            // An implicit creator must pass its arguments to a new child, even when another
            // binding supplies the child type to the graph.
            val existing =
              if (extensionAccessor.isImplicitFactory) {
                null
              } else {
                bindingGraph.findBinding(typeKey)
              }
            val binding =
              existing
                ?: IrBinding.GraphExtension(
                  typeKey = typeKey,
                  parent = metroGraphOrFail,
                  accessor = irFunction,
                  parentGraphKey = node.typeKey,
                )
            val contextKey = IrContextualTypeKey.from(irFunction)
            body =
              createIrBuilder(symbol).run {
                irExprBodySafe(
                  traceGeneratedGraphEntryPoint(
                    thisReceiverParameter = irFunction.dispatchReceiverParameter!!,
                    function = irFunction,
                    contextualTypeKey = contextKey,
                    kind = TRACE_KIND_ACCESSOR,
                    returnType = irFunction.returnType,
                  ) {
                    typeAsProviderArgument(
                      contextKey,
                      expressionGeneratorFactory
                        .create(irFunction.dispatchReceiverParameter!!)
                        .generateBindingCode(binding = binding, contextualTypeKey = contextKey),
                      isAssisted = false,
                      isGraphInstance = false,
                      actualIsSuspendProvider =
                        BindingExpressionGenerator.AccessType.of(contextKey).isSuspendProvider,
                    )
                  },
                )
              }
          }
        }
      }
    }
  }
}

/**
 * Stores the property used to access the parent graph instance in extension graphs (inner classes).
 * This is used by child extensions to build the ancestor property chain for accessing grandparent
 * bindings.
 */
internal var IrClass.parentGraphInstanceProperty: IrProperty? by irAttribute(copyByDefault = false)

/** Stores the generated runtime trace context property for graph extension child contexts. */
internal var IrClass.runtimeTraceContextProperty: IrProperty? by irAttribute(copyByDefault = false)

/**
 * Stores the pre-computed ancestor graph property chains for extension graphs. Maps ancestor graph
 * type key -> list of properties to chain through to access that ancestor. Child extensions copy
 * this map and prepend their own parentGraphInstanceProperty.
 */
internal var IrClass.ancestorGraphPropertiesMap: Map<IrTypeKey, List<IrProperty>>? by
  irAttribute(copyByDefault = false)
