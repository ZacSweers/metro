// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.expressions

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MetroDeclarations
import dev.zacsweers.metro.compiler.ir.ParentContext
import dev.zacsweers.metro.compiler.ir.ProviderFactory
import dev.zacsweers.metro.compiler.ir.asCanonicalProviderKey
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.classMapSource
import dev.zacsweers.metro.compiler.ir.convertKClassMapToClassMap
import dev.zacsweers.metro.compiler.ir.createAndAddTemporaryVariable
import dev.zacsweers.metro.compiler.ir.graph.BindingProperty
import dev.zacsweers.metro.compiler.ir.graph.BindingPropertyContext
import dev.zacsweers.metro.compiler.ir.graph.GraphMetadataReporter
import dev.zacsweers.metro.compiler.ir.graph.GraphNode
import dev.zacsweers.metro.compiler.ir.graph.GraphSuspendFactoryGenerator
import dev.zacsweers.metro.compiler.ir.graph.IrBinding
import dev.zacsweers.metro.compiler.ir.graph.IrBindingGraph
import dev.zacsweers.metro.compiler.ir.graph.IrGraphExtensionGenerator
import dev.zacsweers.metro.compiler.ir.graph.checkAccessorRunsInit
import dev.zacsweers.metro.compiler.ir.graph.generatedGraphExtensionData
import dev.zacsweers.metro.compiler.ir.graph.irInitializedGraph
import dev.zacsweers.metro.compiler.ir.graph.sharding.ShardExpressionContext
import dev.zacsweers.metro.compiler.ir.irGetProperty
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.lookupClass
import dev.zacsweers.metro.compiler.ir.metroFunctionOf
import dev.zacsweers.metro.compiler.ir.parameters.Parameter
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import dev.zacsweers.metro.compiler.ir.parameters.wrapInProvider as wrapTypeInProvider
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.requireSimpleFunction
import dev.zacsweers.metro.compiler.ir.toIrType
import dev.zacsweers.metro.compiler.ir.typeAsProviderArgument
import dev.zacsweers.metro.compiler.letIf
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.tracing.TraceScope
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.builders.parent
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.allParameters
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.isSuspend
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.superClass
import org.jetbrains.kotlin.name.Name

