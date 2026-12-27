// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.DEFAULT_KEYS_PER_GRAPH_SHARD
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.decapitalizeUS
import dev.zacsweers.metro.compiler.expectAs
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.graphMetadataDumpPath
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MemberNamer
import dev.zacsweers.metro.compiler.ir.MetroDeclarations
import dev.zacsweers.metro.compiler.ir.RuntimeTracingAvailability
import dev.zacsweers.metro.compiler.ir.addAnnotationCompat
import dev.zacsweers.metro.compiler.ir.addDefaultConstructor
import dev.zacsweers.metro.compiler.ir.allocateName
import dev.zacsweers.metro.compiler.ir.asCanonicalProviderKey
import dev.zacsweers.metro.compiler.ir.buildAnnotation
import dev.zacsweers.metro.compiler.ir.buildBlockBody
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.copyTo
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.deepCopyWithSymbols
import dev.zacsweers.metro.compiler.ir.doubleCheck
import dev.zacsweers.metro.compiler.ir.extensionReceiverParameterCompat
import dev.zacsweers.metro.compiler.ir.finalizeFakeOverride
import dev.zacsweers.metro.compiler.ir.graph.expressions.BindingExpressionGenerator
import dev.zacsweers.metro.compiler.ir.graph.expressions.GraphExpressionGenerator
import dev.zacsweers.metro.compiler.ir.graph.expressions.ProviderExpressionOrigin
import dev.zacsweers.metro.compiler.ir.graph.expressions.ProviderExpressionRequest
import dev.zacsweers.metro.compiler.ir.graph.expressions.RuntimeTraceEmitter
import dev.zacsweers.metro.compiler.ir.graph.sharding.IrGraphShardGenerator
import dev.zacsweers.metro.compiler.ir.graph.sharding.ScopedConstructor
import dev.zacsweers.metro.compiler.ir.graph.sharding.Shard
import dev.zacsweers.metro.compiler.ir.graph.sharding.addShardClass
import dev.zacsweers.metro.compiler.ir.graphMetadata
import dev.zacsweers.metro.compiler.ir.instanceFactory
import dev.zacsweers.metro.compiler.ir.irExprBodySafe
import dev.zacsweers.metro.compiler.ir.irGetProperty
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irLambda
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.irTemporaryVariable
import dev.zacsweers.metro.compiler.ir.lookupClass
import dev.zacsweers.metro.compiler.ir.memoizingSwitchingProvider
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
import dev.zacsweers.metro.compiler.ir.suspendDoubleCheck
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.transformers.ValidationResult
import dev.zacsweers.metro.compiler.ir.transformers.addMemberInjection
import dev.zacsweers.metro.compiler.ir.typeAsProviderArgument
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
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
import dev.zacsweers.metro.compiler.tracing.diagnosticTag
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.DescriptorVisibility
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.builders.IrBlockBodyBuilder
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.declarations.addField
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.builders.declarations.addProperty
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irDelegatingConstructorCall
import org.jetbrains.kotlin.ir.builders.irExprBody
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetField
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.builders.irInt
import org.jetbrains.kotlin.ir.builders.irImplicitCast
import org.jetbrains.kotlin.ir.builders.irNull
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.irSetField
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOriginImpl
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrOverridableDeclaration
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.irAttribute
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrFunctionSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.makeNotNull
import org.jetbrains.kotlin.ir.types.makeNullable
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.util.remapTypes
import org.jetbrains.kotlin.ir.util.statements
import org.jetbrains.kotlin.load.java.JavaDescriptorVisibilities
import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.platform.jvm.isJvm

internal typealias PropertyInitializer =
  IrBuilderWithScope.(thisReceiver: IrValueParameter) -> IrExpression

internal typealias InitStatement =
  IrBuilderWithScope.(thisReceiver: IrValueParameter) -> IrStatement

private val scopeField = IrDeclarationOriginImpl("METRO_SCOPE_FIELD", isSynthetic = true)

private const val TRACE_KIND_ACCESSOR = "Accessor"
private const val TRACE_KIND_MEMBER_INJECTOR = "Member Injector"

