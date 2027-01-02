// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.CompanionMode
import dev.zacsweers.metro.compiler.ExitProcessingException
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.exitProcessing
import dev.zacsweers.metro.compiler.expectAs
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.ir.GraphProcessingScope
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.MetroDeclarations
import dev.zacsweers.metro.compiler.ir.NOOP_TYPE_REMAPPER
import dev.zacsweers.metro.compiler.ir.RuntimeTracingAvailability
import dev.zacsweers.metro.compiler.ir.assignConstructorParamsToFields
import dev.zacsweers.metro.compiler.ir.copyParameterDefaultValues
import dev.zacsweers.metro.compiler.ir.copyTo
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.deepRemapperFor
import dev.zacsweers.metro.compiler.ir.finalizeFakeOverride
import dev.zacsweers.metro.compiler.ir.generateDefaultConstructorBody
import dev.zacsweers.metro.compiler.ir.getOrCreateGraphFactoryImplClassShell
import dev.zacsweers.metro.compiler.ir.graph.BindingPropertyContext
import dev.zacsweers.metro.compiler.ir.graph.GraphNode
import dev.zacsweers.metro.compiler.ir.graph.IrGraphGenerator
import dev.zacsweers.metro.compiler.ir.graph.generatedDynamicGraphData
import dev.zacsweers.metro.compiler.ir.graph.generatedGraphExtensionData
import dev.zacsweers.metro.compiler.ir.graph.irInitializedGraph
import dev.zacsweers.metro.compiler.ir.graphFactoryGetterOrNull
import dev.zacsweers.metro.compiler.ir.implements
import dev.zacsweers.metro.compiler.ir.irCallConstructorWithSameParameters
import dev.zacsweers.metro.compiler.ir.irExprBodySafe
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.isExternalParent
import dev.zacsweers.metro.compiler.ir.metroDumpKotlinLike
import dev.zacsweers.metro.compiler.ir.overriddenSymbolsSequence
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.reportCompat
import dev.zacsweers.metro.compiler.ir.requireNestedClass
import dev.zacsweers.metro.compiler.ir.singleAbstractFunction
import dev.zacsweers.metro.compiler.ir.staticGraphCreator
import dev.zacsweers.metro.compiler.ir.stubExpressionBody
import dev.zacsweers.metro.compiler.ir.supportsTracing
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
import dev.zacsweers.metro.compiler.ir.writeDiagnostic
import dev.zacsweers.metro.compiler.isSyntheticGeneratedGraph
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetField
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrOverridableDeclaration
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.companionObject
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isInterface
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.remapTypes

