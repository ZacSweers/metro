// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.expressions

import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.asContextualTypeKey
import dev.zacsweers.metro.compiler.ir.buildBlockBody
import dev.zacsweers.metro.compiler.ir.createAndAddTemporaryVariable
import dev.zacsweers.metro.compiler.ir.extensionReceiverParameterCompat
import dev.zacsweers.metro.compiler.ir.graph.IrBinding
import dev.zacsweers.metro.compiler.ir.graph.IrBindingGraph
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardExpressionContext
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irLambda
import dev.zacsweers.metro.compiler.ir.irTemporaryVariable
import dev.zacsweers.metro.compiler.ir.isImplicitClassKeySentinel
import dev.zacsweers.metro.compiler.ir.parameters.wrapInProvider
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.requireSimpleType
import dev.zacsweers.metro.compiler.ir.setDispatchReceiver
import dev.zacsweers.metro.compiler.ir.shouldUnwrapMapKeyValues
import dev.zacsweers.metro.compiler.ir.stripIfLazy
import dev.zacsweers.metro.compiler.ir.stripSuspendProvider
import dev.zacsweers.metro.compiler.ir.toIrType
import dev.zacsweers.metro.compiler.ir.typeAsProviderArgument
import dev.zacsweers.metro.compiler.ir.wrapInProvider
import dev.zacsweers.metro.compiler.ir.wrapInSuspendProvider
import dev.zacsweers.metro.compiler.letIf
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.symbols.FrameworkSymbols
import dev.zacsweers.metro.compiler.symbols.Symbols
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.IrStatementsBuilder
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irInt
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.parent
import org.jetbrains.kotlin.ir.declarations.IrValueDeclaration
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.impl.IrClassReferenceImpl
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.types.makeNullable
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.types.typeWithArguments
import org.jetbrains.kotlin.ir.util.copyTo
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.platform.isJs
import org.jetbrains.kotlin.platform.jvm.isJvm

