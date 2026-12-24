// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.CompanionMode
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import dev.zacsweers.metro.compiler.ir.parameters.remapTypes as remapParameterTypes
import dev.zacsweers.metro.compiler.ir.parameters.wrapInProvider
import dev.zacsweers.metro.compiler.ir.transformers.factoryHelperDeclarationContainer
import dev.zacsweers.metro.compiler.proto.SignatureCarrier
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithVisibility
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.symbols.IrFunctionSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.remapTypes
import org.jetbrains.kotlin.ir.util.simpleFunctions
import org.jetbrains.kotlin.name.Name

/**
 * An applied factory fixes its container and function type arguments. Each helper caches its last
 * requested type so a graph can reuse both the instance and provider signatures.
 */
internal sealed class IrMetroFactory {
  private var createSignature: ResolvedCreator? = null
  private var newInstanceSignature: ResolvedCreator? = null

  abstract val function: IrFunction

  /**
   * The real, non-synthetic function for invocation. Used when direct function calls are used, as
   * it may have extra metadata like JvmName annotations.
   */
  abstract val realDeclaration: IrDeclaration?
  abstract val factoryClass: IrClass

  /** The class that declares [factoryClass]'s `create()` and `newInstance`-style helpers. */
  abstract val helperOwner: IrClass

  context(_: IrMetroContext)
  abstract fun supportsDirectInvocation(from: IrDeclarationWithVisibility): Boolean

  open val createFunctionNames: Set<Name>
    get() = setOf(MetroIds.Names.create)

  abstract val isDaggerFactory: Boolean

  open val creatorTypeArguments: List<IrType>?
    get() = null

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  fun invokeCreateExpression(
    typeKey: IrTypeKey,
    computeArgs:
      IrBuilderWithScope.(createFunction: IrSimpleFunction, parameters: Parameters) -> List<
          IrExpression?,
        >,
  ): IrExpression {
    // A reified provider's factory can't call it, so the graph must never instantiate it.
    if (this is ProviderFactory.Metro && isReified) {
      reportCompilerBug(
        "Reified provider $callableId must be called directly for $typeKey. Its factory can't " +
          "call it and must never be instantiated.",
      )
    }

    val expr = createSignatureFor(typeKey).invoke(computeArgs)
    with(scope) {
      // Wrap in a metro provider if this is a provider
      return if (isDaggerFactory && factoryClass.defaultType.implementsProviderType()) {
        with(context.metroSymbols.providerTypeConverter) {
          val type = typeKey.type.wrapInProvider(context.metroSymbols.metroProvider)
          expr.convertTo(
            type.asContextualTypeKey(null, false, false, null),
            providerType =
              typeKey.type.wrapInProvider(
                context.metroSymbols.requireDaggerSymbols().jakartaProvider,
              ),
          )
        }
      } else {
        expr
      }
    }
  }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  fun invokeNewInstanceExpression(
    typeKey: IrTypeKey,
    name: Name,
    computeArgs:
      IrBuilderWithScope.(createFunction: IrSimpleFunction, parameters: Parameters) -> List<
          IrExpression?,
        >,
  ): IrExpression {
    val signature = newInstanceSignature
    if (signature?.function?.name == name && signature.targetType == typeKey.type) {
      return signature.invoke(computeArgs)
    }

    val resolved =
      resolveCreator(typeKey, name) { it.name == name && !it.isFactoryCreate(factoryClass) }
    newInstanceSignature = resolved
    return resolved.invoke(computeArgs)
  }

  /**
   * Returns the arguments `create()` would receive for [typeKey], without calling it. They're the
   * dependency providers a factory instance holds.
   *
   * Some providers can't use their factory. A reified provider's factory can't be instantiated, for
   * example. The graph reads these providers itself so the provider it builds holds the same things
   * a factory would.
   */
  context(context: IrMetroContext, scope: IrBuilderWithScope)
  fun <T> createArguments(
    typeKey: IrTypeKey,
    computeArgs: IrBuilderWithScope.(createFunction: IrSimpleFunction, parameters: Parameters) -> T,
  ): T {
    val creator = createSignatureFor(typeKey)
    return scope.computeArgs(creator.function, creator.parameters)
  }

  /** A factory can share one provider across several constructor arguments. */
  context(context: IrMetroContext)
  fun createArgumentCount(typeKey: IrTypeKey): Int =
    createSignatureFor(typeKey).parameters.nonDispatchParameters.size

  context(context: IrMetroContext)
  private fun createSignatureFor(typeKey: IrTypeKey): ResolvedCreator {
    val signature = createSignature
    if (signature?.targetType == typeKey.type) {
      return signature
    }

    val resolved =
      resolveCreator(typeKey, MetroIds.Names.create) {
        if (this is ProviderFactory.Metro) {
          it.isFactoryCreate(factoryClass)
        } else {
          it.name in createFunctionNames
        }
      }
    createSignature = resolved
    return resolved
  }

