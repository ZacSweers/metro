// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.expressions

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.annotationArgumentOrDefault
import dev.zacsweers.metro.compiler.ir.asContextualTypeKey
import dev.zacsweers.metro.compiler.ir.buildBlockBody
import dev.zacsweers.metro.compiler.ir.copyTo
import dev.zacsweers.metro.compiler.ir.createAndAddTemporaryVariable
import dev.zacsweers.metro.compiler.ir.deepCopyWithSymbols
import dev.zacsweers.metro.compiler.ir.extensionReceiverParameterCompat
import dev.zacsweers.metro.compiler.ir.graph.BindingPropertyContext.MultibindingChunk
import dev.zacsweers.metro.compiler.ir.graph.IrBinding
import dev.zacsweers.metro.compiler.ir.graph.IrBindingGraph
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardExpressionContext
import dev.zacsweers.metro.compiler.ir.irGetProperty
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irLambda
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
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
import dev.zacsweers.metro.compiler.ir.wrapInProvider
import dev.zacsweers.metro.compiler.ir.wrapInSuspendProvider
import dev.zacsweers.metro.compiler.letIf
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.symbols.FrameworkSymbols
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.IrStatementsBuilder
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irInt
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.parent
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueDeclaration
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.impl.IrClassReferenceImpl
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.makeNullable
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.types.typeWithArguments
import org.jetbrains.kotlin.ir.util.copyTypeParametersFrom
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.parentClassOrNull
import org.jetbrains.kotlin.ir.util.remapTypes
import org.jetbrains.kotlin.platform.isJs
import org.jetbrains.kotlin.platform.jvm.isJvm
import org.jetbrains.kotlin.types.Variance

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

    // Generate the collection with a Metro provider before adapting it to the requested wrapper.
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
      // The map's value wrapper determines how we generate each entry.
      generateMapMultibindingExpression(binding, transformedContextKey, accessType, fieldInitKey)
    }
  }

  private fun shouldChunk(count: Int): Boolean {
    val size = options.multibindingChunkSize
    return size >= 2 && count > size
  }

  /**
   * Adds [entries] to [builder] in order. [emit] writes the code for one entry.
   *
   * A chunked list goes into helper functions that the caller invokes one after another. Where an
   * ancestor graph already has a helper for a run of them, the caller invokes that helper.
   */
  private fun IrStatementsBuilder<*>.emitEntries(
    builder: IrValueDeclaration,
    entries: List<IrBinding>,
    chunked: Boolean = shouldChunk(entries.size),
    emit: IrStatementsBuilder<*>.(GraphExpressionGenerator, IrValueDeclaration, IrBinding) -> Unit,
  ) {
    if (!chunked || entries.isEmpty()) {
      for (binding in entries) {
        emit(parentGenerator, builder, binding)
      }

      return
    }

    // A helper also has to fit in one shard when sharding is on.
    val chunkSize =
      if (options.enableGraphSharding) {
        minOf(options.multibindingChunkSize, options.keysPerGraphShard)
      } else {
        options.multibindingChunkSize
      }

    var localStart = 0

    // Generates helpers for the entries from localStart up to until.
    fun emitLocal(until: Int) {
      while (localStart < until) {
        val end = minOf(until, localStart + chunkSize)
        emitChunk(builder, entries.subList(localStart, end), emit)
        localStart = end
      }
    }

    if (canReuseAncestorChunks()) {
      var index = 0
      while (index < entries.size) {
        val inherited = factory.bindingPropertyContext.reusableChunk(builder.type, entries, index)
        if (inherited == null) {
          index++
          continue
        }

        emitLocal(index)
        emitAncestorChunk(builder, inherited)
        index += inherited.keys.size
        localStart = index
      }
    }

    emitLocal(entries.size)
  }

  private fun canReuseAncestorChunks(): Boolean {
    // Traced entries must record spans against the graph that requested the collection.
    if (factory.node.parentGraph == null || expressionDecorator.decoratesExpressions) {
      return false
    }

    // A self-contained shard has no path to the parent graph.
    val context = shardContext ?: return true
    if (context.parentShardIndex != null) {
      return context.shardGraphProperty != null
    }

    return context.graphProperty != null
  }

  /** Calls an ancestor's helper with the graph or shard instance it reads its entries from. */
  private fun IrStatementsBuilder<*>.emitAncestorChunk(
    builder: IrValueDeclaration,
    chunk: MultibindingChunk,
  ) {
    val ancestorAccess = parentGenerator.ancestorGraphAccess(chunk.ownerGraphKey)
    val graph =
      if (chunk.needsGraphParameter) {
        createAndAddTemporaryVariable(ancestorAccess, nameHint = "ancestorGraph")
      } else {
        null
      }

    val directAccess = graph?.let { irGet(it) } ?: ancestorAccess
    val receiver = chunk.shardProperty?.let { irGetProperty(directAccess, it) } ?: directAccess

    // A relocated extension can sit outside the ancestor graph's lexical scope.
    val graphClass = ancestorAccess.type.classOrFail.owner
    val extensionClass = factory.node.metroGraphOrFail
    val enclosingClasses = generateSequence(extensionClass) { it.parentClassOrNull }
    if (graphClass !in enclosingClasses) {
      val helperClass = chunk.function.parentAsClass
      if (helperClass != graphClass) {
        helperClass.visibility = DescriptorVisibilities.INTERNAL
      }

      if (chunk.shardProperty != null) {
        receiver.type.classOrFail.owner.visibility = DescriptorVisibilities.INTERNAL
      }
    }

    chunk.function.visibility = DescriptorVisibilities.INTERNAL
    +invokeChunk(chunk.function, receiver, builder, graph?.let { irGet(it) })
  }

  /** A helper on another shard takes the original receiver as its first argument. */
  private fun IrBuilderWithScope.invokeChunk(
    helper: IrSimpleFunction,
    receiver: IrExpression,
    builder: IrValueDeclaration,
    graph: IrExpression?,
  ): IrExpression {
    val isStatic = helper.dispatchReceiverParameter == null
    val typeArguments =
      if (helper.typeParameters.isEmpty()) {
        null
      } else {
        receiver.type.requireSimpleType().arguments.map { it.typeOrFail }
      }

    return irInvoke(
      dispatchReceiver = receiver.takeUnless { isStatic },
      callee = helper.symbol,
      typeArgs = typeArguments,
      args = listOfNotNull(receiver.takeIf { isStatic }, irGet(builder), graph),
    )
  }

  /**
   * Moves [chunk] into a new helper function and calls it. Each helper needs its own receiver and
   * any graph reference held in a caller local.
   */
  private fun IrStatementsBuilder<*>.emitChunk(
    builder: IrValueDeclaration,
    chunk: List<IrBinding>,
    emit: IrStatementsBuilder<*>.(GraphExpressionGenerator, IrValueDeclaration, IrBinding) -> Unit,
  ) {
    val owner = thisReceiver.type.classOrFail.owner
    val helper = factory.newMultibindingChunk(owner, chunk.size)
    val isLocal = helper.parent == owner
    val receiver =
      if (isLocal) {
        thisReceiver.copyTo(helper, type = thisReceiver.type).also {
          helper.setDispatchReceiver(it)
        }
      } else {
        helper.addValueParameter("owner", thisReceiver.type)
      }
    val target = helper.addValueParameter("builder", builder.type)

    val graphValue = shardContext?.graphValue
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

    // A static helper needs its own copy of the switching provider's type parameter.
    if (!isLocal && owner.typeParameters.isNotEmpty()) {
      val typeParameters = helper.copyTypeParametersFrom(owner)

      for (typeParameter in typeParameters) {
        typeParameter.variance = Variance.INVARIANT
      }

      helper.remapTypes(typeRemapperFor(typeParameters.map { it.defaultType }, owner))
    }

    // Children hold their parent graph and its shards. A switching provider is a local receiver.
    val isSwitchingProvider = shardContext?.isSwitchingProvider == true
    val canUseAncestorReceiver = helper.typeParameters.isEmpty() && !isSwitchingProvider
    if (factory.node.hasExtensions && canUseAncestorReceiver) {
      factory.bindingPropertyContext.registerChunk(
        builder.type,
        MultibindingChunk(
          function = helper,
          keys = chunk.map { it.typeKey },
          ownerGraphKey = factory.node.typeKey,
          shardProperty = shardContext?.shardFields?.get(shardContext.currentShardIndex),
          needsGraphParameter = graphValue != null,
        ),
      )
    }

    +invokeChunk(helper, irGet(thisReceiver), builder, graphValue?.let { irGet(it) })
  }

  context(scope: IrBuilderWithScope)
  private fun generateSetMultibindingExpression(
    binding: IrBinding.Multibinding,
    accessType: AccessType,
    contextualTypeKey: IrContextualTypeKey,
    fieldInitKey: IrTypeKey?,
  ): IrExpression {
    val elementType = (binding.typeKey.type as IrSimpleType).arguments.single().typeOrFail
    // Both buildSet and SetFactory add individual elements before @ElementsIntoSet collections.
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
        val set =
          generateSetBuilderExpression(
            binding,
            elementType,
            collectionProviders,
            individualProviders,
            fieldInitKey,
          )
        // Direct multibinding getters bypass GraphExpressionGenerator's construction hooks.
        // Trace the aggregate Set getter here.
        maybeTraceDirectExpression(set, contextualTypeKey, binding.diagnosticTypeName)
      }

    return instance.toTargetType(
      actual = actualAccessType,
      contextualTypeKey = contextualTypeKey,
      bindingKind = binding.diagnosticTypeName,
    )
  }

  /** Calls buildSet, buildMap or buildList with the mutable builder as the lambda receiver. */
  private fun IrBuilderWithScope.buildCollection(
    callee: IrSimpleFunctionSymbol,
    resultType: IrType,
    builderType: IrType,
    typeArgs: List<IrType>,
    capacity: IrExpression,
    populate: IrStatementsBuilder<*>.(IrValueParameter) -> Unit,
  ): IrExpression {
    val lambda =
      irLambda(
        parent = parent,
        receiverParameter = builderType,
        valueParameters = emptyList(),
        returnType = irBuiltIns.unitType,
      ) { function ->
        // The lambda's extension receiver is the mutable collection shared by every chunk.
        populate(function.extensionReceiverParameterCompat!!)
      }

    return irInvoke(
      callee = callee,
      typeHint = resultType,
      typeArgs = typeArgs,
      args = listOf(capacity, lambda),
    )
  }

  context(scope: IrBuilderWithScope)
  private fun generateSetBuilderExpression(
    binding: IrBinding.Multibinding,
    elementType: IrType,
    collectionProviders: List<IrBinding>,
    individualProviders: List<IrBinding>,
    fieldInitKey: IrTypeKey?,
  ): IrExpression {
    val setType = binding.typeKey.type
    val typeArgs = listOf(elementType)
    val individualCount = individualProviders.size
    if (collectionProviders.isEmpty()) {
      if (individualCount == 0) {
        // emptySet()
        return scope.irInvoke(
          callee = metroSymbols.emptySet,
          typeHint = setType,
          typeArgs = typeArgs,
        )
      }

      if (individualCount == 1 && platform.isJvm()) {
        // The JVM singleton rejects mutation.
        val element = parentGenerator.generateSetElement(individualProviders.single(), fieldInitKey)
        return scope.irInvoke(
          callee = metroSymbols.setOfSingleton,
          typeHint = setType,
          typeArgs = typeArgs,
          args = listOf(element),
        )
      }
    }

    // buildSet(capacity) { ... }
    fun IrBuilderWithScope.buildSet(
      capacity: IrExpression,
      addCollections: IrStatementsBuilder<*>.(IrValueParameter) -> Unit,
    ): IrExpression =
      buildCollection(
        callee = metroSymbols.buildSetWithCapacity,
        resultType = setType,
        builderType = irBuiltIns.mutableSetClass.typeWith(elementType),
        typeArgs = typeArgs,
        capacity = capacity,
      ) { set ->
        emitEntries(
          set,
          individualProviders,
          chunked = shouldChunk(individualCount + collectionProviders.size),
        ) { generator, target, provider ->
          +irInvoke(
            dispatchReceiver = irGet(target),
            callee = metroSymbols.mutableSetAdd.symbol,
            args = listOf(generator.generateSetElement(provider, fieldInitKey)),
          )
        }

        addCollections(set)
      }

    // Save each @ElementsIntoSet result before evaluating individual elements. We need its size
    // for the initial capacity and the same collection again for addAll.
    return scope.irBlock {
      if (shouldChunk(collectionProviders.size)) {
        // Loop over the saved collections to keep both sizing and insertion bounded.
        val collectionType = irBuiltIns.collectionClass.typeWith(elementType)
        val collections =
          createAndAddTemporaryVariable(
            buildCollectionList(collectionProviders, collectionType, fieldInitKey),
            nameHint = "collections",
          )
        val capacity = collectionCapacity(collections, collectionType, individualCount)
        +buildSet(capacity) { set ->
          +addCollections(set, collections, collectionType)
        }
      } else {
        val locals = collectionProviders.map { provider ->
          createAndAddTemporaryVariable(parentGenerator.generateSetElement(provider, fieldInitKey))
        }
        var capacity: IrExpression? =
          if (individualCount == 0) {
            null
          } else {
            irInt(individualCount)
          }

        for (local in locals) {
          capacity = addCollectionSize(capacity, local)
        }

        +buildSet(checkNotNull(capacity)) { set ->
          for (local in locals) {
            +addCollection(set, local)
          }
        }
      }
    }
  }

  context(scope: IrBuilderWithScope)
  private fun GraphExpressionGenerator.generateSetElement(
    binding: IrBinding,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    generateBindingCode(binding, binding.contextualTypeKey, AccessType.INSTANCE, fieldInitKey)

  /**
   * Keeps the capacity calculation and addAll loop bounded for large groups of @ElementsIntoSet.
   */
  private fun IrBuilderWithScope.buildCollectionList(
    providers: List<IrBinding>,
    collectionType: IrType,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    buildCollection(
      callee = metroSymbols.buildListWithCapacity,
      resultType = irBuiltIns.listClass.typeWith(collectionType),
      builderType = irBuiltIns.mutableListClass.typeWith(collectionType),
      typeArgs = listOf(collectionType),
      capacity = irInt(providers.size),
    ) { list ->
      emitEntries(list, providers) { generator, target, provider ->
        +irInvoke(
          dispatchReceiver = irGet(target),
          callee = metroSymbols.mutableListAdd,
          args = listOf(generator.generateSetElement(provider, fieldInitKey)),
        )
      }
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
        // The value may belong to the annotation constructor in another module.
        checkNotNull(mapKey.annotationArgumentOrDefault(0)).deepCopyWithSymbols()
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
  private fun GraphExpressionGenerator.generateSetProvider(
    binding: IrBinding,
    providerClass: IrClass,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    generateBindingCode(
      binding,
      binding.contextualTypeKey.wrapInProvider(providerClass),
      accessType = AccessType.PROVIDER,
      fieldInitKey = fieldInitKey,
    )

  context(scope: IrBuilderWithScope)
  private fun generateSetFactoryExpression(
    elementType: IrType,
    collectionProviders: List<IrBinding>,
    individualProviders: List<IrBinding>,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    with(scope) {
      /*
        val builder = SetFactory.builder<String>(1, 1)
        builder.addProvider(FileSystemModule_Companion_ProvideString1Factory.create())
        builder.addCollectionProvider(provideString2Provider)
        return builder.build()
      */

      // Match the provider class that this framework's SetFactory.Builder accepts.
      val valueProviderSymbols = metroSymbols.providerSymbolsFor(elementType)
      val providerClass =
        valueProviderSymbols.setFactoryBuilderAddProviderFunction.owner.regularParameters[0]
          .type
          .classOrFail
          .owner

      val setType = irBuiltIns.setClass.typeWith(elementType)
      val resultType = setType.wrapInProvider(metroSymbols.metroProvider)
      val resultKey = IrContextualTypeKey(IrTypeKey(setType)).wrapInProvider()

      if (collectionProviders.isEmpty()) {
        // SetFactory.empty() avoids allocating a builder and an empty result set.
        if (individualProviders.isEmpty()) {
          valueProviderSymbols.setFactoryEmptyFunction?.let { empty ->
            return@with irInvoke(
              callee = empty,
              typeHint = empty.owner.returnType.rawType().typeWith(elementType),
              typeArgs = listOf(elementType),
            )
          }
        }

        // SetFactory.singleton(p) skips the builder for one individual element. Runtimes
        // without a singleton helper, such as Dagger, fall through to the builder.
        val provider = individualProviders.singleOrNull()
        if (provider != null) {
          valueProviderSymbols.setFactorySingletonFunction?.let { singleton ->
            val argument =
              parentGenerator.generateSetProvider(provider, providerClass, fieldInitKey)
            val instance =
              irInvoke(
                callee = singleton,
                typeHint = singleton.owner.returnType.rawType().typeWith(elementType),
                typeArgs = listOf(elementType),
                args = listOf(argument),
              )
            return@with with(metroSymbols.providerTypeConverter) { instance.convertTo(resultKey) }
          }
        }
      }

      return irBlock(resultType = resultType) {
        // SetFactory.builder<T>(individualCount, collectionCount)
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

        // Keep addProvider and addCollectionProvider calls in order across chunk boundaries.
        val providers = individualProviders + collectionProviders
        emitEntries(builder, providers) { generator, target, provider ->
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
            args = listOf(generator.generateSetProvider(provider, providerClass, fieldInitKey)),
          )
        }

        // Only the caller finishes the shared builder with builder.build().
        val instance =
          irInvoke(
            dispatchReceiver = irGet(builder),
            callee = valueProviderSymbols.setFactoryBuilderBuildFunction,
            typeHint = resultType,
          )
        +with(metroSymbols.providerTypeConverter) { instance.convertTo(resultKey) }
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
        val builder = MapFactory.builder<Int, Int>(2)
        builder.put(1, FileSystemModule_Companion_ProvideMapInt1Factory.create())
        builder.put(2, provideMapInt2Provider)
        builder.build()

        val providerBuilder = MapProviderFactory.builder<Int, Int>(2)
        providerBuilder.put(1, FileSystemModule_Companion_ProvideMapInt1Factory.create())
        providerBuilder.put(2, provideMapInt2Provider)
        providerBuilder.build()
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
          (valueWrappedType as WrappedType.Provider<*>).providerType == MetroIds.ClassIds.function0
      val isJsSuspendFunctionValue =
        valueIsWrappedInSuspendProvider &&
          (valueWrappedType as WrappedType.SuspendProvider<*>).providerType ==
            MetroIds.ClassIds.suspendFunction0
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

      // MapLazyFactory and MapProviderLazyFactory accept Provider<V> for the canonical V.
      // They wrap it in Lazy<V> or Provider<Lazy<V>> when building the requested map.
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
       The entry count, access type and value wrapper determine which code we generate.

                                  ┌───────────────┐
                                  │ Empty map?    │
                                  └───────┬───────┘
                      Yes ┌───────────────┴──────────────┐ No
                          ▼                              ▼
                   ┌─────────────┐               ┌─────────────┐
                   │ Access type │               │ Access type │
                   └──────┬──────┘               └──────┬──────┘
                 INSTANCE │ PROVIDER           INSTANCE │ PROVIDER
                   ┌──────┴──────┐               ┌──────┴────────┐
                   ▼             ▼               ▼               ▼
              emptyMap()   Map*Factory       buildMap()     Map*Factory
                             .empty()            │          .singleton()
                            or builder(0)        │          or builder(n)
                                                 │               │
                                                 └───────┬───────┘
                                                         ▼
                                              Inline or chunked puts
                                              for the builder paths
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

      if (accessType == AccessType.INSTANCE) {
        // A direct buildMap needs the requested value type at each put.
        // - Lazy<V> uses DoubleCheck.lazy(provider).
        // - Provider<Lazy<V>> uses Provider { lazy(provider) }.
        // - SuspendProvider<V> requests the suspend provider directly.
        // - V and Provider<V> retain the original value key and access type.
        val needsLazyWrap = valueIsWrappedInLazy || valueIsProviderLazy
        val entryKey =
          if (needsLazyWrap) {
            // Both lazy forms start from the framework's provider of the canonical value.
            canonicalValueContextKey.wrapInProvider(
              valueProviderSymbols.canonicalProviderType.owner,
            )
          } else {
            originalValueContextKey
          }
        val entryAccess =
          when {
            needsLazyWrap || valueIsWrappedInProvider -> AccessType.PROVIDER
            valueIsWrappedInSuspendProvider -> AccessType.SUSPEND_PROVIDER
            else -> AccessType.INSTANCE
          }
        val lazyTarget = originalValueContextKey.takeIf { needsLazyWrap }
        // buildMap(size) { put(key, value) ... }
        val map =
          buildCollection(
            callee = metroSymbols.buildMapWithCapacity,
            resultType = irBuiltIns.mapClass.typeWith(keyType, originalValueType),
            builderType = irBuiltIns.mutableMapClass.typeWith(keyType, originalValueType),
            typeArgs = listOf(keyType, originalValueType),
            capacity = irInt(sourceBindings.size),
          ) { builder ->
            emitEntries(builder, sourceBindings) { generator, target, source ->
              +irInvoke(
                dispatchReceiver = irGet(target),
                callee = metroSymbols.mutableMapPut.symbol,
                typeHint = originalValueType.makeNullable(),
                args = generator.mapEntry(source, entryKey, entryAccess, fieldInitKey, lazyTarget),
              )
            }
          }

        // Direct multibinding getters bypass GraphExpressionGenerator's construction hooks.
        // Trace the aggregate Map getter here.
        return maybeTraceDirectExpression(map, contextualTypeKey, binding.diagnosticTypeName)
      }

      // Select the factory by the requested value wrapper.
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
      // XxxFactory.singleton(key, provider) skips the builder for a single entry. Runtimes
      // without a singleton helper, such as Dagger, fall through to the builder.
      val singleton =
        if (sourceBindings.size == 1) {
          factory.singletonFunction
        } else {
          null
        }

      // The factory handles lazy wrapping. Match the provider type accepted by singleton or put.
      val entryFunction = singleton ?: factory.builderPutFunction
      val entryKey =
        if (valueIsWrappedInSuspendProvider) {
          // MapSuspendProviderFactory.singleton and Builder.put take SuspendProvider<V> directly.
          canonicalValueContextKey.wrapInSuspendProvider()
        } else {
          // Other factories take a provider of the canonical V in their framework's provider type.
          val providerType = entryFunction.owner.nonDispatchParameters[1].type.rawType()
          canonicalValueContextKey.wrapInProvider(providerType)
        }
      val entryAccess =
        if (valueIsWrappedInSuspendProvider) {
          AccessType.SUSPEND_PROVIDER
        } else {
          AccessType.PROVIDER
        }

      val typeArgs = listOf(keyType, valueType)
      val instance =
        if (singleton != null) {
          irInvoke(
            callee = singleton,
            typeArgs = typeArgs,
            args =
              parentGenerator.mapEntry(
                sourceBindings.single(),
                entryKey,
                entryAccess,
                fieldInitKey,
              ),
          )
        } else {
          val resultType =
            valueProviderSymbols.canonicalProviderType.typeWithArguments(
              mapProviderType.requireSimpleType().arguments,
            )

          irBlock(resultType = resultType) {
            // MapFactory.builder<K, V>(size) or the corresponding wrapped-value factory.
            val builder =
              createAndAddTemporaryVariable(
                irInvoke(
                  callee = factory.builderFunction,
                  typeArgs = typeArgs,
                  typeHint = factory.builderClass.typeWith(keyType, valueType),
                  args = listOf(irInt(size)),
                ),
                nameHint = "builder",
              )

            // Each source is one @IntoMap entry, even when its value type is itself a Map.
            emitEntries(builder, sourceBindings) { generator, target, source ->
              +irInvoke(
                dispatchReceiver = irGet(target),
                callee = entryFunction,
                typeHint = target.type,
                args = generator.mapEntry(source, entryKey, entryAccess, fieldInitKey),
              )
            }

            // Finish the shared builder once after all the put calls.
            +irInvoke(
              dispatchReceiver = irGet(builder),
              callee = factory.builderBuildFunction,
              typeHint = resultType,
            )
          }
        }

      // Both singleton and build return a provider. Adapt its map values and provider framework.
      val providerInstance =
        with(metroSymbols.providerTypeConverter) {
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
  private fun GraphExpressionGenerator.mapEntry(
    source: IrBinding,
    entryKey: IrContextualTypeKey,
    accessType: AccessType,
    fieldInitKey: IrTypeKey?,
    lazyTarget: IrContextualTypeKey? = null,
  ): List<IrExpression> {
    val key = generateMapKeyLiteral(source)
    // Keep the requested value wrappers and resolve this entry by its own key.
    val contextKey = entryKey.withIrTypeKey(source.typeKey)
    val argument = generateBindingCode(source, contextKey, accessType, fieldInitKey)
    if (accessType == AccessType.INSTANCE) {
      return listOf(key, argument)
    }

    // Rebuild the requested provider spelling at the map value boundary. This is required
    // for suspend function values on JS, where SuspendProvider is not itself callable.
    val provider =
      scope.typeAsProviderArgument(
        contextKey = contextKey,
        bindingCode = argument,
        isAssisted = false,
        isGraphInstance = false,
        actualAccess = accessType,
      )
    val value =
      when {
        lazyTarget == null -> provider
        lazyTarget.wrappedType is WrappedType.Lazy -> {
          // Convert Provider<V> to the requested Lazy<V>, such as Kotlin Lazy or dagger.Lazy.
          with(metroSymbols.providerTypeConverter) { provider.convertTo(lazyTarget) }
        }

        else -> {
          // Provider<Lazy<V>> creates a fresh lazy on each provider call.
          scope.typeAsProviderArgument(
            contextKey = lazyTarget,
            bindingCode = provider,
            isAssisted = false,
            isGraphInstance = false,
            actualAccess = AccessType.PROVIDER,
          )
        }
      }

    return listOf(key, value)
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