internal class GraphExpressionGenerator
private constructor(
  factory: Factory,
  context: IrMetroContext,
  traceScope: TraceScope,
  private val node: GraphNode.Local,
  override val thisReceiver: IrValueParameter,
  private val bindingPropertyContext: BindingPropertyContext,
  override val bindingGraph: IrBindingGraph,
  private val metroDeclarations: MetroDeclarations,
  private val graphExtensionGenerator: IrGraphExtensionGenerator,
  private val codegenStats: GraphMetadataReporter.CodegenStats?,
  private val bindingExpressionDecorator: BindingExpressionDecorator,
  /**
   * For extension graphs, maps ancestor graph type key -> list of properties to chain through. Used
   * to access ancestor bindings in non-shard context.
   */
  private val ancestorGraphProperties: Map<IrTypeKey, List<IrProperty>>,
  /** Optional context for generating expressions inside a shard. */
  private val shardContext: ShardExpressionContext?,
  private val traceContextProperty: IrProperty?,
  private val suspendFactoryGenerator: GraphSuspendFactoryGenerator,
) :
  BindingExpressionGenerator<IrBinding>(
    context,
    traceScope,
    bindingExpressionDecorator.forGraph(
      GraphBindingExpressionScope(
        GraphTraceContextAccessor(
          context = context,
          thisReceiver = thisReceiver,
          traceContextProperty = traceContextProperty,
          shardContext = shardContext,
        ),
      ),
    ),
  ) {

  class Factory(
    /** Declares a multibinding helper for code in a class, given how many additions it holds. */
    val newMultibindingChunk: (IrClass, Int) -> IrSimpleFunction,
    private val context: IrMetroContext,
    private val traceScope: TraceScope,
    val node: GraphNode.Local,
    val bindingPropertyContext: BindingPropertyContext,
    private val bindingGraph: IrBindingGraph,
    private val metroDeclarations: MetroDeclarations,
    private val graphExtensionGenerator: IrGraphExtensionGenerator,
    private val codegenStats: GraphMetadataReporter.CodegenStats?,
    private val bindingExpressionDecorator: BindingExpressionDecorator,
    /**
     * For extension graphs, maps ancestor graph type key -> list of properties to chain through.
     * Used to access ancestor bindings in non-shard context.
     */
    private val ancestorGraphProperties: Map<IrTypeKey, List<IrProperty>>,
    private val traceContextProperty: IrProperty?,
    private val suspendFactoryGenerator: GraphSuspendFactoryGenerator,
  ) {
    fun create(
      thisReceiver: IrValueParameter,
      shardContext: ShardExpressionContext? = null,
    ): GraphExpressionGenerator {
      return GraphExpressionGenerator(
        factory = this,
        context = context,
        node = node,
        thisReceiver = thisReceiver,
        bindingPropertyContext = bindingPropertyContext,
        bindingGraph = bindingGraph,
        metroDeclarations = metroDeclarations,
        graphExtensionGenerator = graphExtensionGenerator,
        codegenStats = codegenStats,
        bindingExpressionDecorator = bindingExpressionDecorator,
        traceScope = traceScope,
        ancestorGraphProperties = ancestorGraphProperties,
        shardContext = shardContext,
        traceContextProperty = traceContextProperty,
        suspendFactoryGenerator = suspendFactoryGenerator,
      )
    }
  }

  private val wrappedTypeGenerators = listOf(IrOptionalExpressionGenerator).associateBy { it.key }
  private val multibindingExpressionGenerator by irLazy {
    MultibindingExpressionGenerator(this, factory, shardContext)
  }

  /** Resolves the existing graph binding for AndroidX's tracer input. */
  context(scope: IrBuilderWithScope)
  override fun generateTracerBindingCode(): IrExpression {
    val tracer = metroSymbols.tracer!!
    val tracerTypeKey = IrTypeKey(tracer.defaultType)
    val tracerBinding =
      bindingGraph.findBinding(tracerTypeKey)
        ?: reportCompilerBug(
          "Runtime tracing reached IR without an androidx.tracing.Tracer graph input.",
        )
    return generateBindingCode(
      tracerBinding,
      tracerBinding.contextualTypeKey,
      AccessType.INSTANCE,
      null,
    )
  }

  context(scope: IrBuilderWithScope)
  override fun generateBindingCode(
    binding: IrBinding,
    contextualTypeKey: IrContextualTypeKey,
    accessType: AccessType,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    with(scope) {
      if (binding is IrBinding.Absent) {
        reportCompilerBug(
          "Absent bindings need to be checked prior to generateBindingCode(). ${binding.typeKey} missing.",
        )
      }

      if (
        accessType != AccessType.INSTANCE &&
          binding is IrBinding.ConstructorInjected &&
          binding.isAssisted
      ) {
        // Should be caught in FIR
        reportCompilerBug("Assisted inject factories should only be accessed as instances")
      }

      val exactGraphDependencyRequest =
        binding is IrBinding.GraphDependency && binding.canPassThrough(contextualTypeKey)
      val canReadConvertedProvider =
        accessType == AccessType.PROVIDER && fieldInitKey != binding.typeKey
      val needsConvertedProvider =
        canReadConvertedProvider &&
          metroSymbols.providerTypeConverter.needsCachedConversion(contextualTypeKey)
      if (needsConvertedProvider && !exactGraphDependencyRequest) {
        val convertedProperty = bindingPropertyContext.get(contextualTypeKey)
        if (convertedProperty?.storedKey == contextualTypeKey) {
          return generatePropertyAccess(convertedProperty)
        }
      }
      if (!exactGraphDependencyRequest) {
        // Graph expressions operate on one canonical Metro Provider/SuspendProvider layer. The
        // complete consumer wrapper stack is reconstructed by typeAsProviderArgument.
        val storageContextKey =
          when (accessType) {
            AccessType.INSTANCE -> contextualTypeKey.canonicalize()
            AccessType.PROVIDER ->
              contextualTypeKey.asCanonicalProviderKey(usesSuspendProvider = false)
            AccessType.SUSPEND_PROVIDER ->
              contextualTypeKey.asCanonicalProviderKey(usesSuspendProvider = true)
          }
        if (storageContextKey != contextualTypeKey) {
          return generateBindingCode(binding, storageContextKey, accessType, fieldInitKey)
        }
      }

      val bindingKind = binding.diagnosticTypeName
      // The graph's own instance is always the receiver. A cached provider for it shouldn't be
      // unwrapped to get there.
      val isGraphInstanceRequest =
        binding is BoundInstance &&
          binding.typeKey == node.typeKey &&
          accessType == AccessType.INSTANCE
      // If we're initializing the field for this key, don't ever try to reach for an existing
      // provider for it.
      // This is important for cases like DelegateFactory and breaking cycles.
      val canUseBindingProperty =
        !exactGraphDependencyRequest && (fieldInitKey == null || fieldInitKey != binding.typeKey)
      if (canUseBindingProperty && !isGraphInstanceRequest) {
        bindingPropertyContext.get(contextualTypeKey)?.let { bindingProperty ->
          val storedKey = bindingProperty.storedKey
          val actual =
            when {
              storedKey.isWrappedInSuspendProvider -> AccessType.SUSPEND_PROVIDER
              storedKey.isWrappedInProvider -> AccessType.PROVIDER
              else -> AccessType.INSTANCE
            }

          val providerOrigin =
            if (storedKey.isWrappedInProvider || storedKey.isWrappedInSuspendProvider) {
              ProviderExpressionOrigin.ProviderProperty
            } else {
              ProviderExpressionOrigin.NewExpression
            }
          return withBindingPropertyAccess(bindingProperty, accessType) { propertyAccess ->
            propertyAccess.toTargetType(
              actual = actual,
              requested = accessType,
              contextualTypeKey = contextualTypeKey,
              allowPropertyGetter = fieldInitKey == null,
              // A reused parent getter must build a new value on each provider invocation.
              useInstanceFactory = bindingProperty.ownerGraphKey == null,
              bindingKind = bindingKind,
              providerOrigin = providerOrigin,
            )
          }
        }
      }

      return when (binding) {
        is ConstructorInjected ->
          generateConstructorInjectedCode(
            binding,
            contextualTypeKey,
            accessType,
            fieldInitKey,
            bindingKind,
          )
        is CustomWrapper ->
          generateCustomWrapperCode(binding, contextualTypeKey, fieldInitKey, bindingKind)
        is ObjectClass -> generateObjectClassCode(binding, contextualTypeKey, bindingKind)
        is Alias -> generateAliasCode(binding, contextualTypeKey, accessType, fieldInitKey)
        is Provided ->
          generateProvidedCode(binding, contextualTypeKey, accessType, fieldInitKey, bindingKind)
        is AssistedFactory ->
          generateAssistedFactoryCode(binding, contextualTypeKey, fieldInitKey, bindingKind)
        is Multibinding ->
          generateMultibindingCode(binding, contextualTypeKey, accessType, fieldInitKey)
        is MembersInjected ->
          generateMembersInjectedCode(binding, contextualTypeKey, fieldInitKey, bindingKind)
        is Absent -> generateAbsentCode(binding)
        is BoundInstance ->
          generateBoundInstanceCode(binding, contextualTypeKey, accessType, bindingKind)
        is GraphExtension -> generateGraphExtensionCode(binding, contextualTypeKey, bindingKind)
        is GraphExtensionFactory ->
          generateGraphExtensionFactoryCode(binding, contextualTypeKey, bindingKind)
        is GraphDependency ->
          generateGraphDependencyCode(binding, contextualTypeKey, accessType, bindingKind)
      }
    }

  context(scope: IrBuilderWithScope)
  private fun generateConstructorInjectedCode(
    binding: IrBinding.ConstructorInjected,
    contextualTypeKey: IrContextualTypeKey,
    accessType: AccessType,
    fieldInitKey: IrTypeKey?,
    bindingKind: String,
  ): IrExpression =
    with(scope) {
      val classFactory = binding.classFactory
      val isAssistedInject = binding.isAssisted
      // Optimization: Skip factory instantiation when possible
      val canBypassFactory = accessType == AccessType.INSTANCE && binding.canBypassFactory()

      if (
        accessType == AccessType.SUSPEND_PROVIDER &&
          !isAssistedInject &&
          bindingGraph.isTransitivelySuspend(binding.typeKey)
      ) {
        // Transitively-suspend constructor-injected binding requested as a
        // SuspendProvider<T>. Its per-class factory is a plain Factory<T> and can't hold
        // SuspendProvider deps, so generate an IR-only nested SuspendFactory in the graph.
        return generateNestedSuspendFactoryCall(binding, contextualTypeKey, fieldInitKey)
      }

      if (canBypassFactory) {
        if (classFactory.supportsDirectInvocation(node.metroGraphOrFail)) {
          codegenStats?.run { classConstructorDirectInvocations++ }
          // Call constructor directly
          val targetConstructor = classFactory.targetConstructor!!
          val targetType = binding.typeKey.type
          val typeArguments =
            targetType.expectAsOrNull<IrSimpleType>()?.arguments.orEmpty().map {
              it.typeOrFail
            }
          val directExpr =
            irCallConstructor(
                targetConstructor.symbol,
                typeArguments,
              )
              .apply {
                type = targetType
                val args =
                  generateBindingArguments(
                    targetParams = classFactory.targetFunctionParameters,
                    function = targetConstructor,
                    binding = binding,
                    fieldInitKey = fieldInitKey,
                  )
                for ((i, arg) in args.withIndex()) {
                  if (arg == null) continue
                  arguments[i] = arg
                }
              }
          maybeTraceDirectExpression(
              directExpr,
              contextualTypeKey,
              bindingKind,
              isSuspend = bindingGraph.isTransitivelySuspend(binding.typeKey),
            )
            .toTargetType(
              actual = AccessType.INSTANCE,
              contextualTypeKey = contextualTypeKey,
              bindingKind = bindingKind,
            )
        } else {
          codegenStats?.run { classConstructorNewInstanceCalls++ }
          // Constructor isn't public - call newInstance() on the factory object instead
          // Example_Factory.newInstance(...)
          val directExpr =
            classFactory.invokeNewInstanceExpression(
              binding.typeKey,
              MetroIds.Names.newInstance,
            ) { newInstanceFunction, parameters ->
              generateBindingArguments(
                targetParams = parameters,
                function = newInstanceFunction,
                binding = binding,
                fieldInitKey = null,
              )
            }
          maybeTraceDirectExpression(
              directExpr,
              contextualTypeKey,
              bindingKind,
              isSuspend = bindingGraph.isTransitivelySuspend(binding.typeKey),
            )
            .toTargetType(
              actual = AccessType.INSTANCE,
              contextualTypeKey = contextualTypeKey,
              bindingKind = bindingKind,
            )
        }
      } else {
        // Example_Factory.create(...)
        classFactory
          .invokeCreateExpression(binding.typeKey) { createFunction, parameters ->
            generateBindingArguments(
              targetParams = parameters,
              function = createFunction,
              binding = binding,
              fieldInitKey = null,
            )
          }
          .let { factoryInstance ->
            if (isAssistedInject) {
              return@let factoryInstance
            }

            val providerType = binding.typeKey.type.wrapTypeInProvider(metroSymbols.metroProvider)
            factoryInstance.toTargetType(
              actual = AccessType.PROVIDER,
              contextualTypeKey = contextualTypeKey,
              bindingKind = bindingKind,
              providerType = providerType,
            )
          }
      }
    }

  context(scope: IrBuilderWithScope)
  private fun generateCustomWrapperCode(
    binding: IrBinding.CustomWrapper,
    contextualTypeKey: IrContextualTypeKey,
    fieldInitKey: IrTypeKey?,
    bindingKind: String,
  ): IrExpression =
    with(scope) {
      val generator =
        wrappedTypeGenerators[binding.wrapperKey]
          ?: reportCompilerBug("No generator found for wrapper key: ${binding.wrapperKey}")

      val delegateBinding = bindingGraph.findBinding(binding.wrappedContextKey.typeKey)
      val isAbsentInGraph = delegateBinding == null
      val wrappedInstance =
        if (!isAbsentInGraph) {
          generateBindingCode(
            delegateBinding,
            binding.wrappedContextKey,
            accessType = AccessType.INSTANCE,
            fieldInitKey = fieldInitKey,
          )
        } else if (binding.allowsAbsent) {
          null
        } else {
          reportCompilerBug("No delegate binding for wrapped type ${binding.typeKey}!")
        }
      generator
        .generate(binding, wrappedInstance)
        .toTargetType(
          actual = AccessType.INSTANCE,
          contextualTypeKey = contextualTypeKey,
          // A present value must be computed on each call, so it needs a lambda. An absent one
          // is a constant that an InstanceFactory can hold.
          useInstanceFactory = wrappedInstance == null,
          bindingKind = bindingKind,
        )
    }

  context(scope: IrBuilderWithScope)
  private fun generateObjectClassCode(
    binding: IrBinding.ObjectClass,
    contextualTypeKey: IrContextualTypeKey,
    bindingKind: String,
  ): IrExpression =
    with(scope) {
      irGetObject(binding.type.symbol)
        .toTargetType(
          actual = AccessType.INSTANCE,
          contextualTypeKey = contextualTypeKey,
          bindingKind = bindingKind,
        )
    }

  context(scope: IrBuilderWithScope)
  private fun generateAliasCode(
    binding: IrBinding.Alias,
    contextualTypeKey: IrContextualTypeKey,
    accessType: AccessType,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    with(scope) {
      // TODO cache the aliases (or retrieve from binding property collector?)
      // For binds functions, just use the backing type
      val aliasedBinding = binding.aliasedBinding(bindingGraph)
      check(aliasedBinding != binding) { "Aliased binding aliases itself" }
      if (binding.kotlinClassMap == null) {
        generateBindingCode(
          aliasedBinding,
          contextualTypeKey = contextualTypeKey.withIrTypeKey(aliasedBinding.typeKey),
          accessType = accessType,
          fieldInitKey = fieldInitKey,
        )
      } else {
        val requested = contextualTypeKey.canonicalize()
        val sourceKey = requested.classMapSource(binding.aliasedType)
        val source =
          generateBindingCode(aliasedBinding, sourceKey, AccessType.INSTANCE, fieldInitKey)
        convertKClassMapToClassMap(source, requested)
          .toTargetType(
            contextualTypeKey = contextualTypeKey,
            actual = AccessType.INSTANCE,
            requested = accessType,
            useInstanceFactory = false,
          )
      }
    }

  context(scope: IrBuilderWithScope)
  private fun generateProvidedCode(
    binding: IrBinding.Provided,
    contextualTypeKey: IrContextualTypeKey,
    accessType: AccessType,
    fieldInitKey: IrTypeKey?,
    bindingKind: String,
  ): IrExpression =
    with(scope) {
      val providerFactory =
        metroDeclarations.lookupProviderFactory(binding)
          ?: reportCompilerBug(
            "No factory found for Provided binding ${binding.typeKey}. This is likely a bug in the Metro compiler, please report it to the issue tracker.",
          )

      if (options.enableProviderInlining) {
        val inlinedValue = providerFactory.inlinedValue
        if (inlinedValue != null) {
          // Object, enum, and class-literal values remain inlineable for direct instance
          // access. Provider access uses the generated factory so evaluating the provider is
          // what resolves the class reference.
          val canInlineAccess =
            accessType == AccessType.INSTANCE || inlinedValue.canInlineProviderAccess
          if (canInlineAccess) {
            // Materialization can fail if the value references a class that isn't resolvable
            // in this compilation (e.g. an object from an implementation dependency of the
            // providing module). In that case, fall through to the standard factory paths
            // below.
            val materialized = inlinedValue.materialize(binding.typeKey.type)
            if (materialized != null) {
              codegenStats?.run { providerInlines++ }
              return materialized.toTargetType(
                actual = AccessType.INSTANCE,
                contextualTypeKey = contextualTypeKey,
                bindingKind = bindingKind,
              )
            }
            codegenStats?.run { providerInlineUnavailableValue++ }
          } else {
            codegenStats?.run { providerInlineDeferredAccess++ }
          }
        }
      }

      // Optimization: Skip factory instantiation when we don't need a provider instance.
      // This applies when accessType is INSTANCE and the providerFactory supports direct
      // invocation.
      val requestsInstance = accessType == AccessType.INSTANCE

      // Suspend bindings requested as a SuspendProvider also bypass the factory. Their factory
      // implements SuspendFactory<T>. The graph calls the provider directly and wraps that
      // call in a SuspendProvider lambda.
      val requestsSuspendProvider = accessType == AccessType.SUSPEND_PROVIDER
      val callsSuspendProviderDirectly = binding.isSuspend && requestsSuspendProvider

      // Reified providers have no usable factory, so the graph calls them directly for every
      // access type. Provider access wraps that call in a lambda.
      val isReifiedProvider = providerFactory is ProviderFactory.Metro && providerFactory.isReified

      // Non-suspend @Provides that transitively depends on suspend bindings. Its factory is a
      // plain Factory<T> whose ctor can't hold SuspendProvider deps.
      val isTransitivelySuspend = bindingGraph.isTransitivelySuspend(binding.typeKey)
      val needsNestedSuspendFactory =
        requestsSuspendProvider && !binding.isSuspend && isTransitivelySuspend

      val alwaysCallsDirectly = callsSuspendProviderDirectly || isReifiedProvider
      val canBypassFactory = requestsInstance || alwaysCallsDirectly

      // A reified provider requested as a provider holds its dependency providers in temporary
      // variables, so the wrapping lambda doesn't capture the graph.
      val wrapsReifiedCallInProvider = isReifiedProvider && accessType == AccessType.PROVIDER
      if (wrapsReifiedCallInProvider) {
        val heldCall =
          generateReifiedProviderWithHeldDependencies(
            binding = binding,
            providerFactory = providerFactory,
            contextualTypeKey = contextualTypeKey,
            fieldInitKey = fieldInitKey,
            bindingKind = bindingKind,
          )
        if (heldCall != null) {
          return heldCall
        }
      }

      // A suspend provider requested as a SuspendProvider holds its dependency providers in
      // temporary variables, so the wrapping lambda doesn't capture the graph.
      val wrapsSuspendCallInProvider = callsSuspendProviderDirectly && canBypassFactory
      if (wrapsSuspendCallInProvider) {
        val heldCall =
          generateSuspendProviderWithHeldDependencies(
            binding = binding,
            providerFactory = providerFactory,
            contextualTypeKey = contextualTypeKey,
            fieldInitKey = fieldInitKey,
            bindingKind = bindingKind,
          )
        if (heldCall != null) {
          return heldCall
        }
      }

      if (needsNestedSuspendFactory) {
        // Generate an IR-only nested SuspendFactory in the graph instead. It calls the
        // provider directly, so this works for reified providers too.
        return generateNestedSuspendFactoryCall(binding, contextualTypeKey, fieldInitKey)
      } else if (canBypassFactory) {
        val providerFunction = providerFactory.function

        // Use binding.parameters instead of providerFactory.parameters because the binding
        // may have type-substituted parameters (e.g., for generic binding containers included
        // with concrete type args), while the providerFactory from the transformer cache
        // still has unsubstituted type parameters.
        val targetParams = binding.parameters

        // If we need a dispatch receiver but couldn't get one, fall back to factory
        if (providerFactory.supportsDirectInvocation(node.metroGraphOrFail)) {
          codegenStats?.run { providerDirectInvocations++ }

          // Call the provider function directly
          val realFunction =
            providerFactory.realDeclaration?.expectAsOrNull<IrFunction>() ?: providerFunction

          val args =
            generateBindingArguments(
              targetParams = targetParams,
              function = realFunction,
              binding = binding,
              fieldInitKey = fieldInitKey,
            )

          val directExpr: IrExpression =
            irInvoke(
              callee = realFunction.symbol,
              args = args,
              typeHint = binding.typeKey.type,
              typeArgs = providerFactory.directCallTypeArguments(realFunction),
            )

          directExpr
            .letIf(accessType == AccessType.INSTANCE) {
              maybeTraceDirectExpression(
                it,
                contextualTypeKey,
                bindingKind,
                isSuspend = isTransitivelySuspend,
              )
            }
            .toTargetType(
              actual = AccessType.INSTANCE,
              contextualTypeKey = contextualTypeKey,
              // Each provider call must run the provider again.
              useInstanceFactory = false,
              bindingKind = bindingKind,
            )
        } else {
          codegenStats?.run { providerNewInstanceCalls++ }

          // Function isn't public - call factory's static newInstance() method instead
          val directExpr =
            providerFactory.invokeNewInstanceExpression(
              binding.typeKey,
              providerFactory.newInstanceName,
            ) { newInstanceFunction, params ->
              generateBindingArguments(
                targetParams = params,
                function = newInstanceFunction,
                binding = binding,
                fieldInitKey = fieldInitKey,
              )
            }

          directExpr
            .letIf(accessType == AccessType.INSTANCE) {
              maybeTraceDirectExpression(
                it,
                contextualTypeKey,
                bindingKind,
                isSuspend = isTransitivelySuspend,
              )
            }
            .toTargetType(
              actual = AccessType.INSTANCE,
              contextualTypeKey = contextualTypeKey,
              // Each provider call must run the provider again.
              useInstanceFactory = false,
              bindingKind = bindingKind,
            )
        }
      } else {
        // Invoke its factory's create() function
        val factoryProvider =
          providerFactory.invokeCreateExpression(binding.typeKey) { createFunction, params ->
            generateBindingArguments(
              targetParams = params,
              function = createFunction,
              binding = binding,
              fieldInitKey = fieldInitKey,
            )
          }

        if (providerFactory is ProviderFactory.Metro) {
          val providerType = binding.typeKey.type.wrapTypeInProvider(metroSymbols.metroProvider)
          factoryProvider.toTargetType(
            actual = AccessType.PROVIDER,
            contextualTypeKey = contextualTypeKey,
            bindingKind = bindingKind,
            providerType = providerType,
          )
        } else {
          factoryProvider.toTargetType(
            actual = AccessType.PROVIDER,
            contextualTypeKey = contextualTypeKey,
            bindingKind = bindingKind,
          )
        }
      }
    }

  context(scope: IrBuilderWithScope)
  private fun generateAssistedFactoryCode(
    binding: IrBinding.AssistedFactory,
    contextualTypeKey: IrContextualTypeKey,
    fieldInitKey: IrTypeKey?,
    bindingKind: String,
  ): IrExpression =
    with(scope) {
      // The target binding is stored directly on the Assisted binding (not in the graph)
      val targetBinding = binding.targetBinding

      val targetConsumesSuspend =
        targetBinding.parameters.nonDispatchParameters.any { param ->
          !param.isAssisted && bindingGraph.dependencyRequiresSuspend(param.contextualTypeKey)
        }
      if (targetConsumesSuspend) {
        // The shared per-class Impl delegates to the target's plain Factory<T>, which can't
        // hold suspend deps. Generate an IR-only nested impl that holds the deps directly and
        // awaits them in its suspend SAM override. Validation guarantees the SAM is suspend.
        return generateNestedAssistedImplCall(binding, contextualTypeKey, fieldInitKey)
      }

      // Example9_Factory_Impl.create(example9Provider);
      val factoryImpl = metroDeclarations.findAssistedFactoryImpl(binding.type)

      // Assisted-inject factories don't implement Provider.
      // The target binding is not an independent graph binding — it's an implementation
      // detail of the factory. In shard contexts, all properties are FIELD-backed and
      // eagerly initialized, but the shared target property is always appended at the
      // end of the init order. Accessing it from a factory's field init would hit an
      // uninitialized property (same-shard) or require cross-shard graph access (which
      // creates circular shard init dependencies). Generate inline in shard contexts.
      // In non-shard contexts, factory properties are getter-backed (lazily evaluated),
      // so the shared target property is safely initialized by access time.
      val effectiveFieldInitKey =
        if (shardContext != null) {
          targetBinding.typeKey
        } else {
          fieldInitKey
        }
      val delegateFactory =
        generateBindingCode(
          targetBinding,
          contextualTypeKey = targetBinding.contextualTypeKey,
          accessType = AccessType.INSTANCE,
          fieldInitKey = effectiveFieldInitKey,
        )

      val factoryProvider =
        with(factoryImpl) { invokeCreate(delegateFactory, binding.typeKey.type) }

      factoryProvider.toTargetType(
        actual = AccessType.PROVIDER,
        contextualTypeKey = contextualTypeKey,
        bindingKind = bindingKind,
      )
    }

  context(scope: IrBuilderWithScope)
  private fun generateMultibindingCode(
    binding: IrBinding.Multibinding,
    contextualTypeKey: IrContextualTypeKey,
    accessType: AccessType,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    with(scope) {
      multibindingExpressionGenerator.generateBindingCode(
        binding,
        contextualTypeKey,
        accessType,
        fieldInitKey,
      )
    }

  context(scope: IrBuilderWithScope)
  private fun generateMembersInjectedCode(
    binding: IrBinding.MembersInjected,
    contextualTypeKey: IrContextualTypeKey,
    fieldInitKey: IrTypeKey?,
    bindingKind: String,
  ): IrExpression =
    with(scope) {
      val injectedClass = node.metroGraphOrFail.lookupClass(binding.targetClassId)!!.owner
      val injectedType =
        binding.typeKey.type.expectAsOrNull<IrSimpleType>()?.arguments?.firstOrNull()?.typeOrFail
          ?: injectedClass.defaultType
      val targetTypeKey = IrContextualTypeKey(IrTypeKey(injectedType, binding.typeKey.qualifier))

      // When looking for an injector, try the current class.
      // If the current class doesn't have one but the parent does have injections, traverse up
      // until we hit the first injector that does work and use that
      val injectorHelperOwner =
        generateSequence(injectedClass) { clazz ->
            clazz.superClass?.takeIf { it.hasAnnotation(MetroIds.ClassIds.HasMemberInjections) }
          }
          .firstNotNullOfOrNull { clazz ->
            metroDeclarations.findInjector(clazz)?.helperOwner
          }

      if (injectorHelperOwner == null) {
        // Return a noop
        val membersInjector =
          irInvoke(
            dispatchReceiver = irGetObject(metroSymbols.metroMembersInjectors),
            callee = metroSymbols.metroMembersInjectorsNoOp,
            typeArgs = listOf(injectedType),
          )
        expressionDecorator
          .decorateMembersInjectorExpression(
            membersInjector,
            targetTypeKey = targetTypeKey,
          )
          .toTargetType(
            actual = AccessType.INSTANCE,
            contextualTypeKey = contextualTypeKey,
            bindingKind = bindingKind,
          )
      } else {
        val createFunction = injectorHelperOwner.requireSimpleFunction(MetroIds.StringNames.CREATE)
        val args =
          generateBindingArguments(
            targetParams = binding.parameters,
            function = createFunction.owner,
            binding = binding,
            fieldInitKey = fieldInitKey,
          )

        // InjectableClass_MembersInjector.create(stringValueProvider,
        // exampleComponentProvider)
        val typeArguments =
          injectedType.expectAsOrNull<IrSimpleType>()?.arguments.orEmpty().map {
            it.typeOrFail
          }
        val membersInjector =
          irInvoke(
            callee = createFunction,
            typeHint = metroSymbols.metroMembersInjector.typeWith(injectedType),
            typeArgs = typeArguments,
            args = args,
          )
        expressionDecorator
          .decorateMembersInjectorExpression(
            membersInjector,
            targetTypeKey = targetTypeKey,
          )
          .toTargetType(
            actual = AccessType.INSTANCE,
            contextualTypeKey = contextualTypeKey,
            bindingKind = bindingKind,
          )
      }
    }

  context(scope: IrBuilderWithScope)
  private fun generateAbsentCode(
    binding: IrBinding.Absent,
  ): IrExpression =
    with(scope) {
      // Should never happen, this should be checked before function/constructor injections.
      reportCompilerBug("Unable to generate code for unexpected Absent binding: $binding")
    }

  context(scope: IrBuilderWithScope)
  private fun generateBoundInstanceCode(
    binding: IrBinding.BoundInstance,
    contextualTypeKey: IrContextualTypeKey,
    accessType: AccessType,
    bindingKind: String,
  ): IrExpression =
    with(scope) {
      // BoundInstance represents either:
      // 1. Self-binding (token == null): graph provides itself via thisReceiver
      // 2. Parent/ancestor graph binding (token != null): accessed via property chain
      // TODO sealed subtypes for self-bindings
      val instanceExpr =
        if (
          binding.token != null && binding.token.contextKey.typeKey == binding.token.ownerGraphKey
        ) {
          // An ancestor graph itself. Its instance is the end of the ancestor chain.
          ancestorGraphAccess(binding.token.ownerGraphKey)
        } else if (binding.token != null) {
          val parentContextKey = binding.contextualTypeKey
          // Check if the property is in the local context
          // If found locally, use simple property access; otherwise use resolveToken
          // to build the full property access chain through ancestors
          val localProperty = bindingPropertyContext.get(parentContextKey)
          if (localProperty != null) {
            generatePropertyAccess(
              localProperty.property,
              localProperty.shardProperty,
              localProperty.shardIndex,
            )
          } else {
            // Use resolveToken to build the property access chain through ancestors
            val propertyAccess = resolveToken(binding.token)
            propertyAccess.accessProperty(tokenAccessBase())
          }
        } else if (binding.typeKey == node.typeKey) {
          // Self-binding. The graph provides itself.
          graphInstanceAccess()
        } else {
          // Check if the property is in the local context (e.g., @Includes graph input
          // parameters that are stored as fields)
          val localProperty = bindingPropertyContext.get(binding.contextualTypeKey)
          if (localProperty != null) {
            generatePropertyAccess(
              localProperty.property,
              localProperty.shardProperty,
              localProperty.shardIndex,
            )
          } else {
            graphInstanceAccess()
          }
        }
      when (accessType) {
        INSTANCE -> instanceExpr
        PROVIDER,
        SUSPEND_PROVIDER -> {
          instanceExpr.toTargetType(
            actual = AccessType.INSTANCE,
            contextualTypeKey = contextualTypeKey,
            bindingKind = bindingKind,
          )
        }
      }
    }

  context(scope: IrBuilderWithScope)
  private fun generateGraphExtensionCode(
    binding: IrBinding.GraphExtension,
    contextualTypeKey: IrContextualTypeKey,
    bindingKind: String,
  ): IrExpression =
    with(scope) {
      // Generate graph extension instance
      val extensionImpl =
        graphExtensionGenerator.getOrBuildGraphExtensionImpl(
          binding.typeKey,
          node.sourceGraph,
          // The reportableDeclaration should be the accessor function
          metroFunctionOf(binding.reportableDeclaration as IrSimpleFunction),
        )

      if (options.enableGraphImplClassAsReturnType) {
        // This is probably not the right spot to change the return type, but the IrClass
        // implementation is not exposed otherwise.
        binding.accessor.returnType = extensionImpl.defaultType
      }

      checkAccessorRunsInit(extensionImpl, binding.accessor)
      val ctor = extensionImpl.primaryConstructor!!
      irCallConstructor(ctor.symbol, emptyList())
        .apply {
          // If this function has parameters, they're factory instance params and need to be
          // passed on
          val functionParams = binding.accessor.regularParameters

          // First param is always the parent graph (extension graphs are static nested classes)
          arguments[0] = irGet(thisReceiver)
          for (i in 0 until functionParams.size) {
            arguments[i + 1] = irGet(functionParams[i])
          }
        }
        .let { irInitializedGraph(extensionImpl, it, binding.accessor.isSuspend) }
        .toTargetType(
          actual = AccessType.INSTANCE,
          contextualTypeKey = contextualTypeKey,
          bindingKind = bindingKind,
        )
    }

  context(scope: IrBuilderWithScope)
  private fun generateGraphExtensionFactoryCode(
    binding: IrBinding.GraphExtensionFactory,
    contextualTypeKey: IrContextualTypeKey,
    bindingKind: String,
  ): IrExpression =
    with(scope) {
      // Get the pre-generated extension implementation that should contain the factory
      val extensionImpl =
        graphExtensionGenerator.getOrBuildGraphExtensionImpl(
          binding.extensionTypeKey,
          node.sourceGraph,
          metroFunctionOf(binding.reportableDeclaration as IrSimpleFunction),
        )

      // Get the factory implementation that was generated alongside the extension
      val factoryImpl =
        extensionImpl.generatedGraphExtensionData?.factoryImpl
          ?: reportCompilerBug(
            "Expected factory implementation to be generated for graph extension factory binding",
          )

      val constructor = factoryImpl.primaryConstructor!!
      val parameters = constructor.parameters()
      irCallConstructor(
          constructor.symbol,
          binding.accessor.typeParameters.map { it.defaultType },
        )
        .apply {
          // Pass the parent graph instance
          val graphBinding =
            bindingGraph.requireBinding(parameters.regularParameters.single().typeKey)
          arguments[0] =
            generateBindingCode(
              graphBinding,
              graphBinding.contextualTypeKey,
              accessType = AccessType.INSTANCE,
            )
        }
        .toTargetType(
          contextualTypeKey = contextualTypeKey,
          actual = AccessType.INSTANCE,
          bindingKind = bindingKind,
        )
    }

  context(scope: IrBuilderWithScope)
  private fun generateGraphDependencyCode(
    binding: IrBinding.GraphDependency,
    contextualTypeKey: IrContextualTypeKey,
    accessType: AccessType,
    bindingKind: String,
  ): IrExpression =
    with(scope) {
      // Resolve the parent token and check whether its property returns a provider or a scalar.
      // Wrap included accessor calls in a provider function when a provider is requested.
      if (binding.token != null) {
        val bindingProperty = resolveTokenBindingProperty(binding.token)
        // A getter the token's owner reuses from its ancestor builds a new value on each read.
        val isReusedByOwner = bindingProperty.ownerGraphKey != binding.token.ownerGraphKey
        // So does the getter behind a published @Binds alias. A stored instance stays as is.
        val requestedKey = binding.token.contextKey.typeKey
        val isAliasTarget = bindingProperty.storedKey.typeKey != requestedKey
        val isAliasTargetGetter = isAliasTarget && bindingProperty.property.backingField == null
        val buildsNewValue = isReusedByOwner || isAliasTargetGetter
        val deferGetter = bindingProperty.isIncludedAccessor || buildsNewValue
        return withBindingPropertyAccess(bindingProperty, accessType, deferGetter) { propertyAccess
          ->
          propertyAccess.toTargetType(
            contextualTypeKey = contextualTypeKey,
            actual = AccessType.of(bindingProperty.storedKey),
            requested = accessType,
            useInstanceFactory = !deferGetter,
            allowPropertyGetter = !deferGetter,
            bindingKind = bindingKind,
          )
        }
      }

      val ownerKey = binding.ownerKey
      val (bindingGetter, actual) =
        if (binding.getter != null) {
          val graphInstanceBindingProperty =
            bindingPropertyContext.get(IrContextualTypeKey(ownerKey))
              ?: reportCompilerBug(
                "No matching included type instance found for type $ownerKey while processing ${node.typeKey}",
              )

          val getterContextKey = IrContextualTypeKey.from(binding.getter)

          val graphInstanceAccess =
            generatePropertyAccess(
              graphInstanceBindingProperty.property,
              graphInstanceBindingProperty.shardProperty,
              graphInstanceBindingProperty.shardIndex,
            )

          val invokeGetter =
            irInvoke(
              dispatchReceiver = graphInstanceAccess,
              callee = binding.getter.symbol,
              typeHint = getterContextKey.toIrType(),
            )

          if (binding.canPassThrough(contextualTypeKey)) {
            return invokeGetter
          }

          // An instance request reads the value straight out of the accessor's wrapper.
          if (accessType == AccessType.INSTANCE) {
            return unwrapGraphDependencySource(invokeGetter, getterContextKey)
          }

          val sourceWrapper = getterContextKey.wrappedType
          val targetWrapper = contextualTypeKey.wrappedType
          val sourceIsDirectProvider =
            sourceWrapper is WrappedType.Provider || sourceWrapper is WrappedType.SuspendProvider
          val targetIsDirectProvider =
            targetWrapper is WrappedType.Provider || targetWrapper is WrappedType.SuspendProvider
          val wrappersUseSameProviderType =
            sourceWrapper.usesSuspendProvider() == targetWrapper.usesSuspendProvider()
          val wrappersHaveSameValue =
            sourceWrapper.immediateInnerType()?.isScalarLeaf() == true &&
              targetWrapper.immediateInnerType()?.isScalarLeaf() == true
          if (
            sourceIsDirectProvider &&
              targetIsDirectProvider &&
              wrappersUseSameProviderType &&
              wrappersHaveSameValue
          ) {
            return convertGraphDependencyProvider(
              invokeGetter,
              sourceWrapper,
              contextualTypeKey,
            )
          }

          val sourceRequiresSuspend =
            binding.getter.isSuspend || getterContextKey.wrappedType.requiresSuspendToUnwrap()
          // The lambda holds the included instance in a temporary variable so it doesn't
          // capture the graph.
          val heldGetterProvider = scope.irBlock {
            val includedInstance =
              createAndAddTemporaryVariable(
                generatePropertyAccess(
                  graphInstanceBindingProperty.property,
                  graphInstanceBindingProperty.shardProperty,
                  graphInstanceBindingProperty.shardIndex,
                ),
                nameHint = "includedInstance",
              )
            val heldGetter =
              irInvoke(
                dispatchReceiver = irGet(includedInstance),
                callee = binding.getter.symbol,
                typeHint = getterContextKey.toIrType(),
              )
            if (sourceRequiresSuspend) {
              +wrapInSuspendProviderFunction(binding.typeKey.type) {
                unwrapGraphDependencySource(heldGetter, getterContextKey)
              }
            } else {
              +wrapInProviderFunction(binding.typeKey.type) {
                unwrapGraphDependencySource(heldGetter, getterContextKey)
              }
            }
          }
          if (sourceRequiresSuspend) {
            heldGetterProvider to AccessType.SUSPEND_PROVIDER
          } else {
            heldGetterProvider to AccessType.PROVIDER
          }
        } else {
          reportCompilerBug("Unknown graph dependency type")
        }
      bindingGetter.toTargetType(
        contextualTypeKey = contextualTypeKey,
        actual = actual,
        bindingKind = bindingKind,
      )
    }

  /** Flattens an included graph accessor's wrapper value to its canonical bound value. */
  context(scope: IrBuilderWithScope)
  private fun unwrapGraphDependencySource(
    expression: IrExpression,
    contextKey: IrContextualTypeKey,
  ): IrExpression = unwrapGraphDependencySource(expression, contextKey, contextKey.wrappedType)

  context(scope: IrBuilderWithScope)
  private fun unwrapGraphDependencySource(
    expression: IrExpression,
    contextKey: IrContextualTypeKey,
    wrappedType: WrappedType<IrType>,
  ): IrExpression =
    with(scope) {
      when (wrappedType) {
        is WrappedType.Canonical,
        is WrappedType.Map -> expression
        else -> {
          val innerType =
            when (wrappedType) {
              is WrappedType.Provider -> wrappedType.innerType
              is WrappedType.SuspendProvider -> wrappedType.innerType
              is WrappedType.Lazy -> wrappedType.innerType
              is WrappedType.SuspendLazy -> wrappedType.innerType
              is WrappedType.Canonical,
              is WrappedType.Map -> error("Handled above")
            }
          val innerContextKey =
            IrContextualTypeKey(
              typeKey = contextKey.typeKey,
              wrappedType = innerType,
              hasDefault = contextKey.hasDefault,
            )
          val innerIrType = innerContextKey.toIrType()
          val innerExpression =
            when (wrappedType) {
              is WrappedType.Provider if
                wrappedType.providerType == MetroIds.ClassIds.function0
               -> {
                // A plain function needs no conversion before it's called.
                val function0Invoke =
                  irBuiltIns.functionN(0).functions.single { it.name == MetroIds.Names.invoke }
                irInvoke(
                  dispatchReceiver = expression,
                  callee = function0Invoke.symbol,
                  typeHint = innerIrType,
                )
              }
              is WrappedType.Provider -> {
                val metroProviderKey =
                  IrContextualTypeKey(
                    typeKey = contextKey.typeKey,
                    wrappedType = WrappedType.Provider(innerType, MetroIds.ClassIds.metroProvider),
                    hasDefault = contextKey.hasDefault,
                  )
                val metroProvider =
                  with(metroSymbols.providerTypeConverter) {
                    expression.convertTo(metroProviderKey)
                  }
                irInvoke(
                  dispatchReceiver = metroProvider,
                  callee = metroSymbols.providerInvoke,
                  typeHint = innerIrType,
                )
              }
              is WrappedType.SuspendProvider -> {
                val metroProviderKey =
                  IrContextualTypeKey(
                    typeKey = contextKey.typeKey,
                    wrappedType =
                      WrappedType.SuspendProvider(
                        innerType,
                        MetroIds.ClassIds.metroSuspendProvider,
                      ),
                    hasDefault = contextKey.hasDefault,
                  )
                val metroProvider =
                  convertGraphDependencyProvider(expression, wrappedType, metroProviderKey)
                irInvoke(
                  dispatchReceiver = metroProvider,
                  callee = metroSymbols.suspendProviderInvoke,
                  typeHint = innerIrType,
                )
              }
              is WrappedType.Lazy -> {
                val getter = metroSymbols.lazyValue(expression.type)
                irInvoke(dispatchReceiver = expression, callee = getter, typeHint = innerIrType)
              }
              is WrappedType.SuspendLazy ->
                irInvoke(
                  dispatchReceiver = expression,
                  callee = metroSymbols.suspendLazyAwait,
                  typeHint = innerIrType,
                )
              is WrappedType.Canonical,
              is WrappedType.Map -> error("Handled above")
            }
          unwrapGraphDependencySource(innerExpression, contextKey, innerType)
        }
      }
    }

  context(scope: IrBuilderWithScope)
  private fun convertGraphDependencyProvider(
    expression: IrExpression,
    sourceWrapper: WrappedType<IrType>,
    targetKey: IrContextualTypeKey,
  ): IrExpression {
    if (
      sourceWrapper is WrappedType.SuspendProvider &&
        sourceWrapper.providerType == MetroIds.ClassIds.suspendFunction0
    ) {
      return scope.irInvoke(
        callee = metroSymbols.metroSuspendProviderFunction,
        typeHint = targetKey.toIrType(),
        typeArgs = listOf(sourceWrapper.innerType.toIrType()),
        args = listOf(expression),
      )
    }
    return with(scope) {
      with(metroSymbols.providerTypeConverter) { expression.convertTo(targetKey) }
    }
  }

  /**
   * Generates `NestedAssistedSuspendImpl(depProviders...)` for an assisted factory whose target
   * consumes suspend bindings in this graph. See
   * [GraphSuspendFactoryGenerator.getOrGenerateAssistedImpl].
   */
  context(scope: IrBuilderWithScope)
  private fun generateNestedAssistedImplCall(
    binding: IrBinding.AssistedFactory,
    contextualTypeKey: IrContextualTypeKey,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    with(scope) {
      val targetBinding = binding.targetBinding
      val classFactory = targetBinding.classFactory
      val buildTargetCall: IrBuilderWithScope.(List<IrExpression?>) -> IrExpression
      if (classFactory.supportsDirectInvocation(node.metroGraphOrFail)) {
        val targetConstructor = classFactory.targetConstructor!!
        val targetType = targetBinding.typeKey.type
        val typeArguments =
          targetType.expectAsOrNull<IrSimpleType>()?.arguments.orEmpty().map { it.typeOrFail }
        buildTargetCall = { resolved ->
          irCallConstructor(targetConstructor.symbol, typeArguments).apply {
            type = targetType
            for ((i, expr) in resolved.withIndex()) {
              if (expr != null) arguments[i] = expr
            }
          }
        }
      } else {
        buildTargetCall = { resolved ->
          classFactory.invokeNewInstanceExpression(
            targetBinding.typeKey,
            MetroIds.Names.newInstance,
          ) { _, _ ->
            resolved
          }
        }
      }

      // Member injectors for the target class plus its HasMemberInjections supertypes. The nested
      // impl injects these non-suspend members after construction.
      val injectors = metroDeclarations.findAllInjectorsFor(targetBinding.type)
      val nested =
        suspendFactoryGenerator.getOrGenerateAssistedImpl(binding, injectors, buildTargetCall)
      // Ctor args are the target's non-assisted deps followed by its member deps, in the same order
      // the nested ctor declares its fields. generateBindingArguments filters assisted params and
      // aligns the rest to the nested ctor's parameters by index.
      val targetParams =
        if (nested.memberParams.isEmpty()) {
          classFactory.targetFunctionParameters
        } else {
          classFactory.targetFunctionParameters.copy(
            regularParameters =
              classFactory.targetFunctionParameters.regularParameters + nested.memberParams,
          )
        }
      val ctorArgs =
        generateBindingArguments(
          targetParams = targetParams,
          function = nested.constructor,
          binding = targetBinding,
          fieldInitKey = fieldInitKey,
        )
      val implInstance =
        irCallConstructor(nested.constructor.symbol, emptyList()).apply {
          for ((i, arg) in ctorArgs.withIndex()) {
            if (arg != null) arguments[i] = arg
          }
        }
      return implInstance.toTargetType(
        actual = AccessType.INSTANCE,
        contextualTypeKey = contextualTypeKey,
        bindingKind = binding.diagnosticTypeName,
      )
    }

  /**
   * Decorates a freshly constructed nested `SuspendFactory<T>` expression (like wrapping it in
   * `TracedSuspendProvider` when runtime tracing is enabled).
   */
  context(scope: IrBuilderWithScope)
  private fun IrExpression.decorateNewSuspendProvider(
    contextualTypeKey: IrContextualTypeKey,
    bindingKind: String?,
  ): IrExpression =
    expressionDecorator.decorateSuspendProviderExpression(
      this,
      ProviderExpressionRequest(
        contextualTypeKey = contextualTypeKey,
        bindingKind = bindingKind,
        origin = ProviderExpressionOrigin.NewExpression,
      ),
    )

  /**
   * Returns the source callable's dependencies in call order. That's the dispatch receiver of an
   * instance provider, then context parameters, the extension receiver, and regular parameters.
   * [generateBindingArguments] and nested suspend factories both use this order. Assisted
   * parameters are left out because the caller supplies them.
   */
  private fun callOrderedParams(targetParams: Parameters, binding: IrBinding): List<Parameter> =
    buildList {
      if (
        binding is IrBinding.Provided &&
          targetParams.dispatchReceiverParameter?.type?.rawTypeOrNull()?.isObject != true
      ) {
        targetParams.dispatchReceiverParameter?.let(::add)
      }
      addAll(targetParams.contextParameters.filterNot { it.isAssisted })
      targetParams.extensionReceiverParameter?.let(::add)
      addAll(targetParams.regularParameters.filterNot { it.isAssisted })
    }

  /**
   * Generates `NestedSuspendFactory(depProviders...)` for a binding that is transitively suspend in
   * this graph but whose source declaration is not itself suspend. The nested class is an IR-only
   * private `SuspendFactory<T>` on the graph impl. See [GraphSuspendFactoryGenerator].
   */
  context(scope: IrBuilderWithScope)
  private fun generateNestedSuspendFactoryCall(
    binding: IrBinding,
    contextualTypeKey: IrContextualTypeKey,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    with(scope) {
      val targetParams: Parameters
      val buildSourceCall: IrBuilderWithScope.(List<IrExpression?>) -> IrExpression
      when (binding) {
        is ConstructorInjected -> {
          val classFactory = binding.classFactory
          targetParams = classFactory.targetFunctionParameters
          if (classFactory.supportsDirectInvocation(node.metroGraphOrFail)) {
            val targetConstructor = classFactory.targetConstructor!!
            val targetType = binding.typeKey.type
            val typeArguments =
              targetType.expectAsOrNull<IrSimpleType>()?.arguments.orEmpty().map { it.typeOrFail }
            buildSourceCall = { resolved ->
              irCallConstructor(targetConstructor.symbol, typeArguments).apply {
                type = targetType
                for ((i, expr) in resolved.withIndex()) {
                  if (expr != null) arguments[i] = expr
                }
              }
            }
          } else {
            buildSourceCall = { resolved ->
              classFactory.invokeNewInstanceExpression(
                binding.typeKey,
                MetroIds.Names.newInstance,
              ) { _, _ ->
                resolved
              }
            }
          }
        }
        is Provided -> {
          val providerFactory =
            metroDeclarations.lookupProviderFactory(binding)
              ?: reportCompilerBug(
                "No factory found for Provided binding ${binding.typeKey}. This is likely a bug in the Metro compiler, please report it to the issue tracker.",
              )
          targetParams = binding.parameters
          if (providerFactory.supportsDirectInvocation(node.metroGraphOrFail)) {
            val realFunction =
              providerFactory.realDeclaration?.expectAsOrNull<IrFunction>()
                ?: providerFactory.function
            buildSourceCall = { resolved ->
              irInvoke(
                callee = realFunction.symbol,
                args = resolved,
                typeHint = binding.typeKey.type,
                typeArgs = providerFactory.directCallTypeArguments(realFunction),
              )
            }
          } else {
            buildSourceCall = { resolved ->
              providerFactory.invokeNewInstanceExpression(
                binding.typeKey,
                providerFactory.newInstanceName,
              ) { _, _ ->
                resolved
              }
            }
          }
        }
        else ->
          reportCompilerBug(
            "Unexpected binding kind for nested suspend factory: ${binding.javaClass.simpleName}",
          )
      }

      val orderedParams = callOrderedParams(targetParams, binding)
      val nested = suspendFactoryGenerator.getOrGenerate(binding, orderedParams, buildSourceCall)
      val ctorArgs =
        generateBindingArguments(
          targetParams = targetParams,
          function = nested.constructor,
          binding = binding,
          fieldInitKey = fieldInitKey,
        )
      return irCallConstructor(nested.constructor.symbol, emptyList())
        .apply {
          for ((i, arg) in ctorArgs.withIndex()) {
            if (arg != null) arguments[i] = arg
          }
        }
        .decorateNewSuspendProvider(contextualTypeKey, binding.diagnosticTypeName)
    }

  private data class FactoryArgument(val expression: IrExpression, val access: AccessType)

  /**
   * The factory's `create()` takes each dependency as a provider in call order. Keep that order so
   * each temporary variable lines up with the corresponding argument when the reified or suspend
   * provider invokes the source function.
   */
  context(scope: IrBuilderWithScope)
  private fun factoryArguments(
    binding: IrBinding.Provided,
    providerFactory: ProviderFactory,
    fieldInitKey: IrTypeKey?,
  ): List<FactoryArgument?> =
    providerFactory.createArguments(binding.typeKey) { createFunction, params ->
      val arguments = generateBindingArguments(params, createFunction, binding, fieldInitKey)

      // A generated helper can take the container receiver as a regular instance argument.
      val parameters = callOrderedParams(params, binding)
      arguments.mapIndexed { index, expression ->
        expression?.let { FactoryArgument(it, AccessType.of(parameters[index].contextualTypeKey)) }
      }
    }

  /**
   * Wraps a reified provider call in a provider that doesn't hold the graph.
   *
   * A reified provider has no usable factory, so the graph wraps a direct call in a lambda. A
   * dependency read inside that lambda would capture the graph. This reads each dependency's
   * provider into a temporary variable first. They're the same providers a factory's `create()`
   * receives, so the lambda holds what a factory instance would hold.
   *
   * Generated code looks like:
   * ```kotlin
   * val config = this.configProvider
   * val provider = Provider { Encoders.named<Int>(config()) }
   * ```
   *
   * Returns null when the provider has no dependencies to hold.
   */
  context(scope: IrBuilderWithScope)
  private fun generateReifiedProviderWithHeldDependencies(
    binding: IrBinding.Provided,
    providerFactory: ProviderFactory,
    contextualTypeKey: IrContextualTypeKey,
    fieldInitKey: IrTypeKey?,
    bindingKind: String?,
  ): IrExpression? =
    with(scope) {
      val dependencyProviders = factoryArguments(binding, providerFactory, fieldInitKey)
      if (dependencyProviders.all { it == null }) {
        return null
      }

      irBlock {
        val heldProviders = dependencyProviders.map { provider ->
          provider?.let { createAndAddTemporaryVariable(it.expression, nameHint = "dependency") }
        }

        val call =
          providerFactory.invokeNewInstanceExpression(
            binding.typeKey,
            providerFactory.newInstanceName,
          ) { _, params ->
            val hasObjectReceiver =
              params.dispatchReceiverParameter?.type?.rawTypeOrNull()?.isObject == true

            val callParams =
              if (hasObjectReceiver) {
                params.nonDispatchParameters
              } else {
                params.allParameters
              }

            if (callParams.size != heldProviders.size) {
              reportCompilerBug(
                "Reified provider ${providerFactory.callableId} takes ${callParams.size} " +
                  "arguments but its factory holds ${heldProviders.size} providers",
              )
            }

            callParams.mapIndexed { index, param ->
              val heldProvider = heldProviders[index] ?: return@mapIndexed null
              // Each call turns the held provider into what the parameter asks for.
              typeAsProviderArgument(
                param.contextualTypeKey,
                irGet(heldProvider),
                isAssisted = param.isAssisted,
                isGraphInstance = param.isGraphInstance,
                actualAccess = dependencyProviders[index]!!.access,
              )
            }
          }

        +call.toTargetType(
          actual = AccessType.INSTANCE,
          contextualTypeKey = contextualTypeKey,
          // Each provider call must run the provider again.
          useInstanceFactory = false,
          bindingKind = bindingKind,
        )
      }
    }

  /**
   * Wraps a suspend provider call in a `SuspendProvider` that holds only its dependencies.
   *
   * The graph calls a suspend provider directly and wraps that call in a suspend lambda. A
   * dependency read inside that lambda would capture the graph. This reads each dependency's
   * provider into a temporary variable first. They're the same providers a factory's `create()`
   * receives, so the lambda holds what a factory instance would hold. An instance receiver is held
   * as that instance.
   *
   * Generated code looks like:
   * ```kotlin
   * val config = SyncSuspendProvider(this.configProvider)
   * val provider = suspendProvider { provideDatabase(config()) }
   * ```
   *
   * Returns null when the provider has no dependencies to hold.
   */
  context(scope: IrBuilderWithScope)
  private fun generateSuspendProviderWithHeldDependencies(
    binding: IrBinding.Provided,
    providerFactory: ProviderFactory,
    contextualTypeKey: IrContextualTypeKey,
    fieldInitKey: IrTypeKey?,
    bindingKind: String?,
  ): IrExpression? =
    with(scope) {
      val dependencyProviders = factoryArguments(binding, providerFactory, fieldInitKey)
      if (dependencyProviders.all { it == null }) {
        return null
      }

      irBlock {
        val heldProviders = dependencyProviders.map { provider ->
          provider?.let { createAndAddTemporaryVariable(it.expression, nameHint = "dependency") }
        }

        // Turns each held provider into what the callee's matching parameter asks for.
        fun heldArguments(params: Parameters): List<IrExpression?> {
          val hasObjectReceiver =
            params.dispatchReceiverParameter?.type?.rawTypeOrNull()?.isObject == true
          val callParams =
            if (hasObjectReceiver) {
              params.nonDispatchParameters
            } else {
              params.allParameters
            }
          if (callParams.size != heldProviders.size) {
            reportCompilerBug(
              "Suspend provider ${providerFactory.callableId} takes ${callParams.size} " +
                "arguments but its factory holds ${heldProviders.size} providers",
            )
          }
          return callParams.mapIndexed { index, param ->
            val heldProvider = heldProviders[index] ?: return@mapIndexed null
            typeAsProviderArgument(
              param.contextualTypeKey,
              irGet(heldProvider),
              isAssisted = param.isAssisted,
              isGraphInstance = param.isGraphInstance,
              actualAccess = dependencyProviders[index]!!.access,
            )
          }
        }

        val call =
          if (providerFactory.supportsDirectInvocation(node.metroGraphOrFail)) {
            codegenStats?.run { providerDirectInvocations++ }
            val realFunction =
              providerFactory.realDeclaration?.expectAsOrNull<IrFunction>()
                ?: providerFactory.function
            irInvoke(
              callee = realFunction.symbol,
              args = heldArguments(realFunction.parameters()),
              typeHint = binding.typeKey.type,
              typeArgs = providerFactory.directCallTypeArguments(realFunction),
            )
          } else {
            codegenStats?.run { providerNewInstanceCalls++ }
            providerFactory.invokeNewInstanceExpression(
              binding.typeKey,
              providerFactory.newInstanceName,
            ) { _, params ->
              heldArguments(params)
            }
          }

        +call.toTargetType(
          actual = AccessType.INSTANCE,
          contextualTypeKey = contextualTypeKey,
          bindingKind = bindingKind,
        )
      }
    }

  context(scope: IrBuilderWithScope)
  private fun generateBindingArguments(
    targetParams: Parameters,
    function: IrFunction,
    binding: IrBinding,
    fieldInitKey: IrTypeKey?,
  ): List<IrExpression?> =
    with(scope) {
      val params = function.parameters()
      var paramsToMap = callOrderedParams(targetParams, binding)

      // Handle case where function has more parameters than the binding
      // This can happen when parameters are inherited from ancestor classes
      if (
        binding is IrBinding.MembersInjected && function.regularParameters.size > paramsToMap.size
      ) {
        // For MembersInjected, we need to look at the supertype bindings which have
        // correctly remapped parameters. Using declaredInjectFunctions directly would
        // give us unmapped type parameters (e.g., T, R instead of String, Int).
        val nameToParam = mutableMapOf<Name, Parameter>()

        // First add this binding's own parameters
        for (param in binding.parameters.regularParameters) {
          @Suppress("RETURN_VALUE_NOT_USED") nameToParam.putIfAbsent(param.name, param)
        }

        // Then add parameters from supertype MembersInjector bindings (which are remapped)
        for (supertypeKey in binding.supertypeMembersInjectorKeys) {
          val supertypeBinding = bindingGraph.findBinding(supertypeKey.typeKey)
          if (supertypeBinding is IrBinding.MembersInjected) {
            for (param in supertypeBinding.parameters.regularParameters) {
              @Suppress("RETURN_VALUE_NOT_USED") nameToParam.putIfAbsent(param.name, param)
            }
          }
        }

        // Construct the list of parameters in order determined by the function
        paramsToMap =
          function.allParameters.mapNotNull { functionParam -> nameToParam[functionParam.name] }

        // If we still have a mismatch, log a detailed error
        check(params.allParameters.size == paramsToMap.size) {
          """
          Inconsistent parameter types for type ${binding.typeKey}!
          Input type keys:
            - ${paramsToMap.map { it.typeKey }.joinToString()}
          Binding parameters (${function.kotlinFqName}):
            - ${params.allParameters.map { it.typeKey }.joinToString()}
          """
            .trimIndent()
        }
      }

      if (
        binding is IrBinding.Provided &&
          binding.providerFactory.function.correspondingPropertySymbol == null
      ) {
        check(params.allParameters.size == paramsToMap.size) {
          """
          Inconsistent parameter types for type ${binding.typeKey}!
          Input type keys:
            - ${paramsToMap.map { it.typeKey }.joinToString()}
          Binding parameters (${function.kotlinFqName}):
            - ${function.allParameters.map { IrContextualTypeKey.from(it).typeKey }.joinToString()}
          """
            .trimIndent()
        }
      }

      val paramsForCall =
        if (params.dispatchReceiverParameter?.type?.rawTypeOrNull()?.isObject == true) {
          params.nonDispatchParameters
        } else {
          params.allParameters
        }

      return paramsForCall.mapIndexed { i, param ->
        val contextualTypeKey = paramsToMap[i].contextualTypeKey
        val accessType = AccessType.of(param.contextualTypeKey)
        if (metroSymbols.providerTypeConverter.needsCachedConversion(param.contextualTypeKey)) {
          val convertedProperty = bindingPropertyContext.get(param.contextualTypeKey)
          if (convertedProperty?.storedKey == param.contextualTypeKey) {
            return@mapIndexed generatePropertyAccess(convertedProperty)
          }
        }

        // TODO consolidate this logic with generateBindingCode
        if (accessType == AccessType.INSTANCE) {
          // IFF the parameter can take a direct instance, try our instance fields
          bindingPropertyContext.get(contextualTypeKey)?.let { bindingProperty ->
            val storedKey = bindingProperty.storedKey
            // Only return early if we got an actual instance property, not a
            // provider/suspendProvider fallback
            if (!storedKey.isWrappedInProvider && !storedKey.isWrappedInSuspendProvider) {
              return@mapIndexed generatePropertyAccess(bindingProperty)
                .toTargetType(actual = AccessType.INSTANCE, contextualTypeKey = contextualTypeKey)
            }
          }
        }

        // When we need a provider/suspendProvider, look up by the wrapped key
        // to get the provider property (e.g., longInstanceProvider) instead of the scalar property
        // (e.g., longInstance).
        val lookupKey =
          when (accessType) {
            AccessType.PROVIDER ->
              contextualTypeKey.asCanonicalProviderKey(usesSuspendProvider = false)
            AccessType.SUSPEND_PROVIDER ->
              contextualTypeKey.asCanonicalProviderKey(usesSuspendProvider = true)
            else -> contextualTypeKey.canonicalize()
          }
        // The graph's own instance is the receiver, so skip any cached provider for it.
        val isGraphInstanceRequest =
          accessType == AccessType.INSTANCE && contextualTypeKey.typeKey == node.typeKey
        val cachedProperty =
          if (isGraphInstanceRequest) {
            null
          } else {
            bindingPropertyContext.get(lookupKey)
          }
        val providerInstance =
          cachedProperty?.let { bindingProperty ->
            val storedKey = bindingProperty.storedKey
            val actualAccessType = AccessType.of(storedKey)
            withBindingPropertyAccess(bindingProperty, accessType) { propertyAccess ->
              if (actualAccessType != accessType) {
                propertyAccess.toTargetType(
                  actual = actualAccessType,
                  requested = accessType,
                  contextualTypeKey = lookupKey,
                  useInstanceFactory = bindingProperty.ownerGraphKey == null,
                )
              } else {
                propertyAccess
              }
            }
          }
            ?: run {
              // Generate binding code for each param
              val paramBinding = bindingGraph.requireBinding(contextualTypeKey)

              if (paramBinding is IrBinding.Absent) {
                // Null argument expressions get treated as absent in the final call
                return@mapIndexed null
              }

              generateBindingCode(
                paramBinding,
                fieldInitKey = fieldInitKey,
                accessType = accessType,
                contextualTypeKey = param.contextualTypeKey,
              )
            }

        typeAsProviderArgument(
          param.contextualTypeKey,
          providerInstance,
          isAssisted = param.isAssisted,
          isGraphInstance = param.isGraphInstance,
          actualAccess = accessType,
        )
      }
    }

  /**
   * Resolves a [ParentContext.Token] to finalized [ParentContext.PropertyAccess] information by
   * looking up the property in the appropriate ancestor's [BindingPropertyContext].
   *
   * The token's [ParentContext.Token.ownerGraphKey] identifies which ancestor graph owns the
   * binding, allowing us to look up the correct context via the parent chain.
   *
   * The returned [ParentContext.PropertyAccess] encapsulates all information needed to generate the
   * property access expression, including ancestor chains and shard navigation.
   */
  private fun resolveToken(token: ParentContext.Token): ParentContext.PropertyAccess {
    val bindingProperty = resolveTokenBindingProperty(token)
    val ownerGraphKey = bindingProperty.ownerGraphKey ?: token.ownerGraphKey
    return resolveParentProperty(bindingProperty, ownerGraphKey)
  }

  private fun resolveTokenBindingProperty(token: ParentContext.Token): BindingProperty {
    // Look up the correct ancestor's context by traversing the parent chain
    val ancestorContext =
      bindingPropertyContext.findAncestorContext(token.ownerGraphKey)
        ?: reportCompilerBug(
          "Cannot resolve property access token - no binding context found for ancestor ${token.ownerGraphKey}",
        )

    val bindingProperty =
      ancestorContext.get(token.contextKey)
        ?: reportCompilerBug(
          "Cannot resolve property access token - property not found for ${token.contextKey} in ${token.ownerGraphKey}",
        )

    // The token's owner can reuse this property from one of its own ancestors. That ancestor holds
    // the property, so it stays the owner.
    val ownerGraphKey = bindingProperty.ownerGraphKey ?: token.ownerGraphKey
    return bindingProperty.copy(ownerGraphKey = ownerGraphKey)
  }

  private fun resolveParentProperty(
    bindingProperty: BindingProperty,
    ownerGraphKey: IrTypeKey,
  ): ParentContext.PropertyAccess {
    // Get ancestor chain - use shard context's map if available, otherwise use class-level map
    val baseAncestorChain =
      shardContext?.ancestorGraphProperties?.get(ownerGraphKey)
        ?: ancestorGraphProperties[ownerGraphKey]

    // For SwitchingProvider inside a shard (shardGraphProperty is set), we need to prepend
    // the shard's graph property to the ancestor chain. The chain becomes:
    //   SwitchingProvider.graph -> Shard -> Shard.graph -> MainGraph -> ancestorChain -> ancestor
    // Without this, we'd skip the Shard -> MainGraph hop.
    val ancestorChain =
      if (shardContext?.isSwitchingProvider == true && shardContext.shardGraphProperty != null) {
        buildList {
          add(shardContext.shardGraphProperty)
          baseAncestorChain?.let(::addAll)
        }
      } else {
        baseAncestorChain
      }

    // Use the storedKey to determine if the property returns a Provider type,
    // not the token's contextKey. The parent may have upgraded the property to a
    // Provider field (e.g., because the binding is scoped or reused by factories) even if the child
    // originally only needed scalar access.
    return ParentContext.PropertyAccess(
      ownerGraphKey = ownerGraphKey,
      property = bindingProperty.property,
      shardProperty = bindingProperty.shardProperty,
      ancestorChain = ancestorChain,
      // A held graph value already covers the first hop. See tokenAccessBase().
      shardGraphProperty = shardContext?.graphProperty.takeIf { shardContext?.graphValue == null },
      isProviderProperty = bindingProperty.storedKey.isWrappedInProvider,
      isSuspendProviderProperty = bindingProperty.storedKey.isWrappedInSuspendProvider,
    )
  }

  /**
   * Captures the owning ancestor before wrapping its getter in a provider. This keeps the provider
   * from retaining the child graph. The getter runs on each invocation.
   *
   * Generated code inside a child graph looks like:
   * ```kotlin
   * val bindingOwner = this.appGraph
   * val provider = Provider { bindingOwner.getShared() }
   * ```
   */
  context(scope: IrBuilderWithScope)
  private fun withBindingPropertyAccess(
    bindingProperty: BindingProperty,
    accessType: AccessType,
    deferGetter: Boolean = true,
    transform: (IrExpression) -> IrExpression,
  ): IrExpression {
    val ownerGraphKey = bindingProperty.ownerGraphKey
    val wrapsGetter =
      AccessType.of(bindingProperty.storedKey) == AccessType.INSTANCE &&
        accessType != AccessType.INSTANCE
    val defersGetter = wrapsGetter && deferGetter
    if (ownerGraphKey == null || !defersGetter) {
      return transform(generatePropertyAccess(bindingProperty))
    }
    return scope.irBlock {
      val owner =
        createAndAddTemporaryVariable(ancestorGraphAccess(ownerGraphKey), nameHint = "bindingOwner")
      val shardProperty = bindingProperty.shardProperty
      val receiver =
        if (shardProperty == null) {
          irGet(owner)
        } else {
          irGetProperty(irGet(owner), shardProperty)
        }
      +transform(irGetProperty(receiver, bindingProperty.property))
    }
  }

  /** Accesses [bindingProperty] locally or through the ancestor graph that owns it. */
  context(scope: IrBuilderWithScope)
  private fun generatePropertyAccess(bindingProperty: BindingProperty): IrExpression {
    val ownerGraphKey = bindingProperty.ownerGraphKey
    if (ownerGraphKey != null) {
      return resolveParentProperty(bindingProperty, ownerGraphKey).accessProperty(tokenAccessBase())
    }
    return generatePropertyAccess(
      bindingProperty.property,
      bindingProperty.shardProperty,
      bindingProperty.shardIndex,
    )
  }

  /** Returns the receiver that [resolveToken] property chains start from. */
  context(scope: IrBuilderWithScope)
  private fun tokenAccessBase(): IrExpression {
    val graphValue = shardContext?.graphValue ?: return scope.irGet(thisReceiver)
    return scope.irGet(graphValue)
  }

  /** Reads the graph reference a shard or switching provider holds. */
  context(scope: IrBuilderWithScope)
  private fun shardGraphReference(context: ShardExpressionContext): IrExpression =
    with(scope) {
      context.graphValue?.let {
        return irGet(it)
      }
      val graphProperty =
        context.graphProperty
          ?: reportCompilerBug(
            "Shard ${context.currentShardIndex} requires graph access but has no graph property",
          )
      irGetProperty(irGet(thisReceiver), graphProperty)
    }

  /**
   * Returns the instance of the graph this code belongs to.
   *
   * That's the receiver itself in the graph class. Shards and switching providers reach it through
   * their graph property.
   */
  context(scope: IrBuilderWithScope)
  private fun graphInstanceAccess(): IrExpression =
    with(scope) {
      val context = shardContext ?: return irGet(thisReceiver)
      val graph = shardGraphReference(context)
      val shardGraphProperty = context.shardGraphProperty
      if (context.isSwitchingProvider && shardGraphProperty != null) {
        // A switching provider inside a shard points at the shard. Hop from there to the graph.
        irGetProperty(graph, shardGraphProperty)
      } else {
        graph
      }
    }

  /** Returns the instance of the ancestor graph keyed by [ownerGraphKey]. */
  context(scope: IrBuilderWithScope)
  internal fun ancestorGraphAccess(ownerGraphKey: IrTypeKey): IrExpression {
    val ancestorChain =
      shardContext?.ancestorGraphProperties?.get(ownerGraphKey)
        ?: ancestorGraphProperties[ownerGraphKey]
        ?: reportCompilerBug("No ancestor graph property chain found for $ownerGraphKey")
    return ancestorChain.fold(graphInstanceAccess()) { receiver, property ->
      scope.irGetProperty(receiver, property)
    }
  }

  /**
   * Generates the correct property access expression based on shard context.
   *
   * For non-sharded properties:
   * - In standard class context: `this.property`
   * - In shard context: `graphParam.property`
   *
   * For sharded properties:
   * - In standard class context: `this.shardProperty.property`
   * - In shard context (same shard): `this.property`
   * - In shard context (different shard): `graph.shardField.property`
   */
  context(scope: IrBuilderWithScope)
  private fun generatePropertyAccess(
    property: IrProperty,
    shardProperty: IrProperty?,
    shardIndex: Int?,
  ): IrExpression =
    with(scope) {
      // Helper to get the graph reference from the shard's/SwitchingProvider's graph property field
      // Use thisReceiver (the function's dispatch receiver) not shardThisReceiver (class's
      // thisReceiver)
      fun graphAccess(): IrExpression {
        val context =
          shardContext
            ?: reportCompilerBug("Graph access requested outside of a shard or switching provider")
        return shardGraphReference(context)
      }

      when {
        shardContext == null -> {
          // Main class context, no sharding here
          if (shardProperty != null) {
            // The target property is in a shard, reference it through the shard's field
            // this.shardField.property
            irGetProperty(irGetProperty(irGet(thisReceiver), shardProperty), property)
          } else {
            // Non-sharded property: this.property
            irGetProperty(irGet(thisReceiver), property)
          }
        }
        shardContext.isSwitchingProvider -> {
          // SwitchingProvider context: all property access must go through `this.graph`
          // The SwitchingProvider is a nested class with a reference to the graph/shard
          //
          // For SwitchingProvider inside a shard (shardGraphProperty != null):
          //   `this.graph` -> Shard, `this.graph.shardGraphProperty` -> MainGraph
          // For SwitchingProvider in main graph (shardGraphProperty == null):
          //   `this.graph` -> MainGraph
          fun mainGraphAccess(): IrExpression {
            val base = graphAccess()
            return shardContext.shardGraphProperty?.let { irGetProperty(base, it) } ?: base
          }

          // Check if this is same-shard access (property is in the same shard as the
          // SwitchingProvider's parent)
          val isSameShardAccess =
            shardContext.parentShardIndex != null && shardIndex == shardContext.parentShardIndex

          when {
            isSameShardAccess -> {
              // Same-shard access: this.graph.property (graph points to the parent shard)
              irGetProperty(graphAccess(), property)
            }
            shardProperty != null -> {
              // Property is in a shard: this.graph[.shardGraphProperty].shardField.property
              irGetProperty(irGetProperty(mainGraphAccess(), shardProperty), property)
            }
            shardIndex != null && shardIndex >= 0 -> {
              // Property is in a different shard
              val shardField =
                shardContext.shardFields[shardIndex]
                  ?: reportCompilerBug("Missing shard field for shard $shardIndex")
              irGetProperty(irGetProperty(mainGraphAccess(), shardField), property)
            }
            else -> {
              // Non-sharded property on the graph: this.graph[.shardGraphProperty].property
              irGetProperty(mainGraphAccess(), property)
            }
          }
        }
        shardIndex == null -> {
          // In shard context, accessing non-sharded property (bound instance on main class)
          // Access via this.graph.property
          irGetProperty(graphAccess(), property)
        }
        shardIndex == shardContext.currentShardIndex &&
          property.parent == shardContext.shardThisReceiver.type.rawTypeOrNull() -> {
          // In shard contexts, accessing property in same shard is simple: this.property
          // Also verify the property is actually declared on the current shard class
          irGetProperty(irGet(thisReceiver), property)
        }
        else -> {
          // In shard context, accessing property in different shard: this.graph.shardField.property
          val shardField =
            shardContext.shardFields[shardIndex]
              ?: error("Missing shard field for shard $shardIndex")
          irGetProperty(irGetProperty(graphAccess(), shardField), property)
        }
      }
    }
}