  /** Specialize only the types used by the call. The helper declaration stays untouched. */
  context(context: IrMetroContext)
  private fun resolveCreator(
    typeKey: IrTypeKey,
    expectedCreatorDescription: Name,
    functionPredicate: (IrFunction) -> Boolean,
  ): ResolvedCreator {
    val creatorClass = helperOwner
    // Companion-block helpers can share a name with instance members of the factory class.
    val createFunction =
      creatorClass.simpleFunctions().firstOrNull { it.isStaticIsh && functionPredicate(it) }
        ?: reportCompilerBug(
          "No matching creator function for '$expectedCreatorDescription' found in ${factoryClass.classId} with typeKey $typeKey. Available are ${creatorClass.simpleFunctions().joinToString { it.name.asString() }}",
        )

    val factory = this@IrMetroFactory
    val concreteTypes = creatorTypeArguments
    val remapper =
      if (concreteTypes != null) {
        val isAppliedView =
          factory is ProviderFactory.Metro && factory.functionTypeArguments != null
        val sizesDiffer = concreteTypes.size != createFunction.typeParameters.size
        if (isAppliedView && sizesDiffer) {
          reportCompilerBug(
            "Creator ${createFunction.name} in ${factoryClass.classId} declares " +
              "${createFunction.typeParameters.size} type parameters but got " +
              "${concreteTypes.size} type arguments",
          )
        }

        typeRemapperFor(concreteTypes, createFunction)
      } else {
        // Inferring from the key only works when the creator's type parameters are the key's
        // type arguments. A generic provider's function type parameters can sit anywhere in it.
        val hasFunctionTypeParameters =
          factory is ProviderFactory.Metro && factory.functionTypeParameters.isNotEmpty()
        if (hasFunctionTypeParameters) {
          reportCompilerBug(
            "Generic provider factory ${factoryClass.classId} needs explicit creator type " +
              "arguments for $typeKey",
          )
        }

        if (createFunction.typeParameters.isEmpty()) {
          NOOP_TYPE_REMAPPER
        } else {
          createFunction.typeRemapperFor(typeKey.type)
        }
      }

    val typeArguments =
      createFunction.typeParameters.map { typeParameter ->
        remapper.remapType(typeParameter.defaultType)
      }

    var parameters = createFunction.parameters(remapper)
    if (isDaggerFactory) {
      // Dagger factories don't copy over qualifiers from their source parameters.
      parameters =
        parameters.overlayQualifiers(function.parameters.map { it.qualifierAnnotation() })
    }

    return ResolvedCreator(
      function = createFunction,
      targetType = typeKey.type,
      returnType = remapper.remapType(createFunction.returnType),
      typeArguments = typeArguments,
      parameters = parameters,
    )
  }
}

/** The signature of a factory helper for one requested type. Each call builds its own IR. */
private class ResolvedCreator(
  val function: IrSimpleFunction,
  val targetType: IrType,
  val returnType: IrType,
  val typeArguments: List<IrType>,
  val parameters: Parameters,
) {
  context(scope: IrBuilderWithScope)
  fun invoke(
    computeArgs: IrBuilderWithScope.(IrSimpleFunction, Parameters) -> List<IrExpression?>,
  ): IrExpression {
    val args = scope.computeArgs(function, parameters)
    return scope.irInvoke(
      callee = function.symbol,
      args = args,
      typeHint = returnType,
      typeArgs = typeArguments,
    )
  }
}

/** Uses the generated factory's dependency signature when the source has default parameters. */
context(context: IrMetroContext)
internal fun Parameters.withDaggerFactorySignature(
  factoryClass: IrClass,
  newInstanceName: Name,
): Parameters {
  val sourceFunction = checkNotNull(ir)
  if (sourceFunction.parameters.none { it.defaultValue != null }) {
    return this
  }

  val newInstanceFunction =
    factoryClass
      .requireStaticIshDeclarationContainer()
      .requireStaticIshFunction(newInstanceName.asString())
  val declaringType =
    if (sourceFunction is IrConstructor) {
      sourceFunction.returnType
    } else {
      dispatchReceiverParameter?.type ?: sourceFunction.parentAsClass.defaultType
    }
  val remapper = newInstanceFunction.typeRemapperFor(declaringType)
  val factoryParameters = newInstanceFunction.regularParameters
  // Generated provider methods put their module instance before the source parameters.
  val parameterOffset = factoryParameters.size - regularParameters.size
  val parameters = regularParameters.mapIndexed { index, parameter ->
    val factoryParameter = factoryParameters[index + parameterOffset]
    val factoryType = remapper.remapType(factoryParameter.type)
    val contextKey =
      factoryType.asContextualTypeKey(
        qualifierAnnotation = parameter.typeKey.qualifier,
        hasDefault = factoryParameter.hasMetroDefault(),
        patchMutableCollections = false,
        declaration = factoryParameter,
      )
    parameter.copy(contextualTypeKey = contextKey)
  }
  return copy(regularParameters = parameters)
}

