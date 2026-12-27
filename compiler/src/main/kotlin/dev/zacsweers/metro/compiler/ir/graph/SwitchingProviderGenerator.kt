// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.buildBlockBody
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.copyTo
import dev.zacsweers.metro.compiler.ir.createAndAddTemporaryVariable
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.generateDefaultConstructorBody
import dev.zacsweers.metro.compiler.ir.graph.expressions.BindingExpressionGenerator
import dev.zacsweers.metro.compiler.ir.graph.expressions.GraphExpressionGenerator
import dev.zacsweers.metro.compiler.ir.irGetProperty
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.irTemporaryVariable
import dev.zacsweers.metro.compiler.ir.setDispatchReceiver
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
import dev.zacsweers.metro.compiler.newName
import org.jetbrains.kotlin.backend.common.lower.irThrow
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.builders.IrBlockBodyBuilder
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.declarations.addConstructor
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.builders.declarations.addProperty
import org.jetbrains.kotlin.ir.builders.declarations.addTypeParameter
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.builders.irBranch
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irConcat
import org.jetbrains.kotlin.ir.builders.irElseBranch
import org.jetbrains.kotlin.ir.builders.irEquals
import org.jetbrains.kotlin.ir.builders.irExprBody
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irImplicitCast
import org.jetbrains.kotlin.ir.builders.irInt
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.builders.irWhen
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueDeclaration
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
 * statement, reducing class loading time by deferring binding creation until first access. A
 * provider with one binding creates it directly and stores only its graph or shard.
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
 *
 * Scoped bindings and assisted factories can share one dispatcher. Each cache passes its own ID to
 * `invoke(id)`. Other providers forward their ID from `invoke()` to the same switch. A dispatcher
 * used only by memoized providers has no ID field.
 */