internal class MultibindingExpressionGenerator(
  private val parentGenerator: GraphExpressionGenerator,
  private val factory: GraphExpressionGenerator.Factory,
  private val shardContext: ShardExpressionContext?,
) :
  BindingExpressionGenerator<IrBinding.Multibinding>(
    parentGenerator,
    parentGenerator,
    parentGenerator.expressionDecorator,
  ) {
  override val thisReceiver: IrValueParameter
    get() = parentGenerator.thisReceiver

  override val bindingGraph: IrBindingGraph
    get() = parentGenerator.bindingGraph

  context(scope: IrBuilderWithScope)
  override fun generateTracerBindingCode(): IrExpression {
    return parentGenerator.generateTracerBindingCode()
  }

  context(scope: IrBuilderWithScope)
  override fun generateBindingCode(
    binding: IrBinding.Multibinding,
    contextualTypeKey: IrContextualTypeKey,
    accessType: AccessType,
    fieldInitKey: IrTypeKey?,
  ): IrExpression {
    if (contextualTypeKey.isWrappedInSuspendProvider) {
      // There is no native suspend aggregate form. Build the Provider form and adapt it via
      // the SyncSuspendProvider adapter. Suspend elements inside the
      // aggregate are validated/rejected separately.
      val providerKey = contextualTypeKey.stripSuspendProvider().wrapInProvider()
      return generateBindingCode(binding, providerKey, AccessType.PROVIDER, fieldInitKey)
        .toTargetType(actual = AccessType.PROVIDER, contextualTypeKey = contextualTypeKey)
    }
    // need to change this to a Metro Provider for our generation
    val transformedContextKey =
      contextualTypeKey.letIf(contextualTypeKey.requiresProviderInstance) {
        contextualTypeKey.stripIfLazy().wrapInProvider()
      }
    if (accessType == AccessType.INSTANCE && expressionDecorator.decoratesExpressions) {
      // Runtime tracing decorates provider expressions with TracedProvider. Use that route for
      // direct multibinding access too, so aggregate and element spans are traced by providers
      // instead of nesting trace lambdas around generated buildSet/buildMap lambdas.
      val providerContextKey = transformedContextKey.wrapInProvider()
      val providerExpression =
        generateBindingCode(
          binding,
          providerContextKey,
          accessType = AccessType.PROVIDER,
          fieldInitKey = fieldInitKey,
        )
      return providerExpression.unwrapProvider(contextualTypeKey.typeKey.type)
    }
    return if (binding.isSet) {
      generateSetMultibindingExpression(binding, accessType, transformedContextKey, fieldInitKey)
    } else {
      // It's a map
      generateMapMultibindingExpression(binding, transformedContextKey, accessType, fieldInitKey)
    }
  }

  private fun shouldChunk(count: Int): Boolean {
    val size = options.multibindingChunkSize
    return size >= 2 && count > size
  }

  /** Each helper needs its own receiver and any graph reference held in a caller local. */
  private fun IrStatementsBuilder<*>.emitContributions(
    builder: IrValueDeclaration,
    contributions: List<IrBinding>,
    chunked: Boolean = shouldChunk(contributions.size),
    emit: IrStatementsBuilder<*>.(GraphExpressionGenerator, IrValueDeclaration, IrBinding) -> Unit,
  ) {
    if (!chunked) {
      for (binding in contributions) {
        emit(parentGenerator, builder, binding)
      }

      return
    }

    val owner = thisReceiver.type.classOrFail.owner
    val names = factory.functionNamesFor(owner)
    val graphValue = shardContext?.graphValue

    for (chunk in contributions.chunked(options.multibindingChunkSize)) {
      val helper =
        owner.addFunction(
          names.newName("addMultibindingChunk"),
          irBuiltIns.unitType,
          visibility = DescriptorVisibilities.PRIVATE,
        )
      val receiver = thisReceiver.copyTo(helper, type = thisReceiver.type)
      helper.setDispatchReceiver(receiver)
      val target = helper.addValueParameter("builder", builder.type)
      val context =
        if (graphValue != null) {
          shardContext.withGraphValue(helper.addValueParameter("graph", graphValue.type))
        } else {
          shardContext
        }

      helper.buildBlockBody {
        val generator = factory.create(receiver, context)
        for (binding in chunk) {
          emit(generator, target, binding)
        }
      }

      +irInvoke(
        dispatchReceiver = irGet(thisReceiver),
        callee = helper.symbol,
        args = listOfNotNull(irGet(builder), graphValue?.let { irGet(it) }),
      )
    }
  }

  context(scope: IrBuilderWithScope)
  private fun generateSetMultibindingExpression(
    binding: IrBinding.Multibinding,
    accessType: AccessType,
    contextualTypeKey: IrContextualTypeKey,
    fieldInitKey: IrTypeKey?,
  ): IrExpression {
    val elementType = (binding.typeKey.type as IrSimpleType).arguments.single().typeOrFail
    val (collectionProviders, individualProviders) =
      binding.dependencies
        .map { bindingGraph.requireBinding(it.typeKey) }
        .partition { it.typeKey.multibindingKeyData?.isElementsIntoSet ?: false }

    val actualAccessType: AccessType
    val instance =
      if (accessType == AccessType.PROVIDER) {
        actualAccessType = AccessType.PROVIDER
        generateSetFactoryExpression(
          elementType,
          collectionProviders,
          individualProviders,
          fieldInitKey,
        )
      } else {
        actualAccessType = AccessType.INSTANCE
        generateSetBuilderExpression(
          binding,
          elementType,
          collectionProviders,
          individualProviders,
          fieldInitKey,
        )
      }
    val maybeTracedInstance =
      if (actualAccessType == AccessType.INSTANCE) {
        // Direct multibinding getters do not flow through the normal direct-construction branches
        // in GraphExpressionGenerator, so trace the aggregate Set getter here.
        maybeTraceDirectExpression(instance, contextualTypeKey, binding.diagnosticTypeName)
      } else {
        instance
      }
    return maybeTracedInstance.toTargetType(
      actual = actualAccessType,
      contextualTypeKey = contextualTypeKey,
      bindingKind = binding.diagnosticTypeName,
    )
  }

  context(scope: IrBuilderWithScope)
  private fun generateSetBuilderExpression(
    binding: IrBinding.Multibinding,
    elementType: IrType,
    collectionProviders: List<IrBinding>,
    individualProviders: List<IrBinding>,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    with(scope) {
      when (val individualProvidersSize = individualProviders.size) {
        0 if (collectionProviders.isEmpty()) -> {
          // emptySet()
          val callee = metroSymbols.emptySet
          irInvoke(callee = callee, typeHint = binding.typeKey.type, typeArgs = listOf(elementType))
        }

        1 if (collectionProviders.isEmpty() && platform.isJvm()) -> {
          // Use the JVM singleton, which rejects mutation.
          val callee = metroSymbols.setOfSingleton
          val provider = individualProviders.single()
          irInvoke(
            callee = callee,
            typeHint = binding.typeKey.type,
            typeArgs = listOf(elementType),
            args = listOf(parentGenerator.generateSetElement(provider, fieldInitKey)),
          )
        }

        else -> {
          // buildSet(<size>) { ... }
          irBlock {
            val callee = metroSymbols.buildSetWithCapacity
            // Evaluate collections once before sizing the set or evaluating individual elements.
            val collectionType = irBuiltIns.collectionClass.typeWith(elementType)
            val locals = mutableListOf<IrVariable>()
            val collections =
              if (shouldChunk(collectionProviders.size)) {
                createAndAddTemporaryVariable(
                  buildCollectionList(collectionProviders, collectionType, fieldInitKey),
                  nameHint = "collections",
                )
              } else {
                for (provider in collectionProviders) {
                  val value = parentGenerator.generateSetElement(provider, fieldInitKey)
                  +irTemporaryVariable(value).also(locals::add)
                }

                null
              }

            val capacity =
              if (collections != null) {
                collectionCapacity(collections, collectionType, individualProvidersSize)
              } else {
                var size: IrExpression = irInt(individualProvidersSize)
                for ((index, local) in locals.withIndex()) {
                  val previous =
                    if (index == 0 && individualProvidersSize == 0) {
                      null
                    } else {
                      size
                    }
                  size = addCollectionSize(previous, local)
                }

                size
              }

            val lambda =
              irLambda(
                parent = parent,
                receiverParameter = irBuiltIns.mutableSetClass.typeWith(elementType),
                valueParameters = emptyList(),
                returnType = irBuiltIns.unitType,
                suspend = false,
              ) { function ->
                // This is the mutable set receiver
                val functionReceiver = function.extensionReceiverParameterCompat!!
                emitContributions(
                  functionReceiver,
                  individualProviders,
                  chunked = shouldChunk(individualProvidersSize + collectionProviders.size),
                ) { generator, target, binding ->
                  +irInvoke(
                    dispatchReceiver = irGet(target),
                    callee = metroSymbols.mutableSetAdd.symbol,
                    args = listOf(generator.generateSetElement(binding, fieldInitKey)),
                  )
                }

                if (collections != null) {
                  +addCollections(functionReceiver, collections, collectionType)
                } else {
                  for (local in locals) {
                    +addCollection(functionReceiver, local)
                  }
                }
              }

            +irInvoke(
              callee = callee,
              typeHint = binding.typeKey.type,
              typeArgs = listOf(elementType),
              args = listOf(capacity, lambda),
            )
          }
        }
      }
    }

  context(scope: IrBuilderWithScope)
  private fun GraphExpressionGenerator.generateSetElement(
    binding: IrBinding,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    generateMultibindingArgument(
      binding,
      binding.contextualTypeKey,
      fieldInitKey,
      AccessType.INSTANCE,
    )

  /** Keep the capacity calculation and addAll loop bounded for large groups of @ElementsIntoSet. */
  private fun IrBuilderWithScope.buildCollectionList(
    providers: List<IrBinding>,
    collectionType: IrType,
    fieldInitKey: IrTypeKey?,
  ): IrExpression {
    val populate =
      irLambda(
        parent = parent,
        receiverParameter = irBuiltIns.mutableListClass.typeWith(collectionType),
        valueParameters = emptyList(),
        returnType = irBuiltIns.unitType,
      ) { function ->
        emitContributions(function.extensionReceiverParameterCompat!!, providers) {
          generator,
          target,
          provider ->
          +irInvoke(
            dispatchReceiver = irGet(target),
            callee = metroSymbols.mutableListAdd,
            args = listOf(generator.generateSetElement(provider, fieldInitKey)),
          )
        }
      }

    return irInvoke(
      callee = metroSymbols.buildListWithCapacity,
      typeHint = irBuiltIns.listClass.typeWith(collectionType),
      typeArgs = listOf(collectionType),
      args = listOf(irInt(providers.size), populate),
    )
  }

  private fun IrBuilderWithScope.addCollectionSize(
    previous: IrExpression?,
    collection: IrValueDeclaration,
  ): IrExpression {
    val size = irInvoke(dispatchReceiver = irGet(collection), callee = metroSymbols.collectionSize)
    if (previous == null) {
      return size
    }

    return irInvoke(
      dispatchReceiver = previous,
      callee = metroSymbols.intPlus,
      args = listOf(size),
      typeHint = irBuiltIns.intType,
    )
  }

  private fun IrBuilderWithScope.collectionCapacity(
    collections: IrVariable,
    collectionType: IrType,
    individualCount: Int,
  ): IrExpression {
    val sum =
      irLambda(
        parent = parent,
        receiverParameter = null,
        valueParameters = listOf(irBuiltIns.intType, collectionType),
        returnType = irBuiltIns.intType,
      ) { function ->
        val (size, collection) = function.regularParameters
        +irReturn(addCollectionSize(irGet(size), collection))
      }

    return irInvoke(
      extensionReceiver = irGet(collections),
      callee = metroSymbols.iterableFold,
      typeHint = irBuiltIns.intType,
      typeArgs = listOf(collectionType, irBuiltIns.intType),
      args = listOf(irInt(individualCount), sum),
    )
  }

  private fun IrBuilderWithScope.addCollection(
    set: IrValueParameter,
    collection: IrValueDeclaration,
  ): IrExpression =
    irInvoke(
      dispatchReceiver = irGet(set),
      callee = metroSymbols.mutableSetAddAll.symbol,
      args = listOf(irGet(collection)),
    )

  private fun IrBuilderWithScope.addCollections(
    set: IrValueParameter,
    collections: IrVariable,
    collectionType: IrType,
  ): IrExpression {
    val addAll =
      irLambda(
        parent = parent,
        receiverParameter = null,
        valueParameters = listOf(collectionType),
        returnType = irBuiltIns.unitType,
      ) { function ->
        +addCollection(set, function.regularParameters.single())
      }

    return irInvoke(
      extensionReceiver = irGet(collections),
      callee = metroSymbols.iterableForEach,
      typeArgs = listOf(collectionType),
      args = listOf(addAll),
    )
  }

  private fun generateMapKeyLiteral(binding: IrBinding): IrExpression {
    val mapKey =
      binding.typeKey.multibindingKeyData?.mapKey?.ir
        ?: reportCompilerBug("Unsupported multibinding source: $binding")
    val unwrapValue = shouldUnwrapMapKeyValues(mapKey)
    val expression =
      if (!unwrapValue) {
        mapKey
      } else if (isImplicitClassKeySentinel(mapKey)) {
        // Implicit class key - generate a class reference for the binding's class. The graph
        // resolves it, since an inherited entry's class comes from its owner's declaration.
        val implicitClassType = bindingGraph.implicitClassKeyType(binding)
        createKClassReference(implicitClassType)
      } else {
        // We can just copy the expression!
        mapKey.arguments[0]!!.deepCopyWithSymbols()
      }

    return expression
  }

  private fun createKClassReference(type: IrType): IrExpression {
    val kClassType = irBuiltIns.kClassClass.typeWith(type)
    return IrClassReferenceImpl(
      startOffset = UNDEFINED_OFFSET,
      endOffset = UNDEFINED_OFFSET,
      type = kClassType,
      symbol = type.classOrFail,
      classType = type,
    )
  }

  context(scope: IrBuilderWithScope)
  private fun generateMapBuilderExpression(
    sourceBindings: List<IrBinding>,
    keyType: IrType,
    valueType: IrType,
    canonicalValueContextKey: IrContextualTypeKey,
    valueAccessType: AccessType,
    wrapInLazy: Boolean,
    wrapInProviderLazy: Boolean,
    valueFrameworkSymbols: FrameworkSymbols,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    with(scope) {
      // buildMap(size) { put(key, value) ... }
      return irCall(
          callee = metroSymbols.buildMapWithCapacity,
          type = irBuiltIns.mapClass.typeWith(keyType, valueType),
          typeArguments = listOf(keyType, valueType),
        )
        .apply {
          arguments[0] = irInt(sourceBindings.size)
          arguments[1] =
            irLambda(
              parent = parent,
              receiverParameter = irBuiltIns.mutableMapClass.typeWith(keyType, valueType),
              valueParameters = emptyList(),
              returnType = irBuiltIns.unitType,
              suspend = false,
            ) { function ->
              // This is the mutable map receiver
              val functionReceiver = function.extensionReceiverParameterCompat!!
              emitContributions(functionReceiver, sourceBindings) { generator, target, binding ->
                // Build the context key for generating the binding argument
                val bindingContextKey =
                  if (wrapInLazy || wrapInProviderLazy) {
                    // For lazy wrapping, we need Provider<canonical> with the correct provider type
                    canonicalValueContextKey
                      .wrapInProvider(valueFrameworkSymbols.canonicalProviderType.owner)
                      .withIrTypeKey(binding.typeKey)
                  } else {
                    // For non-lazy, use the original context key
                    canonicalValueContextKey.withIrTypeKey(binding.typeKey)
                  }

                var valueExpr =
                  generator.generateMultibindingArgument(
                    binding,
                    bindingContextKey,
                    fieldInitKey,
                    accessType = valueAccessType,
                  )

                // If we need to wrap in Lazy, convert Provider<V> to Lazy<V>
                if (wrapInLazy) {
                  // Use type converter to handle Provider -> Lazy conversion correctly
                  // This handles framework-specific conversions (Metro, Dagger, etc.)
                  // valueType is the wrapped type (e.g., Lazy<Int> or dagger.Lazy<Int>)
                  val lazyTargetKey =
                    valueType.asContextualTypeKey(
                      null,
                      hasDefault = false,
                      patchMutableCollections = false,
                      declaration = null,
                    )
                  valueExpr =
                    with(metroSymbols.providerTypeConverter) { valueExpr.convertTo(lazyTargetKey) }
                } else if (wrapInProviderLazy) {
                  val providerLazyTargetKey =
                    valueType.asContextualTypeKey(
                      null,
                      hasDefault = false,
                      patchMutableCollections = false,
                      declaration = null,
                    )
                  valueExpr =
                    typeAsProviderArgument(
                      contextKey = providerLazyTargetKey,
                      bindingCode = valueExpr,
                      isAssisted = false,
                      isGraphInstance = false,
                      actualIsSuspendProvider = false,
                    )
                }

                +irInvoke(
                  dispatchReceiver = irGet(target),
                  callee = metroSymbols.mutableMapPut.symbol,
                  typeHint = valueType.makeNullable(),
                  args = listOf(generateMapKeyLiteral(binding), valueExpr),
                )
              }
            }
        }
    }

  context(scope: IrBuilderWithScope)
  private fun generateSetFactoryExpression(
    elementType: IrType,
    collectionProviders: List<IrBinding>,
    individualProviders: List<IrBinding>,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    with(scope) {
      /*
        val builder = SetFactory.<String>builder(1, 1)
        builder.addProvider(FileSystemModule_Companion_ProvideString1Factory.create())
        builder.addCollectionProvider(provideString2Provider)
        return builder.build()
      */

      // Used to unpack the right provider type
      val valueProviderSymbols = metroSymbols.providerSymbolsFor(elementType)
      val providerClass =
        valueProviderSymbols.setFactoryBuilderAddProviderFunction.owner.regularParameters[0]
          .type
          .classOrFail
          .owner

      val resultType =
        irBuiltIns.setClass.typeWith(elementType).wrapInProvider(metroSymbols.metroProvider)

      // Empty set provider: emit `SetFactory.empty()` (singleton) instead of allocating a builder
      // and an empty result Set.
      if (individualProviders.isEmpty() && collectionProviders.isEmpty()) {
        valueProviderSymbols.setFactoryEmptyFunction?.let { emptyFn ->
          return@with irInvoke(
            callee = emptyFn,
            typeHint = emptyFn.owner.returnType.rawType().typeWith(elementType),
            typeArgs = listOf(elementType),
          )
        }
      }

      // Single individual provider: emit `SetFactory.singleton(p)` to skip the Builder allocation.
      // Falls back to the builder path when the framework runtime doesn't expose a singleton
      // helper (e.g., Dagger interop).
      if (
        individualProviders.size == 1 &&
          collectionProviders.isEmpty() &&
          valueProviderSymbols.setFactorySingletonFunction != null
      ) {
        val singletonFunction = valueProviderSymbols.setFactorySingletonFunction!!
        val provider = individualProviders.single()
        val providerArg =
          parentGenerator.generateBindingCode(
            provider,
            provider.contextualTypeKey.wrapInProvider(providerClass),
            accessType = AccessType.PROVIDER,
            fieldInitKey = fieldInitKey,
          )
        val invoked =
          irInvoke(
            callee = singletonFunction,
            typeHint = singletonFunction.owner.returnType.rawType().typeWith(elementType),
            typeArgs = listOf(elementType),
            args = listOf(providerArg),
          )
        return@with with(metroSymbols.providerTypeConverter) {
          invoked.convertTo(
            IrContextualTypeKey(IrTypeKey(irBuiltIns.setClass.typeWith(elementType)))
              .wrapInProvider(),
          )
        }
      }

      return irBlock(resultType = resultType) {
        // val builder = SetFactory.<String>builder(1, 1)
        val builder =
          createAndAddTemporaryVariable(
            irInvoke(
              callee = valueProviderSymbols.setFactoryBuilderFunction,
              typeHint = valueProviderSymbols.setFactoryBuilder.typeWith(elementType),
              typeArgs = listOf(elementType),
              args = listOf(irInt(individualProviders.size), irInt(collectionProviders.size)),
            ),
            nameHint = "builder",
          )

        emitContributions(builder, individualProviders + collectionProviders) {
          generator,
          target,
          provider ->
          val add =
            if (provider.typeKey.multibindingKeyData?.isElementsIntoSet == true) {
              valueProviderSymbols.setFactoryBuilderAddCollectionProviderFunction
            } else {
              valueProviderSymbols.setFactoryBuilderAddProviderFunction
            }

          +irInvoke(
            dispatchReceiver = irGet(target),
            callee = add,
            typeHint = target.type,
            args =
              listOf(
                generator.generateBindingCode(
                  provider,
                  provider.contextualTypeKey.wrapInProvider(providerClass),
                  accessType = AccessType.PROVIDER,
                  fieldInitKey = fieldInitKey,
                ),
              ),
          )
        }

        // builder.build()
        val instance =
          irInvoke(
            dispatchReceiver = irGet(builder),
            callee = valueProviderSymbols.setFactoryBuilderBuildFunction,
            typeHint = resultType,
          )
        +with(metroSymbols.providerTypeConverter) {
          instance.convertTo(
            IrContextualTypeKey(IrTypeKey(irBuiltIns.setClass.typeWith(elementType)))
              .wrapInProvider(),
          )
        }
      }
    }

  context(scope: IrBuilderWithScope)
  private fun generateMapMultibindingExpression(
    binding: IrBinding.Multibinding,
    contextualTypeKey: IrContextualTypeKey,
    accessType: AccessType,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    with(scope) {
      /*
        val builder = MapFactory.<Integer, Integer>builder(2)
        builder.put(1, FileSystemModule_Companion_ProvideMapInt1Factory.create())
        builder.put(2, provideMapInt2Provider)
        builder.build()

        val builder = MapProviderFactory.<Integer, Integer>builder(2)
        builder.put(1, FileSystemModule_Companion_ProvideMapInt1Factory.create())
        builder.put(2, provideMapInt2Provider)
        builder.build()
      */

      val valueWrappedType = contextualTypeKey.wrappedType.findMapValueType()!!

      val mapTypeArgs = (contextualTypeKey.typeKey.type as IrSimpleType).arguments
      check(mapTypeArgs.size == 2) { "Unexpected map type args: ${mapTypeArgs.joinToString()}" }
      val keyType: IrType = mapTypeArgs[0].typeOrFail
      val rawValueType = mapTypeArgs[1].typeOrFail
      val rawValueTypeMetadata =
        rawValueType.typeOrFail.asContextualTypeKey(
          null,
          hasDefault = false,
          patchMutableCollections = false,
          declaration = binding.declaration,
        )

      // Determine the value type wrapping structure
      // Can be: V, Provider<V>, Lazy<V>, Provider<Lazy<V>>, or SuspendProvider<V>
      val valueIsWrappedInProvider: Boolean = valueWrappedType is WrappedType.Provider
      val valueIsWrappedInLazy: Boolean = valueWrappedType is WrappedType.Lazy
      val valueIsWrappedInSuspendProvider: Boolean = valueWrappedType is WrappedType.SuspendProvider
      val valueIsProviderLazy: Boolean =
        valueWrappedType is WrappedType.Provider &&
          (valueWrappedType as WrappedType.Provider<*>).innerType is WrappedType.Lazy

      // On JS, Provider and SuspendProvider don't implement the function types. Maps with
      // `() -> V` or `suspend () -> V` values are built with provider entries. A runtime helper
      // then converts them to functions once. Empty maps use MapFunctionFactory.empty().
      val isJsFunctionValue =
        valueIsWrappedInProvider &&
          (valueWrappedType as WrappedType.Provider<*>).providerType == Symbols.ClassIds.function0
      val isJsSuspendFunctionValue =
        valueIsWrappedInSuspendProvider &&
          (valueWrappedType as WrappedType.SuspendProvider<*>).providerType ==
            Symbols.ClassIds.suspendFunction0
      val useMapFunctionFactory = platform.isJs() && isJsFunctionValue
      val functionMapConverter =
        when {
          !platform.isJs() -> null
          isJsFunctionValue -> metroSymbols.providerMapAsFunctions
          isJsSuspendFunctionValue -> metroSymbols.suspendProviderMapAsFunctions
          else -> null
        }

      // Used to unpack the right provider type
      val originalValueType = valueWrappedType.toIrType()
      val originalValueContextKey =
        originalValueType.asContextualTypeKey(
          null,
          hasDefault = false,
          patchMutableCollections = false,
          declaration = binding.declaration,
        )
      val valueProviderSymbols = metroSymbols.providerSymbolsFor(originalValueType)

      // For all map factories, put() takes Provider<V> where V is the canonical type.
      // MapLazyFactory and MapProviderLazyFactory internally convert Provider<V> to Lazy<V>
      // or Provider<Lazy<V>>. So we always use the canonical type for put() arguments.
      val canonicalValueType = valueWrappedType.canonicalType()
      val canonicalValueContextKey =
        canonicalValueType.asContextualTypeKey(
          null,
          hasDefault = false,
          patchMutableCollections = false,
          declaration = binding.declaration,
        )

      val valueType: IrType = rawValueTypeMetadata.typeKey.type

      val size = binding.sourceBindings.size
      val mapProviderType =
        irBuiltIns.mapClass
          .typeWith(
            keyType,
            if (useMapFunctionFactory) {
              rawValueType
            } else if (valueIsWrappedInProvider) {
              rawValueType.wrapInProvider(originalValueType.rawType().symbol)
            } else {
              rawValueType
            },
          )
          .let {
            val providerType =
              if (contextualTypeKey.isWrappedInProvider) {
                contextualTypeKey.toIrType().classOrFail
              } else {
                metroSymbols.metroProvider
              }
            it.wrapInProvider(providerType)
          }

      /*
      There are different code paths this may travel depending on
      - number of elements
      - access type
      - value type

      ┌──────────────────┐          ┌──────────────────┐
      │      Empty?      ├────Yes───►    AccessType?   │
      └────────┬─────────┘          └────────┬─────────┘
               │                             │
               No                      ┌─────┴─────┐
               │               ┌─INST──┤AccessType?├───PROV─┐
               │               │       └───────────┘        │
               │               │                      ┌─────┴───┐
               │               │                   Yes│         │No
               │               ▼                      ▼         ▼
               │        ┌────────────┐  ┌────────────────────┐  │
               │        │ emptyMap() │  │ MapProviderFactory │  │
               │        └────────────┘  └────────────────────┘  │
               │                                                │
               │                                        ┌───────┘
               │                                        ▼
               │                                 ┌────────────┐
      ┌────────┴──────┐                          │ MapFactory │
      │   Non-Empty   ├─┐                        └────────────┘
      └───────────────┘ │
                        │       ┌──────────────────┐
                        └──────►│    AccessType    │
                                └───────┬──────────┘
                                        │
                                ┌───────┴──────┐
                                │              │
                                ▼              ▼
                          ┌──────────┐    ┌──────────┐
                          │ INSTANCE │    │ PROVIDER │
                          └─────┬────┘    └────┬─────┘
                                │              │
                                ▼              ▼
                        ┌────────────┐   ┌─────────────┐
                        │ buildMap() │   │ Map*Factory │
                        └────────────┘   └─────────────┘
      */

      if (size == 0) {
        val emptyMap =
          generateEmptyMapExpression(
            keyType,
            rawValueType,
            mapProviderType,
            valueIsWrappedInProvider,
            valueIsWrappedInLazy,
            valueIsWrappedInSuspendProvider,
            valueIsProviderLazy,
            useMapFunctionFactory,
            valueProviderSymbols,
            accessType,
          )
        return if (accessType == AccessType.INSTANCE) {
          // Direct multibinding getters do not flow through the normal direct-construction branches
          // in GraphExpressionGenerator, so trace the aggregate Map getter here.
          maybeTraceDirectExpression(emptyMap, contextualTypeKey, binding.diagnosticTypeName)
        } else {
          emptyMap.toTargetType(
            actual = AccessType.PROVIDER,
            contextualTypeKey = contextualTypeKey,
            bindingKind = binding.diagnosticTypeName,
          )
        }
      }

      val sourceBindings =
        binding.dependencies.map { source -> bindingGraph.requireBinding(source.typeKey) }

      /** Converts a JS provider map to a map of functions. Other maps pass through unchanged. */
      fun IrExpression.toFunctionMapIfNeeded(): IrExpression {
        val converter = functionMapConverter ?: return this
        val functionValueType = originalValueType.requireSimpleType().arguments.single().typeOrFail
        return irInvoke(
          callee = converter,
          typeArgs = listOf(keyType, functionValueType),
          args = listOf(this),
        )
      }

      val instance =
        if (accessType == AccessType.INSTANCE) {
          // Multiple elements but only needs a Map<Key, Value> type
          // Even if the value type is Provider<Value>, we'll denote it with `valueAccessType`

          // - For Lazy/ProviderLazy maps, we need to get Provider<canonical> and wrap it
          // - For Map<K, Lazy<V>> (pure Lazy, not Provider<Lazy>):
          //   We need to get Provider<canonical> and wrap it in DoubleCheck.lazy()
          // - For Map<K, Provider<Lazy<V>>>:
          //   We need to get Provider<canonical> and wrap it in Provider { lazy(provider) }
          // - For Map<K, SuspendProvider<V>>:
          //   We need Provider<canonical> - factory handles wrapping internally
          // - For Map<K, Provider<V>> or Map<K, V>:
          //   Use the original context key directly
          val needsManualLazyWrap = valueIsWrappedInLazy
          val needsAnyLazyWrap = needsManualLazyWrap || valueIsProviderLazy
          val mapBuilder =
            generateMapBuilderExpression(
              sourceBindings = sourceBindings,
              keyType = keyType,
              valueType = valueWrappedType.toIrType(),
              canonicalValueContextKey =
                if (needsAnyLazyWrap) canonicalValueContextKey else originalValueContextKey,
              valueAccessType =
                when {
                  // For any lazy maps, we need Provider<canonical> to wrap
                  needsAnyLazyWrap -> AccessType.PROVIDER
                  valueIsWrappedInProvider -> AccessType.PROVIDER
                  valueIsWrappedInSuspendProvider -> AccessType.SUSPEND_PROVIDER
                  else -> AccessType.INSTANCE
                },
              wrapInLazy = needsManualLazyWrap,
              wrapInProviderLazy = valueIsProviderLazy,
              valueFrameworkSymbols = valueProviderSymbols,
              fieldInitKey = fieldInitKey,
            )
          // Direct multibinding getters do not flow through the normal direct-construction branches
          // in GraphExpressionGenerator, so trace the aggregate Map getter here.
          return maybeTraceDirectExpression(
            mapBuilder,
            contextualTypeKey,
            binding.diagnosticTypeName,
          )
        } else {
          // Multiple elements and it's a Provider type
          // Select the appropriate factory based on value type wrapping:
          // - Map<K, V> -> MapFactory
          // - Map<K, Provider<V>> -> MapProviderFactory
          // - Map<K, Lazy<V>> -> MapLazyFactory
          // - Map<K, Provider<Lazy<V>>> -> MapProviderLazyFactory
          // - Map<K, SuspendProvider<V>> -> MapSuspendProviderFactory
          // JS function-valued maps use the same factories and then toFunctionMapIfNeeded().
          val factory =
            when {
              valueIsProviderLazy -> valueProviderSymbols.mapProviderLazyFactory
              valueIsWrappedInProvider -> valueProviderSymbols.mapProviderFactory
              valueIsWrappedInLazy -> valueProviderSymbols.mapLazyFactory
              valueIsWrappedInSuspendProvider -> valueProviderSymbols.mapSuspendProviderFactory
              else -> valueProviderSymbols.mapFactory
            }
          val singletonFunction = factory.singletonFunction

          // Single entry: emit `XxxFactory.singleton(key, provider)` to skip the Builder
          // allocation. Falls back to the builder path when the framework runtime doesn't expose
          // a singleton helper (e.g., Dagger interop)
          if (sourceBindings.size == 1 && singletonFunction != null) {
            val sourceBinding = sourceBindings.single()
            val providerType = singletonFunction.owner.nonDispatchParameters[1].type.rawType()
            val valueContextKey =
              if (valueIsWrappedInSuspendProvider) {
                // MapSuspendProviderFactory.singleton takes SuspendProvider<V> directly.
                canonicalValueContextKey
                  .wrapInSuspendProvider()
                  .withIrTypeKey(sourceBinding.typeKey)
              } else {
                canonicalValueContextKey
                  .wrapInProvider(providerType)
                  .withIrTypeKey(sourceBinding.typeKey)
              }
            val singletonInvoke =
              irInvoke(
                callee = singletonFunction,
                typeArgs = listOf(keyType, valueType),
                args =
                  listOf(
                    generateMapKeyLiteral(sourceBinding),
                    parentGenerator.generateMultibindingArgument(
                      sourceBinding,
                      valueContextKey,
                      fieldInitKey,
                      accessType =
                        if (valueIsWrappedInSuspendProvider) {
                          AccessType.SUSPEND_PROVIDER
                        } else {
                          AccessType.PROVIDER
                        },
                    ),
                  ),
              )
            val singletonProvider =
              with(metroSymbols.providerTypeConverter) {
                singletonInvoke.toFunctionMapIfNeeded().convertTo(contextualTypeKey)
              }
            return singletonProvider.toTargetType(
              actual = AccessType.PROVIDER,
              contextualTypeKey = contextualTypeKey,
              bindingKind = binding.diagnosticTypeName,
            )
          }
          val builderFunction = factory.builderFunction
          val builderType = factory.builderClass
          val putFunction = factory.builderPutFunction
          // .build()
          val buildFunction = factory.builderBuildFunction

          val resultType =
            valueProviderSymbols.canonicalProviderType.typeWithArguments(
              mapProviderType.requireSimpleType().arguments,
            )

          irBlock(resultType = resultType) {
            // MapFactory.<Integer, Integer>builder(2)
            // MapProviderFactory.<Integer, Integer>builder(2)
            val builder =
              createAndAddTemporaryVariable(
                irInvoke(
                  callee = builderFunction,
                  typeArgs = listOf(keyType, valueType),
                  typeHint = builderType.typeWith(keyType, valueType),
                  args = listOf(irInt(size)),
                ),
                nameHint = "builder",
              )

            // .put(key, provider) for each binding.
            // Each source is one @IntoMap entry, even when its value type is itself a Map.
            emitContributions(builder, sourceBindings) { generator, target, sourceBinding ->
              // .put(1, FileSystemModule_Companion_ProvideMapInt1Factory.create())
              val putter = putFunction

              // Ensure we match the expected parameter type of the put() function we're calling
              val providerType = putter.owner.nonDispatchParameters[1].type.rawType()
              val valueContextKey =
                if (valueIsWrappedInSuspendProvider) {
                  // MapSuspendProviderFactory.Builder.put takes SuspendProvider<V> directly.
                  canonicalValueContextKey
                    .wrapInSuspendProvider()
                    .withIrTypeKey(sourceBinding.typeKey)
                } else {
                  // Map factories take Provider<V> where V is canonical.
                  canonicalValueContextKey
                    .wrapInProvider(providerType)
                    .withIrTypeKey(sourceBinding.typeKey)
                }
              +irInvoke(
                dispatchReceiver = irGet(target),
                callee = putter,
                typeHint = target.type,
                args =
                  listOf(
                    generateMapKeyLiteral(sourceBinding),
                    generator.generateMultibindingArgument(
                      sourceBinding,
                      valueContextKey,
                      fieldInitKey,
                      accessType =
                        if (valueIsWrappedInSuspendProvider) {
                          AccessType.SUSPEND_PROVIDER
                        } else {
                          AccessType.PROVIDER
                        },
                    ),
                  ),
              )
            }

            // .build()
            +irInvoke(
              dispatchReceiver = irGet(builder),
              callee = buildFunction,
              typeHint = resultType,
            )
          }
        }

      // Always a provider instance in this branch, no need to transform access type.
      val providerTypeConverter = metroSymbols.providerTypeConverter
      val providerInstance =
        with(providerTypeConverter) {
          instance.toFunctionMapIfNeeded().convertTo(contextualTypeKey)
        }
      return providerInstance.toTargetType(
        actual = AccessType.PROVIDER,
        contextualTypeKey = contextualTypeKey,
        bindingKind = binding.diagnosticTypeName,
      )
    }

  context(scope: IrBuilderWithScope)
  private fun generateEmptyMapExpression(
    keyType: IrType,
    rawValueType: IrType,
    mapProviderType: IrType,
    valueIsWrappedInProvider: Boolean,
    valueIsWrappedInLazy: Boolean,
    valueIsWrappedInSuspendProvider: Boolean,
    valueIsProviderLazy: Boolean,
    useMapFunctionFactory: Boolean,
    valueFrameworkSymbols: FrameworkSymbols,
    accessType: AccessType,
  ): IrExpression =
    with(scope) {
      val kvArgs = listOf(keyType, rawValueType)

      if (accessType == AccessType.INSTANCE) {
        // Type: Map<Key, Value>
        // Returns: emptyMap()
        return@with irInvoke(
          callee = metroSymbols.emptyMap,
          typeHint = irBuiltIns.mapClass.typeWith(keyType, rawValueType),
          typeArgs = kvArgs,
        )
      }

      val metroFrameworkSymbols = metroSymbols.metroFrameworkSymbols

      // Select the appropriate factory functions based on value type wrapping:
      // - Map<K, Provider<Lazy<V>>> -> MapProviderLazyFactory
      // - Map<K, () -> V> on JS    -> MapFunctionFactory (see useMapFunctionFactory)
      // - Map<K, Provider<V>>      -> MapProviderFactory
      // - Map<K, Lazy<V>>          -> MapLazyFactory
      // - Map<K, SuspendProvider<V>> -> MapSuspendProviderFactory
      // - Map<K, V>                -> MapFactory
      val factory =
        when {
          valueIsProviderLazy ->
            EmptyMapFactorySymbols(
              empty = valueFrameworkSymbols.mapProviderLazyFactory.emptyFunction,
              builder = valueFrameworkSymbols.mapProviderLazyFactory.builderFunction,
              build = valueFrameworkSymbols.mapProviderLazyFactory.builderBuildFunction,
            )
          useMapFunctionFactory ->
            EmptyMapFactorySymbols(
              empty = metroFrameworkSymbols.mapFunctionFactoryEmptyFunction,
              builder = metroFrameworkSymbols.mapFunctionFactoryBuilderFunction,
              build = metroFrameworkSymbols.mapFunctionFactoryBuilderBuildFunction,
            )
          valueIsWrappedInProvider ->
            EmptyMapFactorySymbols(
              empty = valueFrameworkSymbols.mapProviderFactory.emptyFunction,
              builder = valueFrameworkSymbols.mapProviderFactory.builderFunction,
              build = valueFrameworkSymbols.mapProviderFactory.builderBuildFunction,
            )
          valueIsWrappedInLazy ->
            EmptyMapFactorySymbols(
              empty = valueFrameworkSymbols.mapLazyFactory.emptyFunction,
              builder = valueFrameworkSymbols.mapLazyFactory.builderFunction,
              build = valueFrameworkSymbols.mapLazyFactory.builderBuildFunction,
            )
          valueIsWrappedInSuspendProvider ->
            EmptyMapFactorySymbols(
              empty = valueFrameworkSymbols.mapSuspendProviderFactory.emptyFunction,
              builder = valueFrameworkSymbols.mapSuspendProviderFactory.builderFunction,
              build = valueFrameworkSymbols.mapSuspendProviderFactory.builderBuildFunction,
            )
          else ->
            EmptyMapFactorySymbols(
              empty = valueFrameworkSymbols.mapFactory.emptyFunction,
              builder = valueFrameworkSymbols.mapFactory.builderFunction,
              build = valueFrameworkSymbols.mapFactory.builderBuildFunction,
            )
        }

      // Use empty() if available, otherwise fall back to builder(0).build()
      val emptyFunction = factory.empty
      if (emptyFunction != null) {
        irInvoke(
          callee = emptyFunction,
          typeHint = emptyFunction.owner.returnType.rawType().typeWith(kvArgs),
          typeArgs = kvArgs,
        )
      } else {
        irInvoke(
          callee = factory.build,
          typeHint = factory.build.owner.returnType.rawType().typeWith(kvArgs),
          dispatchReceiver =
            irInvoke(
              callee = factory.builder,
              typeHint = mapProviderType,
              typeArgs = kvArgs,
              args = listOf(irInt(0)),
            ),
        )
      }
    }

  context(scope: IrBuilderWithScope)
  private fun GraphExpressionGenerator.generateMultibindingArgument(
    provider: IrBinding,
    contextKey: IrContextualTypeKey,
    fieldInitKey: IrTypeKey?,
    accessType: AccessType,
  ): IrExpression {
    val argument = generateBindingCode(provider, contextKey, accessType, fieldInitKey)
    if (accessType == AccessType.INSTANCE) {
      return argument
    }

    // JS suspend function values need an adapter to make the provider callable.
    return scope.typeAsProviderArgument(
      contextKey = contextKey,
      bindingCode = argument,
      isAssisted = false,
      isGraphInstance = false,
      actualIsSuspendProvider = accessType.isSuspendProvider,
    )
  }

  /** True when generated expressions should flow through decorator hooks before being returned. */
  private val GraphBindingExpressionDecorator.decoratesExpressions: Boolean
    get() = this !== GraphBindingExpressionDecorator.None

  /**
   * Function symbols needed to materialize an empty `Map*Factory`. [empty] is null when the
   * underlying framework runtime doesn't expose an `empty()` helper (e.g., Dagger interop) — in
   * that case we fall back to `builder(0).build()`.
   */
  private data class EmptyMapFactorySymbols(
    val empty: IrSimpleFunctionSymbol?,
    val builder: IrSimpleFunctionSymbol,
    val build: IrSimpleFunctionSymbol,
  )
}
