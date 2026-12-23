// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.capitalizeUS
import dev.zacsweers.metro.compiler.ir.FactoryParameterField
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MemberInjectClass
import dev.zacsweers.metro.compiler.ir.asCanonicalProviderKey
import dev.zacsweers.metro.compiler.ir.buildBlockBody
import dev.zacsweers.metro.compiler.ir.copyTo
import dev.zacsweers.metro.compiler.ir.createAndAddTemporaryVariable
import dev.zacsweers.metro.compiler.ir.deepRemapperFor
import dev.zacsweers.metro.compiler.ir.graph.expressions.BindingExpressionGenerator.AccessType
import dev.zacsweers.metro.compiler.ir.irExprBodySafe
import dev.zacsweers.metro.compiler.ir.parameters.Parameter
import dev.zacsweers.metro.compiler.ir.parameters.Parameter.AssistedParameterKey.Companion.toAssistedParameterKey
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.remapTypes
import dev.zacsweers.metro.compiler.ir.parametersAsProviderArguments
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.setDispatchReceiver
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import dev.zacsweers.metro.compiler.ir.transformers.addMemberInjection
import dev.zacsweers.metro.compiler.ir.typeAsProviderArgument
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
import dev.zacsweers.metro.compiler.ir.withIrBuilder
import dev.zacsweers.metro.compiler.newName
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.declarations.addConstructor
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.builders.declarations.addProperty
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irDelegatingConstructorCall
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetField
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.irSetField
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.copyTypeParametersFrom
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.remapTypes

/**
 * Generates IR-only private nested `SuspendFactory<T>` classes on a graph impl for bindings that
 * are *transitively* suspend in this graph but whose source declaration is not itself suspend, such
 * as a non-suspend `@Provides` or a constructor-injected class whose deps resolve suspend bindings.
 *
 * The nested class takes only the binding's dependencies and holds no graph reference. Each dep is
 * held as a `SuspendProvider<X>` when `X` is suspend in this graph, or a `Provider<X>` otherwise.
 * Dispatch receivers are held as plain instances. Its suspend `invoke()` awaits the suspend deps
 * and calls the source constructor/function directly.
 *
 * Example:
 * ```kotlin
 * class Graph_Impl : Graph {
 *   private class ProvideIntSuspendFactory(
 *     private val s: SuspendProvider<String>,
 *   ) : SuspendFactory<Int> {
 *     override suspend fun invoke(): Int = provideInt(s())
 *   }
 * }
 * ```
 *
 * These classes are generated per graph, only for bindings that need one (bindings stored in
 * `SuspendProvider<T>` fields), so bytecode cost scales with actual usage. They are not registered
 * in metadata.
 */