internal class SwitchingProviderGenerator(
  metroContext: IrMetroContext,
  private val graphOrShardClass: IrClass,
  private val layout: SwitchingProviderLayout,
  private val isSuspend: Boolean,
  private val expressionGeneratorFactory: GraphExpressionGenerator.Factory,
  private val shardExprContext: ReceiverScope,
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

  /** A generated switching provider class. Its IDs are local to this shard and provider kind. */
  data class SwitchingProvider(
    private val irClass: IrClass,
    private val constructor: IrConstructor,
    val dispatcher: PropertyInitializer?,
    val dispatcherBinding: SwitchingBinding?,
  ) {
    /** A mixed switch stores one provider ID for `invoke()`. Caches supply their own IDs. */
    context(_: IrMetroContext)
    fun constructShared(
      builder: IrBuilderWithScope,
      graphReceiver: IrValueParameter,
    ): IrExpression =
      construct(
        builder,
        graphReceiver,
        dispatcherBinding?.binding?.providerValueType() ?: builder.context.irBuiltIns.anyNType,
        switchingId = dispatcherBinding?.id ?: -1,
      )

    /**
     * Supplies the graph type arguments before the provider's result type. Only classes that
     * implement the zero-argument `invoke()` need a result type parameter.
     */
    fun construct(
      builder: IrBuilderWithScope,
      graphReceiver: IrValueParameter,
      resultType: IrType,
      switchingId: Int,
    ): IrExpression =
      with(builder) {
        val graphType = graphReceiver.type as IrSimpleType
        val typeArguments = graphType.arguments.mapTo(mutableListOf()) { it.typeOrFail }
        if (typeArguments.size < irClass.typeParameters.size) {
          typeArguments += resultType
        }

        irCallConstructor(constructor.symbol, typeArguments).apply {
          type = irClass.typeWith(typeArguments)
          arguments[0] = irGet(graphReceiver)

          if (arguments.size == 2) {
            arguments[1] = irInt(switchingId)
          }
        }
      }
  }

  private val switchingBindings = layout.bindings

  /** The same switch can read a dispatcher from a constructor local or a field. */
  fun generate(dispatcher: PropertyInitializer?): SwitchingProvider {
    val shared = dispatcher != null
    val className =
      if (isSuspend) {
        "SwitchingSuspendProvider"
      } else {
        "SwitchingProvider"
      }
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
    val dispatcherOnly = shared && layout.dispatcherBinding == null
    val providerResultType =
      if (dispatcherOnly) {
        null
      } else {
        switchingClass.addProviderResultType()
      }

    switchingClass.createThisReceiverParameter()

    switchingClass.superTypes = buildList {
      add(irBuiltIns.anyType)

      if (providerResultType != null) {
        val providerType =
          if (isSuspend) {
            metroSymbols.metroSuspendProvider
          } else {
            metroSymbols.metroProvider
          }
        add(providerType.typeWith(providerResultType))
      }

      layout.dispatcherType?.let { add(it) }
    }

    // Binding code and tracing helpers can read the owner even for a single binding.
    val graphProperty =
      switchingClass.addCapture(MetroIds.StringNames.GRAPH, graphOrShardClass.defaultType)
    val idProperty =
      if (dispatcherOnly || switchingBindings.size == 1) {
        null
      } else {
        switchingClass.addCapture("id", irBuiltIns.intType)
      }
    val constructor = switchingClass.addProviderConstructor(graphProperty, idProperty)

    val resultType =
      if (shared) {
        irBuiltIns.anyNType
      } else {
        checkNotNull(providerResultType)
      }
    val dispatch = switchingClass.addInvokeFunction(resultType, graphProperty, idProperty, shared)

    if (shared && providerResultType != null) {
      switchingClass.addProviderInvoke(providerResultType, checkNotNull(idProperty), dispatch)
    }

    // The nested class owns its type parameters. Rebind the graph reference and invoke bodies.
    if (graphTypeParameters.isNotEmpty()) {
      val remapper =
        typeRemapperFor(
          graphTypeParameters.map { it.defaultType },
          graphOrShardClass,
          expressionGeneratorFactory.node.metroGraphOrFail,
        )
      switchingClass.remapTypes(remapper)
    }

    return SwitchingProvider(switchingClass, constructor, dispatcher, layout.dispatcherBinding)
  }

  /** The graph can already have a type parameter named T. */
  private fun IrClass.addProviderResultType(): IrType {
    val resultTypeName =
      if (typeParameters.isEmpty()) {
        "T"
      } else {
        val names = NameAllocator(mode = NameAllocator.Mode.COUNT)
        typeParameters.forEach { names.reserveName(it.name.asString()) }
        names.newName("T")
      }

    return addTypeParameter(resultTypeName, irBuiltIns.anyNType).defaultType
  }

  /** Captured constructor arguments are private to this provider. */
  private fun IrClass.addCapture(name: String, type: IrType): IrProperty {
    val property = addProperty {
      this.name = Name.identifier(name)
      visibility = DescriptorVisibilities.PRIVATE
    }

    return property.ensureInitialized(PropertyKind.FIELD, type)
  }

  /** Constructor parameters follow the same order as [SwitchingProvider.construct]. */
  private fun IrClass.addProviderConstructor(
    graphProperty: IrProperty,
    idProperty: IrProperty?,
  ): IrConstructor {
    val constructor = addConstructor { isPrimary = true }

    fun capture(property: IrProperty) {
      val field = checkNotNull(property.backingField)
      val parameter = constructor.addValueParameter(property.name, field.type)
      field.initializer = createIrBuilder(field.symbol).run { irExprBody(irGet(parameter)) }
    }

    capture(graphProperty)
    if (idProperty != null) {
      capture(idProperty)
    }

    // The instance initializer call runs the field initializers.
    constructor.body = constructor.generateDefaultConstructorBody()
    return constructor
  }

  /** A mixed group uses the same switch for providers with and without a cache. */
  private fun IrClass.addProviderInvoke(
    resultType: IrType,
    idProperty: IrProperty,
    dispatch: IrSimpleFunction,
  ) {
    addInvokeMethod(MetroIds.Names.invoke, resultType, idProperty, shared = false) { receiver, id ->
      val result =
        irInvoke(
          dispatchReceiver = irGet(receiver),
          callee = dispatch.symbol,
          args = listOf(irGet(checkNotNull(id))),
        )

      irReturn(irImplicitCast(result, resultType))
    }
  }

  /**
   * Adds `invoke(id)` for shared dispatchers or `invoke()` for ordinary providers.
   *
   * If there are more bindings than [MetroOptions.statementsPerInitFun], bindings are grouped by
   * their ID divided by that limit. The main function selects one private helper directly to avoid
   * both JVM method size limits and a linear chain of helper calls.
   */
  private fun IrClass.addInvokeFunction(
    resultType: IrType,
    graphProperty: IrProperty,
    idProperty: IrProperty?,
    shared: Boolean,
  ): IrSimpleFunction {
    val chunkSize = options.statementsPerInitFun

    val chunked = switchingBindings.size > chunkSize
    val unexpectedId = if (chunked) { addUnexpectedIdFunction() } else { null }

    fun addSwitch(name: Name, bindings: List<SwitchingBinding>): IrSimpleFunction =
      addInvokeMethod(name, resultType, idProperty, shared) { receiver, id ->
        generateInvokeExpression(bindings, receiver, graphProperty, id, resultType, unexpectedId)
      }

    if (!chunked) {
      return addSwitch(MetroIds.Names.invoke, switchingBindings)
    }

    val bindingGroups =
      switchingBindings
        .groupBy { it.id / chunkSize }
        .map { [selector, bindings] -> SwitchingBindingGroup(selector, bindings) }
        .sortedBy { it.selector }

    val invokeNameAllocator =
      NameAllocator(mode = NameAllocator.Mode.COUNT).apply {
        // Reserve the name of the invoke method we'll override.
        reserveName(MetroIds.StringNames.INVOKE)
      }
    val groupFunctions = ArrayList<Pair<Int, IrSimpleFunction>>(bindingGroups.size)

    for ((selector, bindings) in bindingGroups) {
      val name = invokeNameAllocator.newName(MetroIds.Names.invoke)
      groupFunctions += selector to addSwitch(name, bindings)
    }

    return addInvokeMethod(MetroIds.Names.invoke, resultType, idProperty, shared) { receiver, id ->
      generateRoutingWhenExpression(
        groupFunctions,
        chunkSize,
        receiver,
        checkNotNull(id),
        shared,
        unexpectedId,
      )
    }
  }

  /**
   * A shared dispatcher takes its ID from the caller. Its chunk helpers need the same argument
   * because a provider's stored ID can differ from the ID passed to `invoke(id)`.
   */
  private fun IrClass.addInvokeMethod(
    methodName: Name,
    resultType: IrType,
    idProperty: IrProperty?,
    shared: Boolean,
    buildResult: IrBlockBodyBuilder.(IrValueParameter, IrValueDeclaration?) -> IrExpression,
  ): IrSimpleFunction {
    val isOverride = methodName == MetroIds.Names.invoke
    val function = addFunction {
      name = methodName
      returnType = resultType
      isSuspend = this@SwitchingProviderGenerator.isSuspend

      if (!isOverride) {
        visibility = DescriptorVisibilities.PRIVATE
      }
    }

    // Pass the receiver type explicitly to avoid remapping the class's type parameters onto a
    // method that declares none.
    val receiver = thisReceiverOrFail.copyTo(function, type = defaultType)
    function.setDispatchReceiver(receiver)

    if (isOverride) {
      val invokeSymbol =
        when {
          shared && isSuspend -> metroSymbols.suspendSwitchingProviderInvoke
          shared -> metroSymbols.switchingProviderInvoke
          isSuspend -> metroSymbols.suspendProviderInvoke
          else -> metroSymbols.providerInvoke
        }
      function.overriddenSymbols = listOf(invokeSymbol)
    }

    val idParameter =
      if (shared) {
        function.addValueParameter("id", irBuiltIns.intType)
      } else {
        null
      }

    function.buildBlockBody {
      // Hoist `this.id` so the JVM backend lowers dense comparisons to a tableswitch.
      // Repeated field reads produce a chain of `if_icmpne` instructions.
      val id =
        if (idParameter == null && idProperty != null) {
          createAndAddTemporaryVariable(irGetProperty(irGet(receiver), idProperty), "id")
        } else {
          idParameter
        }

      // Returning from each case avoids a jump to a common return on the JVM.
      +buildResult(receiver, id)
    }

    return function
  }

  /** Generates a `when` expression that routes directly to one binding group. */
  private fun IrBlockBodyBuilder.generateRoutingWhenExpression(
    groupFunctions: List<Pair<Int, IrSimpleFunction>>,
    chunkSize: Int,
    switchingProviderThisReceiver: IrValueParameter,
    id: IrValueDeclaration,
    shared: Boolean,
    unexpectedId: IrSimpleFunction?,
  ): IrExpression {
    val selectorLocal =
      createAndAddTemporaryVariable(
        value =
          irInvoke(
            dispatchReceiver = irGet(id),
            callee = metroSymbols.intDiv,
            args = listOf(irInt(chunkSize)),
            typeHint = irBuiltIns.intType,
          ),
        nameHint = "selector",
      )

    val branches = ArrayList<IrBranch>(groupFunctions.size + 1)
    for ([selector, function] in groupFunctions) {
      val args =
        if (shared) {
          listOf(irGet(id))
        } else {
          emptyList()
        }

      val call =
        irInvoke(
          dispatchReceiver = irGet(switchingProviderThisReceiver),
          callee = function.symbol,
          args = args,
        )
      branches += irBranch(irEquals(irGet(selectorLocal), irInt(selector)), irReturn(call))
    }

    branches += irElseBranch(generateUnexpectedIdExpression(irGet(id), unexpectedId))
    return irWhen(irBuiltIns.unitType, branches)
  }

  /** A provider can skip dispatch only when it has a single binding across all chunks. */
  private fun IrBlockBodyBuilder.generateInvokeExpression(
    bindings: List<SwitchingBinding>,
    switchingProviderThisReceiver: IrValueParameter,
    graphProperty: IrProperty,
    id: IrValueDeclaration?,
    resultType: IrType,
    unexpectedId: IrSimpleFunction?,
  ): IrExpression {
    // A no-argument constructor can run without reading the graph. Keep a lone graph
    // read inside its branch so the other branches can still skip the field access.
    val reader = bindings.singleOrNull { (binding) ->
      binding !is IrBinding.ConstructorInjected || binding.dependencies.isNotEmpty()
    }
    val directRead = reader != null && reader.binding.dependencies.size <= 1
    val graphLocal =
      if (directRead) {
        null
      } else {
        irLazy {
          irTemporaryVariable(
            value = irGetProperty(irGet(switchingProviderThisReceiver), graphProperty),
            nameHint = MetroIds.StringNames.GRAPH,
          )
        }
      }
    val branchContext =
      ReceiverScope.SwitchingProvider(shardExprContext.shard, graphProperty, graphLocal)

    fun result(binding: SwitchingBinding): IrExpression =
      irImplicitCast(
        generateBindingExpression(binding, switchingProviderThisReceiver, branchContext),
        resultType,
      )

    // Even a one-binding chunk needs to reject unexpected IDs.
    val expression =
      if (id == null) {
        irReturn(result(bindings.single()))
      } else {
        val branches = ArrayList<IrBranch>(bindings.size + 1)
        for (binding in bindings) {
          val condition = irEquals(irGet(id), irInt(binding.id))
          branches += irBranch(condition, irReturn(result(binding)))
        }

        branches += irElseBranch(generateUnexpectedIdExpression(irGet(id), unexpectedId))
        irWhen(irBuiltIns.unitType, branches)
      }

    if (graphLocal != null && graphLocal.isInitialized()) {
      +graphLocal.value
    }

    return expression
  }

  /** The router and its chunks share one error path for the ID supplied by the caller. */
  private fun IrClass.addUnexpectedIdFunction(): IrSimpleFunction {
    val function =
      addFunction(
        "unexpectedId",
        // A Nothing return adds a KotlinNothingValueException stub at each JVM call site.
        irBuiltIns.throwableType,
        visibility = DescriptorVisibilities.PRIVATE,
        isStatic = true,
      )
    val id = function.addValueParameter("id", irBuiltIns.intType)
    function.buildBlockBody { +generateUnexpectedIdExpression(irGet(id), null) }
    return function
  }

  private fun IrBuilderWithScope.generateUnexpectedIdExpression(
    id: IrExpression,
    unexpectedId: IrSimpleFunction?,
  ): IrExpression {
    if (unexpectedId != null) {
      return irThrow(irInvoke(callee = unexpectedId.symbol, args = listOf(id)))
    }

    val className = if (isSuspend) { "SwitchingSuspendProvider" } else { "SwitchingProvider" }
    val errorString = irConcat()
    errorString.addArgument(irString("Unexpected $className id: "))
    errorString.addArgument(id)
    return irThrow(irInvoke(callee = metroSymbols.stdlibErrorFunction, args = listOf(errorString)))
  }

  /** Generates the expression to create the binding instance. */
  private fun IrBuilderWithScope.generateBindingExpression(
    switchingBinding: SwitchingBinding,
    switchingProviderThisReceiver: IrValueParameter,
    switchingProviderContext: ReceiverScope.SwitchingProvider,
  ): IrExpression {
    // The switching provider or its cache already supplies the Provider<T> wrapper.
    // Strip the outer scalar wrapper from the property's key so INSTANCE access creates T.
    val instanceContextKey = switchingBinding.contextKey.canonicalize()
    return expressionGeneratorFactory
      .create(
        thisReceiver = switchingProviderThisReceiver,
        receiverScope = switchingProviderContext,
      )
      .generateBindingCode(
        binding = switchingBinding.binding,
        contextualTypeKey = instanceContextKey,
        accessType = BindingExpressionGenerator.AccessType.INSTANCE,
        fieldInitKey = instanceContextKey.typeKey,
      )
  }
}
