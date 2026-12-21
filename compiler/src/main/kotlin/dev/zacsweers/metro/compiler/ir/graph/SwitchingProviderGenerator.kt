// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import androidx.collection.emptyIntObjectMap
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.copyTo
import dev.zacsweers.metro.compiler.ir.countValueReads
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.generateDefaultConstructorBody
import dev.zacsweers.metro.compiler.ir.graph.expressions.BindingExpressionGenerator
import dev.zacsweers.metro.compiler.ir.graph.expressions.GraphExpressionGenerator
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardExpressionContext
import dev.zacsweers.metro.compiler.ir.irExprBodySafe
import dev.zacsweers.metro.compiler.ir.irGetProperty
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irTemporaryVariable
import dev.zacsweers.metro.compiler.ir.replaceValueReads
import dev.zacsweers.metro.compiler.ir.setDispatchReceiver
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
import dev.zacsweers.metro.compiler.ir.withIrBuilder
import dev.zacsweers.metro.compiler.newName
import org.jetbrains.kotlin.backend.common.lower.irThrow
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.declarations.addConstructor
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.builders.declarations.addProperty
import org.jetbrains.kotlin.ir.builders.declarations.addTypeParameter
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irBranch
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irConcat
import org.jetbrains.kotlin.ir.builders.irElseBranch
import org.jetbrains.kotlin.ir.builders.irEquals
import org.jetbrains.kotlin.ir.builders.irExprBody
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irImplicitCast
import org.jetbrains.kotlin.ir.builders.irInt
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.builders.irWhen
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrTypeParameter
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrBranch
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.addArgument
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.copyTypeParametersFrom
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.remapTypes
import org.jetbrains.kotlin.name.Name

/**
 * Generates a SwitchingProvider or SwitchingSuspendProvider nested class for switching providers
 * mode.
 *
 * Each generated class consolidates provider instantiation into a single class with a switch
 * statement, reducing class loading time by deferring binding creation until first access.
 *
 * Example generated structure:
 * ```kotlin
 * private class SwitchingProvider<T>(
 *   private val graph: GraphImpl,
 *   private val id: Int
 * ) : Provider<T> {
 *   override fun invoke(): T = when (id) {
 *     0 -> ServiceA() as T
 *     1 -> ServiceB(graph.serviceAProvider()) as T
 *     else -> error("Unknown switching id")
 *   }
 * }
 * ```
 */