internal class GraphSuspendFactoryGenerator(
  metroContext: IrMetroContext,
  private val graphClass: IrClass,
  private val bindingGraph: IrBindingGraph,
  private val classNameAllocator: NameAllocator,
) : IrMetroContext by metroContext {

  /** [dependencies] lists the supplied parameters in the private constructor's field order. */
  class NestedSuspendFactory(
    val constructor: IrConstructor,
    val dependencies: List<Parameter>,
  )

  private val cache = mutableMapOf<IrTypeKey, NestedSuspendFactory>()

  /**
   * Returns (creating if needed) the nested suspend factory for [binding].
   *
   * @param orderedParams the source callable's parameters in call order, the same order
   *   `generateBindingArguments` maps args (dispatch receiver for non-object provides, context
   *   params, extension receiver, regular params; assisted excluded).
   * @param buildSourceCall builds the source constructor/function call given resolved arg
   *   expressions aligned with [orderedParams]. A null entry requests the Kotlin default.
   */
  fun getOrGenerate(
    binding: IrBinding,
    orderedParams: List<Parameter>,
    buildSourceCall: IrBuilderWithScope.(args: List<IrExpression?>) -> IrExpression,
  ): NestedSuspendFactory =
    cache.getOrPut(binding.typeKey) { generate(binding, orderedParams, buildSourceCall) }

  private fun buildShell(name: String, supertype: IrType): IrClass =
    irFactory
      .buildClass {
        this.name = classNameAllocator.newName(name).asName()
        visibility = DescriptorVisibilities.PRIVATE
      }
      .apply {
        graphClass.addChild(this)
        typeParameters = copyTypeParametersFrom(graphClass)
        createThisReceiverParameter()
        superTypes = listOf(irBuiltIns.anyType, supertype)
      }

  /** The nested class owns the types used in its fields, supertypes and generated calls. */
  private fun IrClass.remapGraphTypes() {
    if (typeParameters.isNotEmpty()) {
      remapTypes(typeRemapperFor(typeParameters.map { it.defaultType }, graphClass))
    }
  }

  /** A binding overrides the Kotlin default when the graph supplies one. */
  private fun usesDefault(param: Parameter): Boolean =
    param.hasDefault && bindingGraph.requireBinding(param.contextualTypeKey) is IrBinding.Absent

  /**
   * Adds a primary constructor with one parameter and backing field per entry in [dependencies].
   * Each entry in [fieldsByParam] records how to read the corresponding field.
   *
   * The factory holds the graph or container instance directly. Dependencies include the extension
   * receiver. Each is held as a SuspendProvider<X> when it suspends in this graph, or as a
   * Provider<X> otherwise. Declared wrappers keep their type.
   */
  private fun IrClass.addDepsConstructor(
    dependencies: List<Parameter>,
    fieldsByParam: MutableMap<Parameter, FactoryParameterField>,
  ): IrConstructor {
    val factoryClass = this
    return addConstructor { isPrimary = true }
      .apply {
        val fieldNameAllocator = NameAllocator(mode = NameAllocator.Mode.COUNT)
        val factoryThisReceiver = factoryClass.thisReceiverOrFail
        val paramInits = ArrayList<Pair<IrValueParameter, IrField>>()

        for (param in dependencies) {
          val holdInstance = param.isGraphInstance || param.kind == IrParameterKind.DispatchReceiver
          val ctxKey = param.contextualTypeKey
          val fieldKey =
            if (holdInstance) {
              ctxKey
            } else {
              val defaultUsesSuspendProvider = bindingGraph.isTransitivelySuspend(ctxKey.typeKey)
              val usesSuspendProvider =
                ctxKey.wrappedType.usesSuspendProvider(defaultUsesSuspendProvider)
              ctxKey.asCanonicalProviderKey(usesSuspendProvider)
            }
          val fieldType = fieldKey.toIrType()
          val valueParam =
            addValueParameter(
              name = fieldNameAllocator.newName(param.name.asString()).asName(),
              type = fieldType,
            )
          val property =
            factoryClass
              .addProperty {
                name = valueParam.name
                visibility = DescriptorVisibilities.PRIVATE
              }
              .apply { with(compatContext) { addBackingFieldCompat { type = fieldType } } }
          val field = property.backingField!!
          paramInits += valueParam to field
          fieldsByParam[param] = FactoryParameterField(param, field, AccessType.of(fieldKey))
        }

        buildBlockBody {
          +irDelegatingConstructorCall(irBuiltIns.anyClass.owner.primaryConstructor!!)
          for ((valueParam, field) in paramInits) {
            +irSetField(irGet(factoryThisReceiver), field, irGet(valueParam))
          }
        }
      }
  }

  /** Only omitted defaults lack a field. Keep their positions in the source call. */
  private fun IrBuilderWithScope.sourceArgument(
    dependency: FactoryParameterField?,
    receiver: IrValueParameter,
  ): IrExpression? {
    val (param, field, access) = dependency ?: return null

    return typeAsProviderArgument(
      param.contextualTypeKey,
      irGetField(irGet(receiver), field),
      isAssisted = false,
      isGraphInstance = param.isGraphInstance,
      actualAccess = access,
    )
  }

  private fun generate(
    binding: IrBinding,
    orderedParams: List<Parameter>,
    buildSourceCall: IrBuilderWithScope.(args: List<IrExpression?>) -> IrExpression,
  ): NestedSuspendFactory {
    val boundType = binding.typeKey.type

    val factoryClass =
      buildShell(
        binding.nameHint.capitalizeUS() + "SuspendFactory",
        metroSymbols.metroSuspendFactory.typeWith(boundType),
      )

    val dependencies = orderedParams.filterNot(::usesDefault)
    val fieldsByParam = mutableMapOf<Parameter, FactoryParameterField>()
    val constructor = factoryClass.addDepsConstructor(dependencies, fieldsByParam)

    // suspend override fun invoke(): T
    factoryClass
      .addFunction {
        name = MetroIds.Names.invoke
        returnType = boundType
        isSuspend = true
      }
      .apply {
        isOperator = true
        val localDispatchReceiver =
          factoryClass.thisReceiverOrFail.copyTo(this, type = factoryClass.defaultType)
        setDispatchReceiver(localDispatchReceiver)
        overriddenSymbols = listOf(metroSymbols.suspendProviderInvoke)

        body =
          withIrBuilder(symbol) {
            val args = orderedParams.map { param ->
              sourceArgument(fieldsByParam[param], localDispatchReceiver)
            }

            irExprBodySafe(buildSourceCall(args))
          }
      }

    factoryClass.remapGraphTypes()
    return NestedSuspendFactory(constructor, dependencies)
  }

  /**
   * Returns (creating if needed) an IR-only private nested impl of [binding]'s assisted factory
   * interface for graphs where the target consumes suspend bindings. Unlike the shared per-class
   * `*_Impl` (which delegates to the target's plain `Factory<T>`), this impl holds the target's
   * non-assisted deps directly as `SuspendProvider<X>` or `Provider<X>`, based on graph resolution.
   * Its suspend SAM override awaits them before calling the target constructor. If the target has
   *
   * @param injectors the target's member injectors (target class plus its `HasMemberInjections`
   *   supertypes), used to run member injection after construction.
   * @param buildTargetCall builds the target constructor call given resolved args aligned with the
   *   target constructor's full parameter list (assisted + non-assisted, in declaration order).
   * @Inject members, the override injects them after construction. Those member deps are guaranteed
   *   non-suspend (suspend member deps are rejected earlier), so they are held as `Provider<X>`
   *   fields.
   */
  fun getOrGenerateAssistedImpl(
    binding: IrBinding.AssistedFactory,
    injectors: List<MemberInjectClass>,
    buildTargetCall: IrBuilderWithScope.(args: List<IrExpression?>) -> IrExpression,
  ): NestedSuspendFactory =
    cache.getOrPut(binding.typeKey) { generateAssistedImpl(binding, injectors, buildTargetCall) }

  /** Resolve declared and inherited member types before choosing the factory's provider fields. */
  private fun memberInjections(
    target: IrBinding.ConstructorInjected,
    injectors: List<MemberInjectClass>,
  ): List<Pair<IrSimpleFunction, Parameters>> {
    if (injectors.isEmpty()) {
      return emptyList()
    }

    val remapper = target.type.deepRemapperFor(target.typeKey.type)
    return injectors
      .filter { it.injectorClass != null }
      .flatMap { injector ->
        injector.declaredInjectFunctions.map { (function, params) ->
          function to params.remapTypes(remapper)
        }
      }
  }

  private fun generateAssistedImpl(
    binding: IrBinding.AssistedFactory,
    injectors: List<MemberInjectClass>,
    buildTargetCall: IrBuilderWithScope.(args: List<IrExpression?>) -> IrExpression,
  ): NestedSuspendFactory {
    val target = binding.targetBinding
    val samFunction = binding.function
    val ctorParams = target.classFactory.targetFunctionParameters.regularParameters
    val nonAssistedParams = ctorParams.filterNot { it.isAssisted || usesDefault(it) }

    // Member injection plan: each static inject function with its (non-suspend) member deps. The
    // deps become extra constructor fields so the override can resolve them after construction.
    val injectFunctions = memberInjections(target, injectors)
    val memberParams = injectFunctions.flatMap { (_, params) -> params.regularParameters }

    // A generic @AssistedFactory interface leaves type-parameter references in the SAM's copied
    // parameter and return types. Resolve them against the requested factory type first.
    // The result can still refer to the graph's own type parameters.
    val samTypeRemapper =
      typeRemapperFor(
        (binding.typeKey.type as? IrSimpleType)?.arguments?.mapNotNull { it.typeOrNull }.orEmpty(),
        binding.type,
      )

    val implClass =
      buildShell(binding.nameHint.capitalizeUS() + "SuspendImpl", binding.typeKey.type)

    // One combined constructor holds fields for both the target's non-assisted ctor deps and its
    // member deps, in that order. The call site supplies args in the same order.
    val combinedParams = nonAssistedParams + memberParams
    val fieldsByParam = mutableMapOf<Parameter, FactoryParameterField>()
    val constructor = implClass.addDepsConstructor(combinedParams, fieldsByParam)

    // Suspend SAM override: assisted params flow straight through to the target constructor,
    // non-assisted deps resolve from the fields.
    implClass
      .addFunction {
        name = samFunction.name
        returnType = samTypeRemapper.remapType(samFunction.returnType)
        isSuspend = samFunction.isSuspend
      }
      .apply {
        val localDispatchReceiver =
          implClass.thisReceiverOrFail.copyTo(this, type = implClass.defaultType)
        setDispatchReceiver(localDispatchReceiver)
        overriddenSymbols = listOf(samFunction.symbol)

        val samValueParams =
          samFunction.regularParameters.map { samParam ->
            addValueParameter(name = samParam.name, type = samTypeRemapper.remapType(samParam.type))
          }
        // Match SAM params to the target constructor's assisted params by assisted key
        // (type + @Assisted identifier), same as AssistedFactoryTransformer.
        val samParamsByKey =
          samFunction.regularParameters
            .mapIndexed { i, samParam ->
              val typeKey = binding.parameters.regularParameters[i].typeKey
              samParam.toAssistedParameterKey(metroSymbols, typeKey) to samValueParams[i]
            }
            .toMap()

        val overrideFunction = this
        body =
          withIrBuilder(symbol) {
            val ctorArgs = ctorParams.map { param ->
              if (param.isAssisted) {
                val samParam =
                  samParamsByKey[param.assistedParameterKey]
                    ?: reportCompilerBug(
                      "Could not find matching assisted parameter for ${param.assistedParameterKey} on ${implClass.name}",
                    )
                irGet(samParam)
              } else {
                sourceArgument(fieldsByParam[param], localDispatchReceiver)
              }
            }
            if (injectFunctions.isEmpty()) {
              irExprBodySafe(buildTargetCall(ctorArgs))
            } else {
              // Construct the target, run member injection, then return the instance. Mirrors the
              // ordinary factory's generated invoke() member-injection sequence.
              irBlockBody {
                val instance = createAndAddTemporaryVariable(buildTargetCall(ctorArgs))
                addMemberInjection(
                  callingFunction = overrideFunction,
                  instanceReceiver = instance,
                  injectFunctions = injectFunctions,
                ) { parameters, _ ->
                  parametersAsProviderArguments(
                    parameters = parameters,
                    receiver = localDispatchReceiver,
                    parametersToFields = fieldsByParam,
                  )
                }
                +irReturn(irGet(instance))
              }
            }
          }
      }

    implClass.remapGraphTypes()
    return NestedSuspendFactory(constructor, combinedParams)
  }
}