internal sealed class ClassFactory : IrMetroFactory() {
  abstract val invokeFunctionSymbol: IrFunctionSymbol
  abstract val targetFunctionParameters: Parameters
  abstract val isAssistedInject: Boolean

  /**
   * The actual constructor to call for direct invocation. For MetroFactory, this is the injectable
   * constructor. For DaggerFactory, this is the [function] cast to IrConstructor.
   */
  abstract val targetConstructor: IrConstructor?

  override val realDeclaration: IrConstructor?
    get() = targetConstructor

  /**
   * Returns true if the constructor itself can be called directly (not via factory static method).
   * This requires the constructor to be public and accessible.
   */
  context(_: IrMetroContext)
  override fun supportsDirectInvocation(from: IrDeclarationWithVisibility): Boolean {
    return targetConstructor?.isVisibleTo(from) == true
  }

  context(context: IrMetroContext)
  abstract fun remapTypes(typeRemapper: TypeRemapper): ClassFactory

  class MetroFactory(
    override val factoryClass: IrClass,
    override val targetFunctionParameters: Parameters,
    override val targetConstructor: IrConstructor?,
    val signatureCarrier: SignatureCarrier,
    /** The producer's mode, which can differ from this compilation's mode. */
    private val companionMode: CompanionMode,
  ) : ClassFactory() {
    override val function: IrSimpleFunction = targetFunctionParameters.ir!! as IrSimpleFunction
    override val isDaggerFactory: Boolean = false

    override val helperOwner: IrClass by irLazy {
      factoryClass.factoryHelperDeclarationContainer(companionMode)
    }

    override val isAssistedInject: Boolean by irLazy {
      // Check if the factory has the @AssistedMarker annotation
      factoryClass.hasAnnotation(MetroIds.ClassIds.metroAssistedMarker)
    }

    override val invokeFunctionSymbol: IrFunctionSymbol by irLazy {
      factoryClass.requireSimpleFunction(MetroIds.StringNames.INVOKE)
    }

    context(context: IrMetroContext)
    override fun remapTypes(typeRemapper: TypeRemapper): MetroFactory {
      if (factoryClass.typeParameters.isEmpty()) return this

      val sourceClass = factoryClass.parentAsClass
      val concreteTypes = sourceClass.typeParameters.map { typeRemapper.remapType(it.defaultType) }
      val functionTypeRemapper =
        typeRemapperFor(
          concreteTypes,
          sourceClass,
          factoryClass,
          function,
        )
      val remappedParameters = targetFunctionParameters.remapParameterTypes(functionTypeRemapper)
      return MetroFactory(
        factoryClass,
        remappedParameters,
        targetConstructor,
        signatureCarrier,
        companionMode,
      )
    }
  }

  class DaggerFactory(
    private val metroContext: IrMetroContext,
    override val factoryClass: IrClass,
    override val targetConstructor: IrConstructor,
    constructorParameters: Parameters,
  ) : ClassFactory() {
    override val targetFunctionParameters: Parameters by irLazy {
      context(metroContext) {
        constructorParameters.withDaggerFactorySignature(factoryClass, MetroIds.Names.newInstance)
      }
    }

    override val function: IrConstructor = targetConstructor

    // Dagger and Anvil record no helper owner, so this reads the factory's shape.
    override val helperOwner: IrClass by irLazy {
      factoryClass.requireStaticIshDeclarationContainer()
    }

    override val createFunctionNames: Set<Name> =
      setOf(MetroIds.Names.create, MetroIds.Names.createFactoryProvider)
    override val isAssistedInject: Boolean by irLazy {
      // Check if the constructor has an @AssistedInject annotation
      function.hasAnnotation(MetroIds.ClassIds.daggerAssistedInject)
    }

    override val invokeFunctionSymbol: IrFunctionSymbol
      get() = factoryClass.requireSimpleFunction(MetroIds.StringNames.GET)

    override val isDaggerFactory: Boolean = true

    context(context: IrMetroContext)
    override fun remapTypes(typeRemapper: TypeRemapper): DaggerFactory {
      if (factoryClass.typeParameters.isEmpty()) return this

      // TODO can we pass the remapper in?
      val newFunction =
        targetConstructor.deepCopyWithSymbols(factoryClass).also { it.remapTypes(typeRemapper) }
      return DaggerFactory(metroContext, factoryClass, targetConstructor, newFunction.parameters())
    }
  }
}
