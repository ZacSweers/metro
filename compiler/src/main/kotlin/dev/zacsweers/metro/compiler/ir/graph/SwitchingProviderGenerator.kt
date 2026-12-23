// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.copyTo
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.generateDefaultConstructorBody
import dev.zacsweers.metro.compiler.ir.graph.expressions.BindingExpressionGenerator
import dev.zacsweers.metro.compiler.ir.graph.expressions.GraphExpressionGenerator
import dev.zacsweers.metro.compiler.ir.irExprBodySafe
import dev.zacsweers.metro.compiler.ir.irGetProperty
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.irTemporaryVariable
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
 */
internal class SwitchingProviderGenerator(
  metroContext: IrMetroContext,
  private val graphOrShardClass: IrClass,
  private val switchingBindings: List<SwitchingBinding>,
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
        irCallConstructor(constructor.symbol, typeArguments).apply {
          type = irClass.typeWith(typeArguments)
          arguments[0] = irGet(graphReceiver)

          if (arguments.size == 2) {
            arguments[1] = irInt(switchingId)
          }
        }
      }
  }

  /** Generates the switching provider nested class for the configured provider flavor. */
  fun generate(): SwitchingProvider {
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
      if (isSuspend) {
        metroSymbols.metroSuspendProvider
      } else {
        metroSymbols.metroProvider
      }
    switchingClass.superTypes =
      listOf(irBuiltIns.anyType, providerType.typeWith(typeParam.defaultType))

    // Binding code and tracing helpers can read the owner even for a single binding.
    val graphProperty =
      switchingClass.addCapture(MetroIds.StringNames.GRAPH, graphOrShardClass.defaultType)
    val idProperty =
      if (switchingBindings.size == 1) {
        null
      } else {
        switchingClass.addCapture("id", irBuiltIns.intType)
      }
    val constructor = switchingClass.addProviderConstructor(graphProperty, idProperty)

    // Implement invoke(): T or suspend invoke(): T.
    switchingClass.addInvokeFunction(typeParam, graphProperty, idProperty)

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

    return SwitchingProvider(switchingClass, constructor)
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
    idProperty: IrProperty?,
  ) {
    val chunkSize = options.statementsPerInitFun

    if (switchingBindings.size <= chunkSize) {
      addMainInvokeFunction(
        bindings = switchingBindings,
        typeParam = typeParam,
        graphProperty = graphProperty,
        idProperty = idProperty,
      )
      return
    }

    // Even a one-binding chunk needs to reject unexpected IDs.
    checkNotNull(idProperty)
    val bindingGroups =
      switchingBindings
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

  /** Adds the main `invoke(): T` function when all bindings fit in one method. */
  private fun IrClass.addMainInvokeFunction(
    bindings: List<SwitchingBinding>,
    typeParam: IrTypeParameter,
    graphProperty: IrProperty,
    idProperty: IrProperty?,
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
              generateInvokeExpression(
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
              generateInvokeExpression(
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

  /** A provider can skip dispatch only when it has a single binding across all chunks. */
  context(scope: IrBuilderWithScope)
  private fun generateInvokeExpression(
    bindings: List<SwitchingBinding>,
    switchingProviderThisReceiver: IrValueParameter,
    graphProperty: IrProperty,
    idProperty: IrProperty?,
    typeParam: IrTypeParameter,
  ): IrExpression =
    with(scope) {
      return irBlock(resultType = typeParam.defaultType) {
        // A no-argument constructor can run without reading the graph. Keep a lone graph
        // read inside its branch so the other branches can still skip the field access.
        val reader = bindings.singleOrNull { (_, binding) ->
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
            typeParam.defaultType,
          )

        val expression =
          if (idProperty == null) {
            result(bindings.single())
          } else {
            // Hoist `this.id` so the JVM backend lowers dense comparisons to a tableswitch.
            // Repeated field reads produce a chain of `if_icmpne` instructions.
            val idLocal =
              irTemporaryVariable(
                value = irGetProperty(irGet(switchingProviderThisReceiver), idProperty),
                nameHint = "id",
              )
            +idLocal

            val branches = ArrayList<IrBranch>(bindings.size + 1)
            for (binding in bindings) {
              val condition = irEquals(irGet(idLocal), irInt(binding.id))
              branches += irBranch(condition, result(binding))
            }

            branches += irElseBranch(generateUnexpectedIdExpression(irGet(idLocal)))
            irWhen(typeParam.defaultType, branches)
          }

        if (graphLocal != null && graphLocal.isInitialized()) {
          +graphLocal.value
        }

        +expression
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
    switchingProviderContext: ReceiverScope.SwitchingProvider,
  ): IrExpression {
    // Use the expression generator to create the binding code
    // For SwitchingProvider, we always want INSTANCE access type since we're creating the
    // binding instance directly (the Provider wrapping is handled by the SwitchingProvider itself)
    //
    // Strip outer scalar wrapping from contextKey since the property stores Provider<T> but
    // we want to generate the T instance (the SwitchingProvider itself provides the Provider
    // wrapper)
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
