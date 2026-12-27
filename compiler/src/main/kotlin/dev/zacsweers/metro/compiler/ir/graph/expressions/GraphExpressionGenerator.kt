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
import dev.zacsweers.metro.compiler.ir.graph.MultibindingLayout
import dev.zacsweers.metro.compiler.ir.graph.ReceiverScope
import dev.zacsweers.metro.compiler.ir.graph.checkAccessorRunsInit
import dev.zacsweers.metro.compiler.ir.graph.generatedGraphExtensionData
import dev.zacsweers.metro.compiler.ir.graph.irInitializedGraph
import dev.zacsweers.metro.compiler.ir.graph.needsLifecycleInit
import dev.zacsweers.metro.compiler.ir.graph.providerValueType
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.lookupClass
import dev.zacsweers.metro.compiler.ir.parameters.Parameter
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import dev.zacsweers.metro.compiler.ir.parameters.wrapInProvider as wrapTypeInProvider
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.requireSimpleFunction
import dev.zacsweers.metro.compiler.ir.requireSimpleType
import dev.zacsweers.metro.compiler.ir.toIrType
import dev.zacsweers.metro.compiler.ir.trackFunctionCall
import dev.zacsweers.metro.compiler.ir.transformers.initializationTrigger
import dev.zacsweers.metro.compiler.ir.typeAsProviderArgument
import dev.zacsweers.metro.compiler.letIf
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.tracing.TraceScope
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.builders.irInt
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetField
import org.jetbrains.kotlin.ir.expressions.IrGetValue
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
  private val codegenStats: GraphMetadataReporter.CodegenStats?,
  private val receiverScope: ReceiverScope,
  tracing: RuntimeTraceEmitter?,
  private val suspendFactoryGenerator: GraphSuspendFactoryGenerator,
) : BindingExpressionGenerator<IrBinding>(context, traceScope, tracing) {

  class Factory(
    val multibindings: Map<IrContextualTypeKey, MultibindingLayout.Helpers>,
    val declareMultibindingHelper: (IrClass, MultibindingLayout.Chunk.Local) -> IrSimpleFunction,
    private val context: IrMetroContext,
    private val traceScope: TraceScope,
    val node: GraphNode.Local,
    val bindingPropertyContext: BindingPropertyContext,
    private val bindingGraph: IrBindingGraph,
    private val metroDeclarations: MetroDeclarations,
    private val codegenStats: GraphMetadataReporter.CodegenStats?,
    private val traceContextProperty: IrProperty?,
    private val suspendFactoryGenerator: GraphSuspendFactoryGenerator,
  ) {
    fun create(
      thisReceiver: IrValueParameter,
      receiverScope: ReceiverScope = ReceiverScope.Graph,
    ): GraphExpressionGenerator {
      return GraphExpressionGenerator(
        factory = this,
        context = context,
        node = node,
        thisReceiver = thisReceiver,
        bindingPropertyContext = bindingPropertyContext,
        bindingGraph = bindingGraph,
        metroDeclarations = metroDeclarations,
        codegenStats = codegenStats,
        traceScope = traceScope,
        receiverScope = receiverScope,
        tracing =
          traceContextProperty?.let {
            RuntimeTraceEmitter(context, thisReceiver, it, receiverScope)
          },
        suspendFactoryGenerator = suspendFactoryGenerator,
      )
    }
  }

  private val wrappedTypeGenerators = listOf(IrOptionalExpressionGenerator).associateBy { it.key }
  private val multibindingExpressionGenerator by irLazy {
    MultibindingExpressionGenerator(this, factory, receiverScope)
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

      return bindingCode(binding, contextualTypeKey, accessType, fieldInitKey)
    }

  /**
   * The graph stores one canonical provider layer. The caller restores the full wrapper stack with
   * [typeAsProviderArgument]. A factory parameter can have a different type from the dependency it
   * represents, such as a provider for the constructor's instance parameter.
   */
  context(scope: IrBuilderWithScope)
  private fun bindingCode(
    binding: IrBinding,
    requested: IrContextualTypeKey,
    accessType: AccessType,
    fieldInitKey: IrTypeKey?,
    dependency: IrContextualTypeKey? = null,
  ): IrExpression {
    if (binding is IrBinding.GraphDependency && binding.canPassThrough(requested)) {
      return generateGraphDependencyCode(binding, requested, accessType, binding.diagnosticTypeName)
    }

    // A field can't read itself during initialization. Its dependencies can read an already
    // installed delegate to close a provider cycle.
    val canReadProperty = dependency != null || fieldInitKey != binding.typeKey
    val readsProvider = accessType == AccessType.PROVIDER && canReadProperty
    if (readsProvider && metroSymbols.providerTypeConverter.needsCachedConversion(requested)) {
      val converted = bindingPropertyContext.get(requested)
      if (converted?.storedKey == requested) {
        return generatePropertyAccess(converted)
      }
    }

    val key = dependency ?: requested
    val storageKey =
      when (accessType) {
        AccessType.INSTANCE -> key.canonicalize()
        AccessType.PROVIDER -> key.asCanonicalProviderKey(usesSuspendProvider = false)
        AccessType.SUSPEND_PROVIDER -> key.asCanonicalProviderKey(usesSuspendProvider = true)
      }

    // The graph's own instance is the receiver even if it also has a cached provider.
    val isGraphInstance = key.typeKey == node.typeKey && accessType == AccessType.INSTANCE
    if (canReadProperty && !isGraphInstance) {
      val isFactoryArgument = dependency != null && readsProvider
      var property = bindingPropertyContext.get(storageKey)
      if (property == null && isFactoryArgument) {
        property = childGetterForFactory(binding)
      }

      if (property != null) {
        val slot = property.cacheSlot
        if (slot != null && !slot.storesProvider) {
          if (accessType != AccessType.INSTANCE) {
            reportCompilerBug(
              "Graph ${node.typeKey} requested $accessType for $key in value slot ${slot.index}. " +
                "The binding collector expected only direct reads.",
            )
          }

          return generatePropertyAccess(property)
        }

        val actual = AccessType.of(property.storedKey)
        if (actual == accessType) {
          return generatePropertyAccess(property)
        }

        val origin =
          if (actual == AccessType.INSTANCE) {
            ProviderExpressionOrigin.NewExpression
          } else {
            ProviderExpressionOrigin.ProviderProperty
          }

        return withBindingPropertyAccess(property, accessType) { expression ->
          expression.toTargetType(
            actual = actual,
            requested = accessType,
            contextualTypeKey = storageKey,
            allowPropertyGetter = fieldInitKey == null,
            // Reused parent getters and child graph getters build a new value on each call.
            useInstanceFactory = property.ownerGraphKey == null && !isFactoryArgument,
            bindingKind = binding.diagnosticTypeName,
            providerOrigin = origin,
          )
        }
      }
    }

    return generateNewBinding(binding, storageKey, accessType, fieldInitKey)
  }

  /** A factory can outlive a child graph. Keep the getter so each product gets a fresh child. */
  private fun childGetterForFactory(binding: IrBinding): BindingProperty? =
    when (val target = binding.resolveAlias()) {
      is IrBinding.GraphExtension -> bindingPropertyContext.get(target.contextualTypeKey)
      is IrBinding.GraphDependency if target.token != null ->
        resolveTokenBindingProperty(target.token, AccessType.INSTANCE).takeIf {
          bindingPropertyContext.childForProperty(it) != null
        }
      else -> null
    }

  private fun IrBinding.resolveAlias(): IrBinding? =
    if (this is IrBinding.Alias) {
      bindingGraph.findAliasTarget(typeKey)
    } else {
      this
    }

  context(scope: IrBuilderWithScope)
  private fun generateNewBinding(
    binding: IrBinding,
    contextualTypeKey: IrContextualTypeKey,
    accessType: AccessType,
    fieldInitKey: IrTypeKey?,
  ): IrExpression =
    with(scope) {
      val bindingKind = binding.diagnosticTypeName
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
        is GraphExtension -> generateGraphExtensionCode(binding, contextualTypeKey)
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
                for ((i = index, arg = value) in args.withIndex()) {
                  if (arg == null) {
                    continue
                  }

                  arguments[i] = arg
                }
              }

          val isSuspend = bindingGraph.isTransitivelySuspend(binding.typeKey)
          maybeTraceDirectExpression(
              constructDependenciesFirst(directExpr, isSuspend),
              contextualTypeKey,
              bindingKind,
              isSuspend = isSuspend,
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
            // Only create() includes the providers for injected members.
            if (binding.injectedMembers.isNotEmpty()) {
              trackFunctionCall(node.sourceGraph, createFunction)
            }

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

  /**
   * Initialize the class where NEW would run. A later plugin can add a class initializer even if
   * the source has none. Allocate the instance before any trailing direct field reads.
   */
  context(scope: IrBuilderWithScope)
  private fun constructDependenciesFirst(
    call: IrConstructorCall,
    isSuspend: Boolean,
  ): IrExpression {
    if (isSuspend || tracing != null) {
      return call
    }

    val marker = call.symbol.owner.initializationTrigger ?: return call
    // Keep field-only calls on the stack. Earlier reads must stay before later argument calls.
    val lastDependency =
      call.arguments.indexOfLast { argument ->
        val fieldRead = argument is IrGetField && argument.receiver is IrGetValue
        argument != null && !fieldRead
      }
    if (lastDependency < 0) {
      return call
    }

    // Keep each temporary in the enclosing call so sibling subtrees can reuse its local slot.
    return scope.irBlock {
      +irCall(marker)
      for (index in 0..lastDependency) {
        val argument = call.arguments[index] ?: continue
        val dependency = createAndAddTemporaryVariable(argument, nameHint = "dependency")
        call.arguments[index] = irGet(dependency)
      }

      +call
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
      val providerFactory = binding.providerFactory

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
              typeHint = binding.providerValueType(),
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

      if (bindingGraph.needsSuspendImpl(binding)) {
        // The shared per-class Impl delegates to the target's plain Factory<T>, which can't
        // hold suspend deps. Generate an IR-only nested impl that holds the deps directly and
        // awaits them in its suspend SAM override. Validation guarantees the SAM is suspend.
        return generateNestedAssistedImplCall(binding, contextualTypeKey, fieldInitKey)
      }

      // Example9_Factory_Impl.create(example9Provider);
      val factoryImpl = metroDeclarations.findAssistedFactoryImpl(binding.type)

      // A graph's switch can read the same shared delegate as a graph initializer.
      // Nested shards construct the delegate inline to avoid circular shard initialization.
      val effectiveFieldInitKey =
        if (receiverScope.shard != null) {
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
        val traced = tracing?.traceMembersInjectorExpression(membersInjector, targetTypeKey)
        (traced ?: membersInjector).toTargetType(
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
        val traced = tracing?.traceMembersInjectorExpression(membersInjector, targetTypeKey)
        (traced ?: membersInjector).toTargetType(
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
          val property =
            bindingPropertyContext.get(binding.contextualTypeKey)
              ?: resolveTokenBindingProperty(binding.token, accessType)
          generatePropertyAccess(property)
        } else if (binding.typeKey == node.typeKey) {
          // Self-binding. The graph provides itself.
          receiverScope.graph(thisReceiver)
        } else {
          // Check if the property is in the local context (e.g., @Includes graph input
          // parameters that are stored as fields)
          val localProperty = bindingPropertyContext.get(binding.contextualTypeKey)
          if (localProperty != null) {
            generatePropertyAccess(localProperty)
          } else {
            receiverScope.graph(thisReceiver)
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

  /** A shared getter can't await cleanup for a suspend accessor of the same child. */
  context(scope: IrBuilderWithScope)
  fun generateAccessor(
    binding: IrBinding,
    contextualTypeKey: IrContextualTypeKey,
    accessor: IrSimpleFunction,
  ): IrExpression {
    if (!accessor.isSuspend || AccessType.of(contextualTypeKey) != AccessType.INSTANCE) {
      return generateBindingCode(binding, contextualTypeKey)
    }

    // A direct creator can supply a synthetic extension binding absent from the graph.
    val target = binding.resolveAlias()

    if (target is IrBinding.GraphExtension) {
      val extension = bindingPropertyContext.graphExtensionImpls.getValue(target.typeKey)
      if (extension.needsLifecycleInit()) {
        return generateGraphExtensionCode(target, contextualTypeKey, accessor)
      }
    }

    // A sibling can expose an alias whose implementation only the parent can resolve.
    if (target is IrBinding.GraphDependency && target.token != null) {
      val property = resolveTokenBindingProperty(target.token, AccessType.INSTANCE)
      val child = bindingPropertyContext.childForSuspendAccess(property)
      if (child != null) {
        val owner = ancestorGraphAccess(checkNotNull(property.ownerGraphKey))
        return scope.irCreateExtension(child, owner, isSuspendCreator = true)
      }
    }

    return generateBindingCode(binding, contextualTypeKey)
  }

  context(scope: IrBuilderWithScope)
  private fun generateGraphExtensionCode(
    binding: IrBinding.GraphExtension,
    contextualTypeKey: IrContextualTypeKey,
    suspendAccessor: IrSimpleFunction? = null,
  ): IrExpression =
    with(scope) {
      val extensionImpl = bindingPropertyContext.graphExtensionImpls.getValue(binding.typeKey)
      val accessor = suspendAccessor ?: binding.accessor

      checkAccessorRunsInit(extensionImpl, accessor)

      // The innermost provider runs the constructor when the wrapper is invoked.
      val canSuspend = suspendAccessor != null || contextualTypeKey.isWrappedInSuspendProvider
      val creation =
        irCreateExtension(
          extensionImpl,
          receiverScope.graph(thisReceiver),
          canSuspend,
          accessor.regularParameters,
        )
      if (options.enableGraphImplClassAsReturnType) {
        // This is probably not the right spot to change the return type, but the IrClass
        // implementation is not exposed otherwise.
        accessor.returnType = creation.type
      }

      creation.toTargetType(
        actual = AccessType.INSTANCE,
        contextualTypeKey = contextualTypeKey,
        bindingKind = binding.diagnosticTypeName,
      )
    }

  /** Every creator passes the owning graph first, even from a shard or a sibling. */
  private fun IrBuilderWithScope.irCreateExtension(
    child: IrClass,
    owner: IrExpression,
    isSuspendCreator: Boolean,
    factoryParameters: List<IrValueParameter> = emptyList(),
  ): IrExpression {
    // A sibling can request the child through an alias. Its parent supplies the type arguments.
    val typeArguments = owner.type.requireSimpleType().arguments.map { it.typeOrFail }
    val construction = irCallConstructor(child.primaryConstructor!!.symbol, typeArguments)
    construction.type = child.typeWith(typeArguments)
    construction.arguments[0] = owner

    // Only factory methods supply additional instance parameters.
    for ((index, parameter = value) in factoryParameters.withIndex()) {
      construction.arguments[index + 1] = irGet(parameter)
    }

    return irInitializedGraph(child, construction, isSuspendCreator)
  }

  context(scope: IrBuilderWithScope)
  private fun generateGraphExtensionFactoryCode(
    binding: IrBinding.GraphExtensionFactory,
    contextualTypeKey: IrContextualTypeKey,
    bindingKind: String,
  ): IrExpression =
    with(scope) {
      val extensionImpl =
        bindingPropertyContext.graphExtensionImpls.getValue(binding.extensionTypeKey)
      val factoryImpl =
        extensionImpl.generatedGraphExtensionData?.factoryImpl
          ?: reportCompilerBug(
            "Expected factory implementation to be generated for graph extension factory binding",
          )

      val constructor = factoryImpl.primaryConstructor!!
      val typeArguments = node.metroGraphOrFail.typeParameters.map { it.defaultType }
      irCallConstructor(constructor.symbol, typeArguments)
        .apply {
          type = factoryImpl.typeWith(typeArguments)

          // Lookup uses the parent key recorded before the factory copied its type parameters.
          val graphBinding = bindingGraph.requireBinding(binding.dependencies.single().typeKey)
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
        val bindingProperty = resolveTokenBindingProperty(binding.token, accessType)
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
      val [bindingGetter, actual] =
        if (binding.getter != null) {
          val graphInstanceBindingProperty =
            bindingPropertyContext.get(IrContextualTypeKey(ownerKey))
              ?: reportCompilerBug(
                "No matching included type instance found for type $ownerKey while processing ${node.typeKey}",
              )

          val getterContextKey = IrContextualTypeKey.from(binding.getter)

          val graphInstanceAccess = generatePropertyAccess(graphInstanceBindingProperty)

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
                generatePropertyAccess(graphInstanceBindingProperty),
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
            for ((i = index, expr = value) in resolved.withIndex()) {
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
          for ((i = index, arg = value) in ctorArgs.withIndex()) {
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
    tracing?.traceSuspendProviderExpression(
      this,
      ProviderExpressionRequest(
        contextualTypeKey = contextualTypeKey,
        bindingKind = bindingKind,
        origin = ProviderExpressionOrigin.NewExpression,
      ),
    ) ?: this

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
                for ((i = index, expr = value) in resolved.withIndex()) {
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
          val providerFactory = binding.providerFactory
          targetParams = binding.parameters
          if (providerFactory.supportsDirectInvocation(node.metroGraphOrFail)) {
            val realFunction =
              providerFactory.realDeclaration?.expectAsOrNull<IrFunction>()
                ?: providerFactory.function
            buildSourceCall = { resolved ->
              irInvoke(
                callee = realFunction.symbol,
                args = resolved,
                typeHint = binding.providerValueType(),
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
          for ((i = index, arg = value) in ctorArgs.withIndex()) {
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
              typeHint = binding.providerValueType(),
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
      val params =
        if (function === targetParams.ir) {
          targetParams
        } else {
          function.parameters()
        }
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

      // Direct calls need the binding's type arguments for conversions such as providerAsFunction.
      // Generated helpers can request a different wrapper for the same dependency.
      val sourceDeclaration =
        when (binding) {
          is ConstructorInjected -> binding.classFactory.targetConstructor
          is Provided -> binding.providerFactory.realDeclaration
          else -> null
        }

      val paramsForCall =
        when {
          function === sourceDeclaration -> paramsToMap
          params.dispatchReceiverParameter?.type?.rawTypeOrNull()?.isObject == true ->
            params.nonDispatchParameters
          else -> params.allParameters
        }

      return paramsForCall.mapIndexed { i, param ->
        val contextualTypeKey = paramsToMap[i].contextualTypeKey
        val accessType = AccessType.of(param.contextualTypeKey)
        val dependency = bindingGraph.requireBinding(contextualTypeKey)
        if (dependency is IrBinding.Absent) {
          // A missing expression requests the parameter's default value.
          return@mapIndexed null
        }

        val providerInstance =
          bindingCode(
            dependency,
            param.contextualTypeKey,
            accessType,
            fieldInitKey,
            contextualTypeKey,
          )

        typeAsProviderArgument(
          param.contextualTypeKey,
          providerInstance,
          isAssisted = param.isAssisted,
          isGraphInstance = param.isGraphInstance,
          actualAccess = accessType,
        )
      }
    }

  private fun resolveTokenBindingProperty(
    token: ParentContext.Token,
    access: AccessType,
  ): BindingProperty {
    // Look up the correct ancestor's context by traversing the parent chain
    val ancestorContext =
      bindingPropertyContext.findAncestorContext(token.ownerGraphKey)
        ?: reportCompilerBug(
          "Cannot resolve property access token - no binding context found for ancestor ${token.ownerGraphKey}",
        )

    // A scalar owner getter can satisfy a value read through a scoped reservation.
    val key = token.contextKey
    var bindingProperty = ancestorContext.get(key)
    if (bindingProperty == null && bindingGraph.tracksScopedReads) {
      if (access == AccessType.INSTANCE) {
        bindingProperty = ancestorContext.get(key.canonicalize())
      }
    }
    if (bindingProperty == null) {
      reportCompilerBug(
        "Cannot resolve property access token - property not found for ${token.contextKey} in ${token.ownerGraphKey}",
      )
    }

    // The token's owner can reuse this property from one of its own ancestors. That ancestor holds
    // the property, so it stays the owner.
    val ownerGraphKey = bindingProperty.ownerGraphKey ?: token.ownerGraphKey
    return bindingProperty.copy(ownerGraphKey = ownerGraphKey)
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

    // Invoke the constructor in the suspend provider so it can await cleanup on rejection.
    val child =
      if (accessType == AccessType.SUSPEND_PROVIDER && wrapsGetter) {
        bindingPropertyContext.childForSuspendAccess(bindingProperty)
      } else {
        null
      }

    val defersGetter = wrapsGetter && deferGetter
    val capturesAncestor = ownerGraphKey != null && defersGetter
    if (child == null && !capturesAncestor) {
      return transform(generatePropertyAccess(bindingProperty))
    }

    return scope.irBlock {
      val owner =
        if (ownerGraphKey == null) {
          receiverScope.graph(thisReceiver)
        } else {
          val ancestor = ancestorGraphAccess(ownerGraphKey)
          irGet(createAndAddTemporaryVariable(ancestor, nameHint = "bindingOwner"))
        }

      if (child == null) {
        +transform(generatePropertyAccess(bindingProperty, owner))
      } else {
        +transform(irCreateExtension(child, owner, isSuspendCreator = true))
      }
    }
  }

  /** Accesses a binding locally or through the ancestor graph that owns it. */
  context(scope: IrBuilderWithScope)
  private fun generatePropertyAccess(
    property: BindingProperty,
    ancestor: IrExpression? = property.ownerGraphKey?.let { ancestorGraphAccess(it) },
  ): IrExpression {
    val read = receiverScope.read(thisReceiver, property, ancestor)
    val slot = property.cacheSlot ?: return read

    // Read a suspend value in the caller's suspend context. Fetching its provider never suspends.
    val isSuspend = property.storedKey.isWrappedInSuspendProvider
    val accessor =
      when {
        slot.storesProvider && isSuspend -> metroSymbols.suspendIndexedBindingCacheProvider
        slot.storesProvider -> metroSymbols.indexedBindingCacheProvider
        isSuspend -> metroSymbols.suspendIndexedBindingCacheGet
        else -> metroSymbols.indexedBindingCacheGet
      }

    // A direct map keeps its declared value wrappers, such as Map<String, Lazy<Account>>.
    val valueType = property.storedKey.canonicalize().toIrType()
    val resultType =
      when {
        !slot.storesProvider -> valueType
        isSuspend -> metroSymbols.metroSuspendProvider.typeWith(valueType)
        else -> metroSymbols.metroProvider.typeWith(valueType)
      }

    return scope.irInvoke(
      dispatchReceiver = read,
      callee = accessor,
      typeHint = resultType,
      typeArgs = listOf(valueType),
      args = listOf(scope.irInt(slot.index)),
    )
  }

  context(scope: IrBuilderWithScope)
  internal fun ancestorGraphAccess(ownerGraphKey: IrTypeKey): IrExpression =
    bindingPropertyContext.ancestor(receiverScope.graph(thisReceiver), ownerGraphKey)
}