/** Emits graph bodies on the compiler thread. A child needs its parent's generated properties. */
@Inject
@SingleIn(GraphProcessingScope::class)
internal class GraphEmitter(
  context: IrMetroContext,
  private val metroDeclarations: MetroDeclarations,
  private val runtimeTracingAvailability: RuntimeTracingAvailability,
  traceScope: TraceScope,
) : IrMetroContext by context, TraceScope by traceScope {
  private var reportedRuntimeTracingUnavailable = false

  /**
   * Generates a dependency graph implementation from a validated [ValidationResult].
   *
   * Once validation finishes, generate parents first. Children can then resolve their binding
   * tokens against the properties declared by each ancestor.
   */
  fun generateDependencyGraph(
    validationResult: ValidationResult,
    parentBindingContext: BindingPropertyContext? = null,
  ) {
    val node = validationResult.node
    val metroGraph = node.metroGraphOrFail

    trace("[${metroGraph.kotlinFqName.shortName().asString()}] Generate graph") {
      try {
        trace("Implement creator functions") {
          implementCreatorFunctions(node.sourceGraph, node.creator, metroGraph)
        }

        reportRuntimeTracingUnavailableOnce(metroGraph)

        // Generate this graph's implementation. The generator's constructor does non-trivial
        // work (name-allocator preallocation over graph properties/nested classes), so trace it
        // separately from generate() to keep that cost visible instead of an opaque leading gap.
        val bindings =
          trace("Construct IrGraphGenerator") {
              IrGraphGenerator(
                metroContext = metroContext,
                traceScope = this,
                validationResult = validationResult,
                metroDeclarations = metroDeclarations,
                runtimeTracingAvailability = runtimeTracingAvailability,
                parentBindingContext = parentBindingContext,
              )
            }
            .generate()

        val extension = metroGraph.generatedGraphExtensionData
        if (extension != null && metroGraph.typeParameters.isNotEmpty()) {
          // The factory is nested in the extension, so rebind its declarations first.
          extension.factoryImpl?.remapParentTypes(extension.parentGraph)
          metroGraph.remapParentTypes(extension.parentGraph)
        }

        for (childResult in validationResult.childValidationResults) {
          generateDependencyGraph(childResult, bindings)
        }
      } catch (e: Exception) {
        if (e is ExitProcessingException) {
          // Stub the remaining overrides so invalid bytecode doesn't mask the graph diagnostic.
          node.accessors
            .asSequence()
            .map { it.metroFunction.ir }
            .plus(node.injectors.map { it.metroFunction.ir })
            .plus(node.implicitAssistedFactories.map { it.metroFunction.ir })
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

  /** Inherited provider calls and cached dependencies can both refer to the parent's parameters. */
  private fun IrClass.remapParentTypes(parentGraph: IrClass) {
    remapTypes(typeRemapperFor(typeParameters.map { it.defaultType }, parentGraph))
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

  /**
   * Emits the selected companion creators for roots and instance factories for synthetic graphs.
   */
  private fun implementCreatorFunctions(
    sourceGraph: IrClass,
    creator: GraphNode.Creator?,
    metroGraph: IrClass,
  ) {
    if (sourceGraph.origin.isSyntheticGeneratedGraph) {
      implementSyntheticCreator(metroGraph)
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

  /** Extension factories capture the parent graph. Dynamic factories capture binding containers. */
  private fun implementSyntheticCreator(graphImpl: IrClass) {
    val graphConstructor = graphImpl.primaryConstructor!!
    graphConstructor.body = graphConstructor.generateDefaultConstructorBody()

    val extension = graphImpl.generatedGraphExtensionData
    val factoryImpl =
      if (extension != null) {
        extension.factoryImpl
      } else {
        graphImpl.generatedDynamicGraphData?.factoryImpl
      }
    if (factoryImpl == null) {
      return
    }

    val factoryConstructor = factoryImpl.primaryConstructor!!
    factoryConstructor.body = factoryConstructor.generateDefaultConstructorBody()
    val fields =
      assignConstructorParamsToFields(factoryConstructor, factoryImpl, namer = memberNamer)

    val samFunction = factoryImpl.singleAbstractFunction()
    samFunction.finalizeFakeOverride(factoryImpl.thisReceiverOrFail)
    val receiver = samFunction.dispatchReceiverParameter!!
    samFunction.body =
      pluginContext.createIrBuilder(samFunction.symbol).run {
        val typeArguments = extension?.factoryImpl?.typeParameters.orEmpty().map { it.defaultType }
        val construction =
          irCallConstructor(graphConstructor.symbol, typeArguments).apply {
            type = graphImpl.typeWith(typeArguments)

            val storedFields = fields.values.iterator()
            var index = 0

            // The graph constructor takes the parent before the creator inputs.
            if (extension != null) {
              arguments[index++] = irGetField(irGet(receiver), storedFields.next())
            }

            for (parameter in samFunction.regularParameters) {
              arguments[index++] = irGet(parameter)
            }

            for (field in storedFields) {
              arguments[index++] = irGetField(irGet(receiver), field)
            }
          }

        irExprBodySafe(irInitializedGraph(graphImpl, construction, samFunction.isSuspend))
      }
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
    val staticCreator = sourceGraph.staticGraphCreator()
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
    return if (options.generateClassesInIr) {
      getOrCreateGraphFactoryImplClassShell()
    } else {
      requireNestedClass(MetroIds.Names.Impl)
    }
  }
}