internal class IrGraphGenerator(
  metroContext: IrMetroContext,
  traceScope: TraceScope,
  validationResult: ValidationResult,
  private val metroDeclarations: MetroDeclarations,
  private val runtimeTracingAvailability: RuntimeTracingAvailability,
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

  private val node = validationResult.node
  private val graphClass = node.metroGraphOrFail
  private val diagnosticTag = graphClass.diagnosticTag
  private val bindingGraph = validationResult.bindingGraph
  private val sealResult = validationResult.sealResult

  init {
    if (node.lifecycleClose?.isSuspend == true) {
      for (child in validationResult.childValidationResults) {
        child.node.prepareChildRegistration()
      }
    }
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

  private val functionNameAllocators = mutableMapOf<IrClass, NameAllocator>()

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
      parentBindingContext?.child(validationResult) ?: BindingPropertyContext(validationResult)
    }

  private val layout =
    trace("Compute graph layout") {
      validationResult.layout(bindingPropertyContext, runtimeTracingAvailability.isAvailable())
    }

  private val graphMetadataReporter =
    trace("Init graphMetadataReporter") { GraphMetadataReporter(reports, options) }

  private val codegenStats = if (reports != null) GraphMetadataReporter.CodegenStats() else null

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
    nameAllocator: NameAllocator = propertyNameAllocator,
  ): IrProperty {
    val property = addProperty {
      this.name = nameAllocator.newName(name)
      this.visibility = visibility
    }
      .apply {
        contextKey.typeKey.qualifier?.ir?.let { addAnnotationCompat(it.deepCopyWithSymbols()) }
      }

    return property.ensureInitialized(propertyKind, type)
  }

  fun generate(): BindingPropertyContext {
    with(graphClass) {
      val ctor = primaryConstructor!!
      val constructorStatements = mutableListOf<InitStatement>()
      val thisReceiverParameter = thisReceiverOrFail

      val parentGraphParam =
        ctor.regularParameters.firstOrNull()?.takeIf { it.origin == Origins.ParentGraphParam }
      val parentGraphInstanceProperty =
        trace("Setup parent graph property") {
          parentGraphParam?.let { addParentGraphProperty(it) }
        }

      // Process non-graph creator parameters first so the tracer input is available when the
      // runtime trace context property is initialized below.
      trace("Process creator parameters") {
        processCreatorParameters(
          ctor,
          thisReceiverParameter,
          processGraphDependencies = false,
          traceContextProperty = null,
        )
      }

      // Create managed binding containers instance properties if used
      trace("Process binding containers") {
        processBindingContainers(thisReceiverParameter)
      }

      // Set up this graph's self-binding property
      trace("Setup this-graph property") { setupThisGraphProperty(thisReceiverParameter) }

      val traceContextProperty =
        trace("Setup runtime trace context property") {
          setupRuntimeTraceContextProperty(
            thisReceiverParameter,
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
          processGraphDependencies = true,
          traceContextProperty = traceContextProperty,
        )
      }

      val propertyShards =
        trace("Generate shards") {
          IrGraphShardGenerator(
              context = metroContext,
              graphClass = graphClass,
              bindingGraph = bindingGraph,
              propertyNameAllocator = propertyNameAllocator,
              classNameAllocator = classNameAllocator,
            )
            .generateShards(
              layout.shards,
              layout.multibindings.exposedShards,
              bindingPropertyContext,
              diagnosticTag,
            )
        }

      reportProviderProperties(propertyShards)

      val expressionGeneratorFactory =
        trace("Create expression generator factory") {
          createExpressionGeneratorFactory(
            traceContextProperty,
            declareHelperOwners(propertyShards),
          )
        }

      for (shard in propertyShards) {
        trace("Process shard ${shard.shardClass.name}") {
          processShard(
            shard,
            expressionGeneratorFactory,
            thisReceiverParameter,
            constructorStatements,
          )
        }
      }

      trace("Init shard fields") { initShardFields(propertyShards, constructorStatements) }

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

      // Build all cross-shard reads with graph types before rebinding each shard's declarations.
      if (graphClass.typeParameters.isNotEmpty() && propertyShards.size > 1) {
        for (shard in propertyShards) {
          val owner = shard.shardClass
          owner.remapTypes(typeRemapperFor(owner.typeParameters.map { it.defaultType }, graphClass))
        }
      }

      // A collection can need its own shards even when all binding properties fit in the graph.
      val shardCount =
        propertyShards.count { !it.isGraphAsShard } + layout.multibindings.additionalShardCount
      codegenStats?.shards = shardCount
      if (shardCount == 0 && propertyShards.isNotEmpty()) {
        warnIfShardingThresholdNotReached(layout.propertyCount)
      }

      if (!graphClass.origin.isSyntheticGeneratedGraph) {
        trace("Generate Metro metadata") {
          val metroMetadata =
            metroDeclarations.findBindingContainer(node.sourceGraph).graphMetadata()

          reports?.write(
            graphMetadataDumpPath(node.sourceGraph.kotlinFqName.asString()),
            metroMetadata.toString(),
          )

          // Write the metadata to the metroGraph class, as that's what downstream readers are
          // looking at and is the most complete view
          graphClass.metroMetadata = metroMetadata
        }
      }
      graphMetadataReporter.write(node, bindingGraph, sealResult, codegenStats)
    }
    if (platform.isJvm()) {
      graphClass.relaxPrivateFieldsForJvm()
    }

    return bindingPropertyContext
  }

  private fun reportProviderProperties(shards: List<Shard>) {
    val stats = codegenStats ?: return

    // Each indexed binding has a switch ID but shares its cache field with other bindings.
    val properties = shards.flatMap { it.properties.bindings.values }
    val providers = properties.map { it.shardBinding }.filterNot { it.isConvertedProvider }
    val scoped = providers.filter { it.isScoped }
    stats.providerProperties = providers.size
    stats.scopedProviderProperties = scoped.size

    writeDiagnostic("keys-providerProperties", "$diagnosticTag.txt") {
      providers.joinToString("\n") { it.typeKey.toString() }
    }
    writeDiagnostic("keys-scopedProviderProperties", "$diagnosticTag.txt") {
      scoped.joinToString("\n") { it.typeKey.toString() }
    }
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
    if (visibility == DescriptorVisibilities.PRIVATE && origin != scopeField) {
      visibility = JavaDescriptorVisibilities.PACKAGE_VISIBILITY
    }
  }

  private val suspendFactoryGenerator by irLazy {
    GraphSuspendFactoryGenerator(this, graphClass, bindingGraph, classNameAllocator)
  }

  private fun createExpressionGeneratorFactory(
    traceContextProperty: IrProperty?,
    helperOwners: List<IrClass> = emptyList(),
  ): GraphExpressionGenerator.Factory {
    return GraphExpressionGenerator.Factory(
      multibindings = layout.multibindings.collections,
      declareMultibindingHelper = { receiver, chunk ->
        val owner = chunk.staticOwner?.let { helperOwners[it] } ?: receiver
        owner.addFunction(
          functionNamesFor(owner).newName("addMultibindingChunk"),
          irBuiltIns.unitType,
          visibility = chunk.visibility,
          isStatic = chunk.isStatic,
        )
      },
      context = this@IrGraphGenerator,
      traceScope = this@IrGraphGenerator,
      node = node,
      bindingPropertyContext = bindingPropertyContext,
      traceContextProperty = traceContextProperty,
      bindingGraph = bindingGraph,
      metroDeclarations = metroDeclarations,
      codegenStats = codegenStats,
      suspendFactoryGenerator = suspendFactoryGenerator,
    )
  }

  /** A static helper can use a spare slot in a property shard or a class of its own. */
  private fun declareHelperOwners(shards: List<Shard>): List<IrClass> {
    val helpers = layout.multibindings
    if (helpers.collections.isEmpty()) {
      return emptyList()
    }

    return buildList {
      for (shard in shards) {
        add(shard.shardClass)
      }

      repeat(helpers.additionalShardCount) {
        val name = classNameAllocator.newName("MultibindingShard").asName()
        val owner = graphClass.addShardClass(name, size in helpers.exposedShards)
        owner.addDefaultConstructor()
        add(owner)
      }
    }
  }

  private fun warnIfShardingThresholdNotReached(bindingCount: Int) {
    // Only warn when the user explicitly changed the threshold and expected sharding to occur.
    val threshold = options.keysPerGraphShard
    if (!options.enableGraphSharding || threshold == DEFAULT_KEYS_PER_GRAPH_SHARD) {
      return
    }

    reportCompat(
      graphClass,
      metroDiagnostics.METRO_WARNING,
      "Graph sharding is configured with keysPerGraphShard=$threshold, " +
        "but graph '${graphClass.name.asString()}' has only $bindingCount bindings " +
        "(threshold is $threshold), so sharding is not applied.",
    )
  }

  private fun IrClass.setupRuntimeTraceContextProperty(
    thisReceiverParameter: IrValueParameter,
    parentGraphInstanceProperty: IrProperty?,
  ): IrProperty? {
    if (!runtimeTracingAvailability.isAvailable()) return null

    val metroTraceContext = metroSymbols.metroTraceContext!!
    val traceContextType = metroTraceContext.defaultType
    val bootstrapExpressionGeneratorFactory =
      createExpressionGeneratorFactory(traceContextProperty = null)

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
   */
  private fun IrClass.addParentGraphProperty(parameter: IrValueParameter): IrProperty {
    val property = addProperty {
      name =
        propertyNameAllocator
          .allocateName(memberNamer, MemberNamer.Kind.INSTANCE) { parameter.name.asString() }
          .asName()
      visibility = DescriptorVisibilities.PRIVATE
    }

    with(compatContext) {
      property
        .addBackingFieldCompat {
          type = parameter.type
          visibility = DescriptorVisibilities.PRIVATE
        }
        .apply {
          initializer = createIrBuilder(symbol).run { irExprBody(irGet(parameter)) }
        }
    }

    bindingPropertyContext.registerParent(parameter.type, property)
    return property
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
    )
  }

  /** Adds a provider property wrapping [instanceProperty] if provider access to it is cached. */
  private fun IrClass.addCachedInstanceProviderProperty(
    typeKey: IrTypeKey,
    contextualTypeKey: IrContextualTypeKey,
    instanceProperty: IrProperty,
    thisReceiverParameter: IrValueParameter,
  ) {
    val providerContextKey = contextualTypeKey.wrapInProvider()
    if (providerContextKey !in layout.cachedProviderContextKeys) {
      return
    }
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
    processGraphDependencies: Boolean,
    traceContextProperty: IrProperty?,
  ) {
    val creator = node.creator ?: return

    for ((i = index, param = value) in creator.parameters.regularParameters.withIndex()) {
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

          if (traceContextProperty == null) {
            return@run provider
          }

          val emitter =
            RuntimeTraceEmitter(
              this@IrGraphGenerator,
              thisReceiverParameter,
              traceContextProperty,
            )

          // Later reads use ProviderExpressionOrigin.ProviderProperty and intentionally skip
          // decoration, so this initializer is where the local @Includes provider gets traced.
          emitter.traceProviderExpression(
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
      )
    }
  }

  /** Creates used managed container instances declared by this graph. */
  private fun IrClass.processBindingContainers(
    thisReceiverParameter: IrValueParameter,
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

  /** Add the nested shards to the graph constructor in dependency order. */
  private fun initShardFields(
    propertyShards: List<Shard>,
    constructorStatements: MutableList<InitStatement>,
  ) {
    val graphArguments = graphClass.typeParameters.map { it.defaultType }

    for (shard in propertyShards) {
      val shardField = shard.field ?: continue
      val field = checkNotNull(shardField.backingField)

      constructorStatements.add { graphThisReceiver ->
        irSetField(
          irGet(graphThisReceiver),
          field,
          irCallConstructor(shard.shardClass.primaryConstructor!!.symbol, graphArguments).apply {
            type = field.type

            // Pass graph instance if shard needs it for cross-shard access
            if (shard.graphParam != null) {
              arguments[0] = irGet(graphThisReceiver)
            }
          },
        )
      }
    }
  }

  /** Generate property initializers and wire up the delegates that break dependency cycles. */
  private fun processShard(
    shard: Shard,
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
    thisReceiverParameter: IrValueParameter,
    constructorStatements: MutableList<InitStatement>,
  ) {
    val shardExprContext =
      if (shard.field == null) {
        ReceiverScope.Graph
      } else {
        ReceiverScope.NestedShard(shard)
      }

    val shardPropertyInitializers = mutableListOf<Pair<IrProperty, PropertyInitializer>>()
    var hasLocalDispatcher = false

    fun switchingProvider(
      layout: SwitchingProviderLayout,
      fields: Shard.SwitchingFields?,
      isSuspend: Boolean,
    ): SwitchingProviderGenerator.SwitchingProvider? {
      if (layout.bindings.isEmpty()) {
        return null
      }

      val field = fields?.dispatcher

      // A shared switch without a field lives entirely in this graph's constructor.
      val type = layout.dispatcherType
      val local =
        if (field == null && type != null) {
          val name = if (isSuspend) { "suspendDispatcher" } else { "dispatcher" }
          createIrBuilder(graphClass.primaryConstructor!!.symbol)
            .irTemporaryVariable(nameHint = name, irType = type)
        } else {
          null
        }
      val dispatcher: PropertyInitializer? =
        when {
          field != null -> { receiver -> irGetProperty(irGet(receiver), field) }
          local != null -> { _ -> irGet(local) }
          else -> null
        }

      val provider =
        SwitchingProviderGenerator(
            metroContext = metroContext,
            graphOrShardClass = shard.shardClass,
            layout = layout,
            isSuspend = isSuspend,
            expressionGeneratorFactory = expressionGeneratorFactory,
            shardExprContext = shardExprContext,
            classNameAllocator = shard.classNameAllocator,
          )
          .generate(dispatcher)

      // The dispatcher captures the owner before any of its binding fields are initialized.
      if (field != null) {
        shardPropertyInitializers +=
          field to { thisReceiver -> provider.constructShared(this, thisReceiver) }
      } else if (local != null) {
        hasLocalDispatcher = true
        constructorStatements.add { receiver ->
          local.initializer = provider.constructShared(this, receiver)
          local
        }
      }

      // The cache must capture the same dispatcher that initializes ordinary scoped fields.
      val cache = fields?.cache
      if (cache != null) {
        val readDispatcher = checkNotNull(dispatcher)
        val constructor = cache.backingField!!.type.rawType().constructors.single().symbol
        shardPropertyInitializers +=
          cache to
            { thisReceiver ->
              irInvoke(
                callee = constructor,
                args = listOf(readDispatcher(thisReceiver), irInt(layout.cacheSize)),
              )
            }
      }

      return provider
    }

    val properties = shard.properties
    val switchingProviders =
      trace("Generate switching providers") {
        GeneratedSwitchingProviders(
          synchronous =
            switchingProvider(
              shard.layout.synchronous,
              properties.synchronous,
              isSuspend = false,
            ),
          suspending =
            switchingProvider(
              shard.layout.suspending,
              properties.suspending,
              isSuspend = true,
            ),
        )
      }

    // Code that runs in a nested shard's constructor reads the graph from its constructor parameter
    // instead of the field. Field initializers only run there when they aren't chunked into
    // separate init functions.
    val shardGraphParam = shard.graphParam
    val constructorExprContext =
      if (shardGraphParam != null) {
        shardExprContext.withLocalReceiver(shardGraphParam)
      } else {
        shardExprContext
      }
    val fieldInitExprContext =
      if (shard.layout.initializeInConstructor) {
        constructorExprContext
      } else {
        shardExprContext
      }

    val shardDeferredProperties = mutableListOf<DeferredPropertyInfo>()

    trace("Collect shard property initializers") {
      collectShardPropertyInitializers(
        shard = shard,
        shardExprContext = shardExprContext,
        fieldInitContext = fieldInitExprContext,
        expressionGeneratorFactory = expressionGeneratorFactory,
        shardPropertyInitializers = shardPropertyInitializers,
        shardDeferredProperties = shardDeferredProperties,
        switchingProviders = switchingProviders,
      )
    }

    // Getter-only shards still need to initialize their graph reference.
    if (shard.isGraphAsShard && shardPropertyInitializers.isEmpty()) {
      return
    }

    val statements =
      if (shard.isGraphAsShard) {
        constructorStatements
      } else {
        mutableListOf<InitStatement>()
      }

    trace("Generate shard chunking") {
      val finalFields = shard.isGraphAsShard && shard.layout.initializeInConstructor
      if (finalFields && !hasLocalDispatcher) {
        // A small graph can use final fields with their own initializers.
        for ([property, init] in shardPropertyInitializers) {
          property.initFinal { init(thisReceiverParameter) }
        }
      } else {
        val assignments =
          buildList<InitStatement> {
            for ([property, init] in shardPropertyInitializers) {
              // Assign final fields after their constructor locals are in scope.
              val field = checkNotNull(property.backingField)
              if (finalFields) {
                field.isFinal = true
              }

              add { thisReceiver ->
                irSetField(irGet(thisReceiver), field, init(thisReceiver))
              }
            }
          }
        shard.addInitializers(
          assignments,
          statements,
          inConstructor = shard.layout.initializeInConstructor,
        )
      }

      // Install delegates last because each one can read any field in the shard.
      if (shardDeferredProperties.isNotEmpty()) {
        val delegatesInConstructor = shardDeferredProperties.size <= options.statementsPerInitFun
        // Helpers read the stored graph. Only the constructor can use its graph parameter.
        val delegateContext =
          if (delegatesInConstructor) {
            constructorExprContext
          } else {
            shardExprContext
          }
        val delegates = shardDeferredProperties.map { deferred ->
          delegateInitializer(
            deferred,
            switchingProviders,
            delegateContext,
            expressionGeneratorFactory,
          )
        }
        shard.addInitializers(delegates, statements, inConstructor = delegatesInConstructor)
      }
    }

    if (!shard.isGraphAsShard) {
      shard.buildConstructor(statements)
    }
  }

  /** Emit only field access and construction here. The runtime inlines the cache protocol. */
  private fun initializeScopedGetter(
    getter: IrSimpleFunction,
    constructor: ScopedConstructor,
    capture: IrBuilderWithScope.() -> IrExpression,
  ) {
    fun IrField.makeVolatile() {
      origin = scopeField
      isFinal = false
      addAnnotationCompat(buildAnnotation(symbol, checkNotNull(metroSymbols.jvmVolatile)))
    }

    val factory = constructor.factory
    val lock = constructor.lock
    val captures = lock.type.isNullable()

    // Layout counted a provider. This getter replaces it and can call a zero-argument constructor.
    codegenStats?.run {
      providerProperties--
      scopedProviderProperties--
      if (!captures) {
        classConstructorDirectInvocations++
      }
    }

    val lockType = lock.type.makeNotNull()
    lock.initializer = createIrBuilder(lock.symbol).run {
      if (captures) {
        lock.makeVolatile()
        irExprBody(irImplicitCast(capture(), lock.type))
      } else {
        // A stateless factory may be shared. Give each binding a private monitor.
        lock.origin = scopeField
        lock.isFinal = true
        irExprBody(irCallConstructor(irBuiltIns.anyClass.constructors.single(), emptyList()))
      }
    }

    val type = getter.returnType
    val receiver = getter.dispatchReceiverParameter!!
    val name = propertyNameAllocator.newName("cached")
    val value = graphClass.addField(name, type.makeNullable(), DescriptorVisibilities.PRIVATE)
    value.makeVolatile()

    // A child can call the getter. Both fields stay private to this graph.
    getter.visibility = JavaDescriptorVisibilities.PACKAGE_VISIBILITY
    getter.body = createIrBuilder(getter.symbol).run {
      fun read(field: IrField) = irLambda(getter, null, emptyList(), field.type) {
        +irReturn(irGetField(irGet(receiver), field))
      }

      val create = irLambda(getter, null, listOf(lockType), type) { fn ->
        if (captures) {
          val snapshot = irGet(fn.regularParameters.single())
          +irReturn(irInvoke(snapshot, callee = factory.invokeFunctionSymbol, typeHint = type))
        } else {
          +irReturn(irCallConstructor(checkNotNull(factory.targetConstructor).symbol, emptyList()))
        }
      }

      val publish = irLambda(getter, null, listOf(type), irBuiltIns.unitType) { fn ->
        +irSetField(irGet(receiver), value, irGet(fn.regularParameters.single()))
        if (captures) {
          +irSetField(irGet(receiver), lock, irNull())
        }
      }

      irExprBodySafe(
        irInvoke(
          callee = checkNotNull(metroSymbols.scopedConstructor),
          typeHint = type,
          typeArgs = listOf(type, lockType),
          args = listOf(read(value), read(lock), create, publish),
        )
      )
    }
  }

  /** Collects property initializers for a single shard. */
  private fun collectShardPropertyInitializers(
    shard: Shard,
    shardExprContext: ReceiverScope,
    fieldInitContext: ReceiverScope,
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
    shardPropertyInitializers: MutableList<Pair<IrProperty, PropertyInitializer>>,
    shardDeferredProperties: MutableList<DeferredPropertyInfo>,
    switchingProviders: GeneratedSwitchingProviders,
  ) {
    for ([contextKey, propertyInfo] in shard.properties.bindings) {
      val shardBinding = propertyInfo.shardBinding
      val binding = shardBinding.binding
      val isProviderType = contextKey.isWrappedInProvider
      val isScoped = shardBinding.isScoped
      val isDeferred = shardBinding.isDeferred
      val switchingId = shardBinding.switchingId

      val isSuspendBinding = bindingGraph.isSuspend(binding, contextKey)
      val requiresDoubleCheck = isScoped && (isProviderType || isSuspendBinding)

      context(scope: IrBuilderWithScope)
      fun IrExpression.applyScoping(): IrExpression {
        return if (requiresDoubleCheck) {
          if (isSuspendBinding) {
            suspendDoubleCheck(metroSymbols, binding.providerValueType())
          } else {
            doubleCheck(metroSymbols, binding.providerValueType())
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

      val constructor = propertyInfo.scopedConstructor
      if (constructor != null) {
        initializeScopedGetter(property.getter!!, constructor) {
          expressionGeneratorFactory
            .create(graphClass.thisReceiverOrFail, fieldInitContext)
            .generateBindingCode(binding, contextKey, accessType, binding.typeKey)
        }
        continue
      }

      if (shardBinding.isConvertedProvider) {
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
              .create(thisReceiver, receiverScope = expressionContext)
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
            actualAccess = BindingExpressionGenerator.AccessType.PROVIDER,
          )
        }
        if (property.backingField == null) {
          val getter = property.getter!!
          getter.body =
            createIrBuilder(getter.symbol).run {
              irExprBodySafe(convertedProvider(getter.dispatchReceiverParameter!!))
            }
        } else {
          shardPropertyInitializers +=
            property to
              { thisReceiver ->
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
                    .create(dispatchReceiverParameter!!, receiverScope = shardExprContext)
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

      // For field properties, add to initializers list for potential chunking.
      if (isDeferred) {
        // Deferred properties are initialized with empty DelegateFactory()
        // (or SuspendDelegateFactory() for suspend bindings), then setDelegate is called
        // after all properties in this shard are initialized.
        val deferredType = binding.providerValueType()
        val delegateCtor =
          if (isSuspendBinding) {
            metroSymbols.metroSuspendDelegateFactoryConstructor
          } else {
            metroSymbols.metroDelegateFactoryConstructor
          }
        val init: PropertyInitializer = { _ ->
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
        val fieldType = property.backingField!!.type
        val isLargeMultibinding =
          binding is IrBinding.Multibinding &&
            binding.sourceBindings.size > options.multibindingGetterThreshold
        if (isLargeMultibinding) {
          val initializerProperty =
            shard.shardClass.createBindingProperty(
              contextKey,
              property.name.suffixIfNot("Initializer"),
              fieldType,
              PropertyKind.GETTER,
              nameAllocator = shard.propertyNameAllocator,
            )
          val getter = initializerProperty.getter!!
          getter.body =
            createIrBuilder(getter.symbol).run {
              val expression =
                expressionGeneratorFactory
                  .create(getter.dispatchReceiverParameter!!, receiverScope = shardExprContext)
                  .generateBindingCode(binding, contextKey, accessType, contextKey.typeKey)
                  .applyScoping()
              irExprBodySafe(expression)
            }
          shardPropertyInitializers +=
            property to
              { thisReceiver ->
                irGetProperty(irGet(thisReceiver), initializerProperty)
              }
        } else {
          val storesDoubleCheck =
            requiresDoubleCheck &&
              fieldType.classOrNull == metroSymbols.metroFrameworkSymbols.doubleCheck
          shardPropertyInitializers +=
            property to
              { thisReceiver ->
                generateProviderExpression(
                    binding = binding,
                    contextKey = contextKey,
                    switchingId = switchingId,
                    switchingProviders = switchingProviders,
                    thisReceiver = thisReceiver,
                    shardExprContext = fieldInitContext,
                    expressionGeneratorFactory = expressionGeneratorFactory,
                    fieldInitKey = binding.typeKey,
                    applyScoping = requiresDoubleCheck,
                    accessType = accessType,
                  )
                  .letIf(storesDoubleCheck) { irImplicitCast(it, fieldType) }
              }
        }
      }
    }
  }

  /**
   * Bound each phase independently so a few cycles can still use the graph constructor parameter.
   */
  private fun Shard.addInitializers(
    statements: List<InitStatement>,
    constructor: MutableList<InitStatement>,
    inConstructor: Boolean,
  ) {
    if (inConstructor) {
      constructor += statements
      return
    }

    // Init functions share the shard's name allocator with multibinding helpers.
    val names = functionNamesFor(shardClass)
    for (chunk in statements.chunked(options.statementsPerInitFun)) {
      val init =
        shardClass.addFunction(
          names.newName("init"),
          irBuiltIns.unitType,
          visibility = DescriptorVisibilities.PRIVATE,
        )
      // The class owns the receiver's type parameters. The init helper has none.
      val shardReceiver = shardClass.thisReceiverOrFail
      val receiver = shardReceiver.copyTo(init, type = shardReceiver.type)
      init.setDispatchReceiver(receiver)
      init.buildBlockBody {
        for (statement in chunk) {
          +statement(receiver)
        }
      }

      codegenStats?.run { shardedInitFunctions++ }
      constructor += { thisReceiver ->
        irInvoke(dispatchReceiver = irGet(thisReceiver), callee = init.symbol)
      }
    }
  }

  /** Emit the constructor after init helpers have requested any graph field they need. */
  private fun Shard.buildConstructor(statements: List<InitStatement>) {
    val receiver = shardClass.thisReceiverOrFail
    shardClass.primaryConstructor!!.buildBlockBody {
      +irDelegatingConstructorCall(irBuiltIns.anyClass.owner.primaryConstructor!!)

      // Store the graph only if a method needed it outside this constructor.
      if (graphProperty != null && graphProperty.isInitialized()) {
        val field = graphProperty.value.backingField!!
        +irSetField(irGet(receiver), field, irGet(graphParam!!))
      }

      for (statement in statements) {
        +statement(receiver)
      }
    }
  }

  /** Install the provider in the placeholder that breaks this cycle. */
  private fun delegateInitializer(
    deferred: DeferredPropertyInfo,
    switchingProviders: GeneratedSwitchingProviders,
    receiverScope: ReceiverScope,
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
  ): InitStatement = { thisReceiver ->
    val (deferredTypeKey = typeKey, deferredProperty = property, switchingId, isSuspend) = deferred
    val binding = bindingGraph.requireBinding(deferredTypeKey)
    val companion: IrClassSymbol
    val setDelegate: IrFunctionSymbol
    val wrappedContextKey: IrContextualTypeKey
    if (isSuspend) {
      companion = metroSymbols.metroSuspendDelegateFactoryCompanion
      setDelegate = metroSymbols.metroSuspendDelegateFactorySetDelegate
      wrappedContextKey = binding.contextualTypeKey.wrapInSuspendProvider()
    } else {
      companion = metroSymbols.metroDelegateFactoryCompanion
      setDelegate = metroSymbols.metroDelegateFactorySetDelegate
      wrappedContextKey = binding.contextualTypeKey.wrapInProvider()
    }

    val delegate =
      generateProviderExpression(
        binding = binding,
        contextKey = wrappedContextKey,
        switchingId = switchingId,
        switchingProviders = switchingProviders,
        thisReceiver = thisReceiver,
        shardExprContext = receiverScope,
        expressionGeneratorFactory = expressionGeneratorFactory,
        fieldInitKey = deferredTypeKey,
        applyScoping = binding.isScoped(),
      )

    irInvoke(
      dispatchReceiver = irGetObject(companion),
      callee = setDelegate,
      typeArgs = listOf(binding.providerValueType()),
      args = listOf(irGetProperty(irGet(thisReceiver), deferredProperty), delegate),
    )
  }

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
      if (isSuspend) {
        suspending
      } else {
        synchronous
      }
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
    shardExprContext: ReceiverScope,
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
    fieldInitKey: IrTypeKey,
    applyScoping: Boolean,
    accessType: BindingExpressionGenerator.AccessType =
      BindingExpressionGenerator.AccessType.of(contextKey),
  ): IrExpression =
    with(scope) {
      val isSuspendBinding = accessType == BindingExpressionGenerator.AccessType.SUSPEND_PROVIDER
      val switchingProvider = switchingProviders.forBinding(isSuspendBinding)
      val valueType = binding.providerValueType()
      val providerExpr =
        if (switchingId != null && switchingProvider != null) {
          val dispatcher = switchingProvider.dispatcher
          if (dispatcher != null && binding.requiresMemoizedProvider()) {
            // The factory already caches this binding, even when it backs a deferred delegate.
            return dispatcher(thisReceiver)
              .memoizingSwitchingProvider(
                metroSymbols,
                binding,
                valueType,
                switchingId,
                isSuspendBinding,
              )
          }

          // Only the selected unscoped provider uses the dispatcher's stored ID.
          val shared = switchingProvider.dispatcherBinding
          if (dispatcher != null && shared?.id == switchingId) {
            val type = shared.contextKey.toIrType()
            return irImplicitCast(dispatcher(thisReceiver), type)
          }

          switchingProvider.construct(this, thisReceiver, valueType, switchingId)
        } else {
          expressionGeneratorFactory
            .create(thisReceiver, receiverScope = shardExprContext)
            .generateBindingCode(
              binding = binding,
              contextualTypeKey = contextKey,
              accessType = accessType,
              fieldInitKey = fieldInitKey,
            )
        }

      return if (applyScoping) {
        if (isSuspendBinding) {
          providerExpr.suspendDoubleCheck(metroSymbols, valueType)
        } else {
          providerExpr.doubleCheck(metroSymbols, valueType)
        }
      } else {
        providerExpr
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
    .apply { with(compatContext) { addBackingFieldCompat { type = fieldType } } }
    .initFinal { initializerExpression() }

  private fun IrBinding.shouldCacheAccessorProvider(
    key: IrContextualTypeKey,
    returnType: IrType,
  ): Boolean {
    val requested = key.wrappedType as? WrappedType.Provider ?: return false
    if (options.forceProviderGetters) {
      return false
    }

    if (this is IrBinding.GraphDependency && canPassThrough(key)) {
      return false
    }

    val stored = bindingPropertyContext.get(key) ?: return false
    if (stored.property.backingField == null || !stored.storedKey.isWrappedInProvider) {
      return false
    }

    return requested.needsAccessorAdapter(stored.storedKey, returnType)
  }

  private fun GraphNode.Local.implementOverrides(
    expressionGeneratorFactory: GraphExpressionGenerator.Factory,
    constructorStatements: MutableList<InitStatement>,
  ) {
    // When several accessors request the same key and return type, later ones call the first. That
    // keeps the binding's code in one place without a separate private getter. Traced graphs skip
    // this so each accessor still reports its own entry point. The return type matters because
    // interop accessors with the same key can convert the value differently.
    val canShareAccessors = graphClass.runtimeTraceContextProperty == null
    val firstAccessors =
      mutableMapOf<Triple<IrContextualTypeKey, IrType, Boolean>, IrSimpleFunction>()
    val accessorProviders = mutableMapOf<Pair<IrContextualTypeKey, IrType>, IrProperty>()

    // Implement abstract getters for accessors
    for ((
      contextualTypeKey = contextKey,
      function = metroFunction,
      isOptionalDep = isAnnotatedOptionalBinding) in accessors) {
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

        // Only a suspend accessor can await cleanup for a rejected child behind a binding alias.
        val accessorKey = Triple(contextualTypeKey, irFunction.returnType, irFunction.isSuspend)
        val firstAccessor = firstAccessors.putIfAbsent(accessorKey, irFunction)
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

        fun IrBuilderWithScope.accessorExpression(thisReceiver: IrValueParameter): IrExpression {
          return typeAsProviderArgument(
            contextualTypeKey,
            expressionGeneratorFactory
              .create(thisReceiver)
              .generateAccessor(binding, contextualTypeKey, irFunction),
            isAssisted = false,
            isGraphInstance = false,
            actualAccess = BindingExpressionGenerator.AccessType.of(contextualTypeKey),
          )
        }

        val accessorProvider =
          if (binding.shouldCacheAccessorProvider(contextualTypeKey, irFunction.returnType)) {
            accessorProviders.getOrPut(contextualTypeKey to irFunction.returnType) {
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
    injectors.forEach { (contextKey, overriddenFunction = metroFunction) ->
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
                          actualAccess =
                            BindingExpressionGenerator.AccessType.of(parameter.contextualTypeKey),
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
    for ([typeKey, functions] in graphExtensions) {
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
            // Graph extension creator. Use regular binding code gen
            // Could be a factory SAM function or a direct accessor. SAMs won't have a binding, but
            // we can synthesize one here as needed
            val binding =
              bindingGraph.findBinding(typeKey)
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
                        .generateAccessor(binding, contextKey, irFunction),
                      isAssisted = false,
                      isGraphInstance = false,
                      actualAccess = BindingExpressionGenerator.AccessType.of(contextKey),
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

/** Stores the generated runtime trace context property for graph extension child contexts. */
internal var IrClass.runtimeTraceContextProperty: IrProperty? by irAttribute(copyByDefault = false)