internal class SwitchingProviderGenerator(
  metroContext: IrMetroContext,
  private val graphOrShardClass: IrClass,
  private val switchingBindings: List<SwitchingBinding>,
  private val isSuspend: Boolean,
  private val expressionGeneratorFactory: GraphExpressionGenerator.Factory,
  private val shardExprContext: ShardExpressionContext?,
  private val classNameAllocator: NameAllocator,
) : IrMetroContext by metroContext {

  /**
   * Represents a binding that will be dispatched via the generated switching provider.
   *
   * @param id The unique ID for this binding within the switch statement
   * @param binding The binding to create
   * @param contextKey The contextual type key for accessing dependencies
   */
  data class SwitchingBinding(
    val id: Int,
    val binding: IrBinding,
    val contextKey: IrContextualTypeKey,
  )

  /**
   * Groups switching bindings that route through the same helper function.
   *
   * @param selector The quotient produced by dividing each binding ID by the chunk size
   * @param bindings The bindings dispatched by the helper selected by [selector]
   */
  private data class SwitchingBindingGroup(
    val selector: Int,
    val bindings: List<SwitchingBinding>,
  )

  /**
   * A generated switching provider class.
   *
   * @param localIds Maps each binding's graph-wide switching ID to the dense ID this class switches
   *   on. Dense IDs keep each `when` compact when a shard only holds some of the graph's bindings.
   */
  data class SwitchingProvider(
    private val irClass: IrClass,
    private val constructor: IrConstructor,
    private val localIds: Map<Int, Int>,
  ) {
    /** Supplies the graph type arguments before the provider's result type. */
    fun construct(
      builder: IrBuilderWithScope,
      graphReceiver: IrValueParameter,
      resultType: IrType,
      switchingId: Int,
    ): IrExpression =
      with(builder) {
        val graphType = graphReceiver.type as IrSimpleType
        val typeArguments = graphType.arguments.map { it.typeOrFail } + resultType
        val localId = localIds[switchingId] ?: error("No switching provider ID for $switchingId")
        irCallConstructor(constructor.symbol, typeArguments).apply {
          type = irClass.typeWith(typeArguments)
          arguments[0] = irGet(graphReceiver)
          arguments[1] = irInt(localId)
        }
      }
  }

  /** The bindings this class dispatches, renumbered from zero in graph-wide ID order. */
  private val localBindings =
    switchingBindings.sortedBy { it.id }.mapIndexed { index, binding -> binding.copy(id = index) }

  /** Generates the switching provider nested class for the configured provider flavor. */
  fun generate(): SwitchingProvider? {
    if (switchingBindings.isEmpty()) {
      return null
    }

    val className = if (isSuspend) "SwitchingSuspendProvider" else "SwitchingProvider"
    val switchingClass =
      irFactory
        .buildClass {
          name = classNameAllocator.newName(className).asName()
          visibility = DescriptorVisibilities.PRIVATE
        }
        .apply {
          graphOrShardClass.addChild(this)
        }
    val graphTypeParameters = switchingClass.copyTypeParametersFrom(graphOrShardClass)
    val resultTypeName =
      if (graphTypeParameters.isEmpty()) {
        "T"
      } else {
        val names = NameAllocator(mode = NameAllocator.Mode.COUNT)
        graphTypeParameters.forEach { names.reserveName(it.name.asString()) }
        names.newName("T")
      }

    val typeParam = switchingClass.addTypeParameter(resultTypeName, irBuiltIns.anyNType)
    switchingClass.createThisReceiverParameter()

    // Implement Provider<T> or SuspendProvider<T>.
    val providerType =
      if (isSuspend) metroSymbols.metroSuspendProvider else metroSymbols.metroProvider
    switchingClass.superTypes =
      listOf(irBuiltIns.anyType, providerType.typeWith(typeParam.defaultType))

    // Add constructor with (graph, id) params and backing fields
    val (constructor, graphProperty, idProperty) = switchingClass.addConstructorAndFields()

    // Implement invoke(): T or suspend invoke(): T.
    switchingClass.addInvokeFunction(typeParam, graphProperty, idProperty)

    // The nested class owns its type parameters. Rebind the graph reference and invoke bodies.
    if (graphTypeParameters.isNotEmpty()) {
      val remapper = typeRemapperFor(graphTypeParameters.map { it.defaultType }, graphOrShardClass)
      switchingClass.remapTypes(remapper)
    }

    val localIds =
      switchingBindings
        .sortedBy { it.id }
        .withIndex()
        .associate { (index, binding) -> binding.id to index }
    return SwitchingProvider(switchingClass, constructor, localIds)
  }

  /**
   * Adds the constructor and backing field properties for graph reference and ID.
   *
   * @return Triple of (constructor, graphProperty, idProperty)
   */
  private fun IrClass.addConstructorAndFields(): Triple<IrConstructor, IrProperty, IrProperty> {
    val graphProperty = addProperty {
      name = Name.identifier(MetroIds.StringNames.GRAPH)
      visibility = DescriptorVisibilities.PRIVATE
    }
      .apply {
        with(compatContext) { addBackingFieldCompat { type = graphOrShardClass.defaultType } }
      }

    val idProperty = addProperty {
      name = Name.identifier("id")
      visibility = DescriptorVisibilities.PRIVATE
    }
      .apply { with(compatContext) { addBackingFieldCompat { type = irBuiltIns.intType } } }

    // Add constructor
    val constructor = addConstructor {
      isPrimary = true
    }
      .apply {
        val graphParam = addValueParameter {
          name = Name.identifier(MetroIds.StringNames.GRAPH)
          type = graphOrShardClass.defaultType
        }
        val idParam = addValueParameter {
          name = Name.identifier("id")
          type = irBuiltIns.intType
        }

        graphProperty.backingField!!.apply {
          initializer = createIrBuilder(symbol).run { irExprBody(irGet(graphParam)) }
        }
        idProperty.backingField!!.apply {
          initializer = createIrBuilder(symbol).run { irExprBody(irGet(idParam)) }
        }

        // The instance initializer call runs both field initializers.
        body = generateDefaultConstructorBody()
      }

    return Triple(constructor, graphProperty, idProperty)
  }

  /**
   * Adds the `invoke(): T` function that implements Provider<T> or SuspendProvider<T>.
   *
   * If there are more bindings than [MetroOptions.statementsPerInitFun], bindings are grouped by
   * their ID divided by that limit. The main function selects one private helper directly to avoid
   * both JVM method size limits and a linear chain of helper calls.
   */
  private fun IrClass.addInvokeFunction(
    typeParam: IrTypeParameter,
    graphProperty: IrProperty,
    idProperty: IrProperty,
  ) {
    val chunkSize = options.statementsPerInitFun

    if (localBindings.size <= chunkSize) {
      addMainInvokeFunction(
        bindings = localBindings,
        typeParam = typeParam,
        graphProperty = graphProperty,
        idProperty = idProperty,
      )
      return
    }

    val bindingGroups =
      localBindings
        .groupBy { it.id / chunkSize }
        .map { (selector, bindings) -> SwitchingBindingGroup(selector, bindings) }
        .sortedBy { it.selector }

    val invokeNameAllocator =
      NameAllocator(mode = NameAllocator.Mode.COUNT).apply {
        // reserve the initial invoke() function name that we'll override
        reserveName(MetroIds.StringNames.INVOKE)
      }
    val groupFunctions = ArrayList<Pair<Int, IrSimpleFunction>>(bindingGroups.size)

    for ((selector, bindings) in bindingGroups) {
      val groupFunction =
        addInvokeChunkFunction(
          bindings = bindings,
          typeParam = typeParam,
          graphProperty = graphProperty,
          idProperty = idProperty,
          nameAllocator = invokeNameAllocator,
        )
      groupFunctions += selector to groupFunction
    }

    addRoutingInvokeFunction(
      groupFunctions = groupFunctions,
      chunkSize = chunkSize,
      typeParam = typeParam,
      idProperty = idProperty,
    )
  }

  /** Adds the main `invoke(): T` function when all bindings fit in one switch. */
  private fun IrClass.addMainInvokeFunction(
    bindings: List<SwitchingBinding>,
    typeParam: IrTypeParameter,
    graphProperty: IrProperty,
    idProperty: IrProperty,
  ) {
    addFunction {
      name = MetroIds.Names.invoke
      returnType = typeParam.defaultType
      isSuspend = this@SwitchingProviderGenerator.isSuspend
    }
      .apply {
        // Pass explicit type to avoid type parameter remapping (class has T, function has none)
        val localDispatchReceiver =
          this@addMainInvokeFunction.thisReceiverOrFail.copyTo(
            this,
            type = this@addMainInvokeFunction.defaultType,
          )
        setDispatchReceiver(localDispatchReceiver)
        val invokeSymbol =
          if (this@SwitchingProviderGenerator.isSuspend) {
            metroSymbols.suspendProviderInvoke
          } else {
            metroSymbols.providerInvoke
          }
        overriddenSymbols = listOf(invokeSymbol)

        body =
          withIrBuilder(symbol) {
            irExprBodySafe(
              generateBindingWhenExpression(
                bindings = bindings,
                switchingProviderThisReceiver = localDispatchReceiver,
                graphProperty = graphProperty,
                idProperty = idProperty,
                typeParam = typeParam,
              ),
            )
          }
      }
  }

  /** Adds the main `invoke(): T` function that routes directly to one binding group. */
  private fun IrClass.addRoutingInvokeFunction(
    groupFunctions: List<Pair<Int, IrSimpleFunction>>,
    chunkSize: Int,
    typeParam: IrTypeParameter,
    idProperty: IrProperty,
  ) {
    addFunction {
      name = MetroIds.Names.invoke
      returnType = typeParam.defaultType
      isSuspend = this@SwitchingProviderGenerator.isSuspend
    }
      .apply {
        val localDispatchReceiver =
          this@addRoutingInvokeFunction.thisReceiverOrFail.copyTo(
            this,
            type = this@addRoutingInvokeFunction.defaultType,
          )
        setDispatchReceiver(localDispatchReceiver)
        val invokeSymbol =
          if (this@SwitchingProviderGenerator.isSuspend) {
            metroSymbols.suspendProviderInvoke
          } else {
            metroSymbols.providerInvoke
          }
        overriddenSymbols = listOf(invokeSymbol)

        body =
          withIrBuilder(symbol) {
            irExprBodySafe(
              generateRoutingWhenExpression(
                groupFunctions = groupFunctions,
                chunkSize = chunkSize,
                switchingProviderThisReceiver = localDispatchReceiver,
                idProperty = idProperty,
                typeParam = typeParam,
              ),
            )
          }
      }
  }

  /** Adds a private helper function for one binding group. */
  private fun IrClass.addInvokeChunkFunction(
    bindings: List<SwitchingBinding>,
    typeParam: IrTypeParameter,
    graphProperty: IrProperty,
    idProperty: IrProperty,
    nameAllocator: NameAllocator,
  ): IrSimpleFunction {
    return addFunction {
      name = nameAllocator.newName(MetroIds.Names.invoke)
      returnType = typeParam.defaultType
      visibility = DescriptorVisibilities.PRIVATE
      isSuspend = this@SwitchingProviderGenerator.isSuspend
    }
      .apply {
        val localDispatchReceiver =
          this@addInvokeChunkFunction.thisReceiverOrFail.copyTo(
            this,
            type = this@addInvokeChunkFunction.defaultType,
          )
        setDispatchReceiver(localDispatchReceiver)

        body =
          withIrBuilder(symbol) {
            irExprBodySafe(
              generateBindingWhenExpression(
                bindings = bindings,
                switchingProviderThisReceiver = localDispatchReceiver,
                graphProperty = graphProperty,
                idProperty = idProperty,
                typeParam = typeParam,
              ),
            )
          }
      }
  }

  /** Generates a `when` expression that routes directly to one binding group. */
  context(scope: IrBuilderWithScope)
  private fun generateRoutingWhenExpression(
    groupFunctions: List<Pair<Int, IrSimpleFunction>>,
    chunkSize: Int,
    switchingProviderThisReceiver: IrValueParameter,
    idProperty: IrProperty,
    typeParam: IrTypeParameter,
  ): IrExpression =
    with(scope) {
      return irBlock(resultType = typeParam.defaultType) {
        val idLocal =
          irTemporaryVariable(
            value = irGetProperty(irGet(switchingProviderThisReceiver), idProperty),
            nameHint = "id",
          )
        +idLocal

        val selectorLocal =
          irTemporaryVariable(
            value =
              irInvoke(
                dispatchReceiver = irGet(idLocal),
                callee = metroSymbols.intDiv,
                args = listOf(irInt(chunkSize)),
                typeHint = irBuiltIns.intType,
              ),
            nameHint = "selector",
          )
        +selectorLocal

        val branches = ArrayList<IrBranch>(groupFunctions.size + 1)
        branches += groupFunctions.map { (selector, function) ->
          irBranch(
            condition = irEquals(irGet(selectorLocal), irInt(selector)),
            result =
              irInvoke(
                dispatchReceiver = irGet(switchingProviderThisReceiver),
                callee = function.symbol,
              ),
          )
        }
        branches +=
          irElseBranch(
            generateUnexpectedIdExpression(irGet(idLocal)),
          )

        +irWhen(typeParam.defaultType, branches)
      }
    }

  /** Generates a `when` expression for the supplied bindings. */
  context(scope: IrBuilderWithScope)
  private fun generateBindingWhenExpression(
    bindings: List<SwitchingBinding>,
    switchingProviderThisReceiver: IrValueParameter,
    graphProperty: IrProperty,
    idProperty: IrProperty,
    typeParam: IrTypeParameter,
  ): IrExpression =
    with(scope) {
      // Create a ShardExpressionContext for SwitchingProvider that ensures all property access
      // goes through the graph property
      val switchingProviderContext =
        ShardExpressionContext(
          graphProperty = graphProperty,
          shardThisReceiver = switchingProviderThisReceiver,
          currentShardIndex = ShardExpressionContext.SWITCHING_PROVIDER_SHARD_INDEX,
          // Inherit shard fields from the parent context if we're in a shard
          shardFields = shardExprContext?.shardFields ?: emptyIntObjectMap(),
          ancestorGraphProperties = shardExprContext?.ancestorGraphProperties ?: emptyMap(),
          // For SwitchingProvider inside a shard, include the shard's graph property for
          // cross-shard access (this.graph.shardGraphProperty.shardField.property)
          shardGraphProperty = shardExprContext?.graphProperty,
          // Track which shard we're inside for same-shard optimization
          parentShardIndex = shardExprContext?.currentShardIndex,
        )

      // Hoist `this.id` into a local so the JVM backend recognises the dense int-equals branches
      // and lowers them to `tableswitch` instead of a chain of `if_icmpne` re-fetches.
      return irBlock(resultType = typeParam.defaultType) {
        val idLocal =
          irTemporaryVariable(
            value = irGetProperty(irGet(switchingProviderThisReceiver), idProperty),
            nameHint = "id",
          )
        +idLocal

        // Read `this.graph` once for all branches when several of them use it.
        val graphLocal =
          irTemporaryVariable(
            value = irGetProperty(irGet(switchingProviderThisReceiver), graphProperty),
            nameHint = MetroIds.StringNames.GRAPH,
          )
        val branchContext = switchingProviderContext.withGraphValue(graphLocal)

        val branches = ArrayList<IrBranch>(bindings.size + 1)

        branches += bindings.map { switchingBinding ->
          val condition = irEquals(irGet(idLocal), irInt(switchingBinding.id))
          val result =
            irImplicitCast(
              generateBindingExpression(
                switchingBinding,
                switchingProviderThisReceiver,
                branchContext,
              ),
              typeParam.defaultType,
            )
          irBranch(condition, result)
        }

        branches +=
          irElseBranch(
            generateUnexpectedIdExpression(irGet(idLocal)),
          )

        val switch = irWhen(typeParam.defaultType, branches)
        when (switch.countValueReads(graphLocal)) {
          0 -> {}
          // A local costs more than a single field read.
          1 -> {
            switch.replaceValueReads(graphLocal) {
              irGetProperty(irGet(switchingProviderThisReceiver), graphProperty)
            }
          }
          else -> +graphLocal
        }
        +switch
      }
    }

  private fun IrBuilderWithScope.generateUnexpectedIdExpression(id: IrExpression): IrExpression {
    val className = if (isSuspend) "SwitchingSuspendProvider" else "SwitchingProvider"
    val errorString = irConcat()
    errorString.addArgument(irString("Unexpected $className id: "))
    errorString.addArgument(id)
    return irThrow(irInvoke(callee = metroSymbols.stdlibErrorFunction, args = listOf(errorString)))
  }

  /** Generates the expression to create the binding instance. */
  private fun IrBuilderWithScope.generateBindingExpression(
    switchingBinding: SwitchingBinding,
    switchingProviderThisReceiver: IrValueParameter,
    switchingProviderContext: ShardExpressionContext,
  ): IrExpression {
    // Use the expression generator to create the binding code
    // For SwitchingProvider, we always want INSTANCE access type since we're creating the
    // binding instance directly (the Provider wrapping is handled by the SwitchingProvider itself)
    //
    // We pass the SwitchingProvider's dispatch receiver and a ShardExpressionContext configured
    // with isSwitchingProvider=true so that all property access goes through this.graph
    //
    // Strip outer scalar wrapping from contextKey since the property stores Provider<T> but
    // we want to generate the T instance (the SwitchingProvider itself provides the Provider
    // wrapper)
    val instanceContextKey = switchingBinding.contextKey.canonicalize()
    return expressionGeneratorFactory
      .create(thisReceiver = switchingProviderThisReceiver, shardContext = switchingProviderContext)
      .generateBindingCode(
        binding = switchingBinding.binding,
        contextualTypeKey = instanceContextKey,
        accessType = BindingExpressionGenerator.AccessType.INSTANCE,
        fieldInitKey = instanceContextKey.typeKey,
      )
  }
}
