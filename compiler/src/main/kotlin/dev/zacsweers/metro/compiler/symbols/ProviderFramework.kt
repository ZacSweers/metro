// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.symbols

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.allSupertypesSequence
import dev.zacsweers.metro.compiler.ir.createAndAddTemporaryVariable
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irLambda
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.parameters.wrapInProvider
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.requireSimpleFunction
import dev.zacsweers.metro.compiler.ir.requireSimpleType
import dev.zacsweers.metro.compiler.ir.toIrType
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.parent
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.dumpKotlinLike
import org.jetbrains.kotlin.ir.util.patchDeclarationParents
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.platform.isJs

/**
 * Represents a provider/lazy framework that can convert to/from Metro's canonical types.
 *
 * Think of this like a Moshi JSON adapter - every framework knows how to convert its types to/from
 * Metro Provider (the canonical representation).
 *
 * To add a new framework:
 * 1. Implement this interface
 * 2. Provide ClassIds for your provider/lazy types
 * 3. Implement conversion to/from Metro Provider
 * 4. Register the class IDs in [Symbols.providerTypeConverter]
 */
internal sealed interface ProviderFramework {
  /**
   * Handles conversion within the same framework (e.g., Provider -> Lazy in the same framework).
   *
   * This is a fast path optimization when source and target are from the same framework.
   *
   * @param sourceClassId the ClassId of the source expression's type
   * @param targetClassId the ClassId of the target type
   */
  context(context: IrMetroContext, scope: IrBuilderWithScope)
  fun IrExpression.handleSameFramework(
    targetKey: IrContextualTypeKey,
    sourceClassId: ClassId?,
    targetClassId: ClassId?,
  ): IrExpression

  /**
   * Converts a Metro provider to this framework's equivalent type.
   *
   * @param providerType the semantic provider type to use for framework selection. This can differ
   *   from the provider expression's concrete type when generated metadata only exposes a concrete
   *   factory class.
   * @param targetClassId the ClassId of the target type
   */
  context(context: IrMetroContext, scope: IrBuilderWithScope)
  fun fromMetroProvider(
    provider: IrExpression,
    targetKey: IrContextualTypeKey,
    targetClassId: ClassId?,
    providerType: IrType = provider.type,
  ): IrExpression

  /**
   * Converts this framework's provider to a Metro provider.
   *
   * @param providerType the semantic provider type to convert from. This can differ from the
   *   expression's concrete type when generated metadata only exposes a factory class.
   * @param sourceClassId the ClassId of [providerType]
   */
  context(context: IrMetroContext, scope: IrBuilderWithScope)
  fun IrExpression.toMetroProvider(providerType: IrType, sourceClassId: ClassId?): IrExpression
}

/**
 * Metro's provider framework - the canonical representation.
 *
 * All conversions route through Metro Provider, so this framework has the simplest implementation -
 * mostly no-ops for conversions.
 */
internal class MetroProviderFramework(
  private val metroFrameworkSymbols: MetroFrameworkSymbols,
  private val enableFunctionProviders: Boolean,
) : ProviderFramework {

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun IrExpression.handleSameFramework(
    targetKey: IrContextualTypeKey,
    sourceClassId: ClassId?,
    targetClassId: ClassId?,
  ): IrExpression {
    val provider = this@handleSameFramework

    // Metro Provider -> Kotlin Lazy
    if (targetClassId == MetroIds.ClassIds.Lazy) {
      return provider.toLazy(targetKey)
    }

    if (!enableFunctionProviders || sourceClassId == targetClassId) {
      return provider
    }

    // Provider -> Function0
    if (targetClassId == MetroIds.ClassIds.function0) {
      return provider.toFunctionType(targetKey)
    }

    // Function0 -> Provider
    if (sourceClassId == MetroIds.ClassIds.function0) {
      return provider.toMetroProvider(providerType = provider.type, sourceClassId = sourceClassId)
    }

    // SuspendProvider -> SuspendFunction0
    if (targetClassId == MetroIds.ClassIds.suspendFunction0) {
      return provider.toSuspendFunctionType(targetKey)
    }

    // SuspendFunction0 -> SuspendProvider
    if (
      sourceClassId == MetroIds.ClassIds.suspendFunction0 &&
        targetClassId == MetroIds.ClassIds.metroSuspendProvider
    ) {
      return provider.fromSuspendFunctionToSuspendProvider(targetKey)
    }

    return provider
  }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun fromMetroProvider(
    provider: IrExpression,
    targetKey: IrContextualTypeKey,
    targetClassId: ClassId?,
    providerType: IrType,
  ): IrExpression {
    // Metro Provider -> Kotlin Lazy
    if (targetClassId == MetroIds.ClassIds.Lazy) {
      return provider.toLazy(targetKey, providerType)
    }

    // Metro Provider -> Function0
    if (enableFunctionProviders && targetClassId == MetroIds.ClassIds.function0) {
      return provider.toFunctionType(targetKey)
    }

    // Metro Provider -> SuspendFunction0 (not a valid conversion path,
    // SuspendProvider conversions go through handleSameFramework)

    // Metro Provider -> Metro Provider (no conversion)
    return provider
  }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun IrExpression.toMetroProvider(
    providerType: IrType,
    sourceClassId: ClassId?,
  ): IrExpression {
    // Function0 -> Metro Provider: wrap with provider(fn)
    if (sourceClassId == MetroIds.ClassIds.function0) {
      val fn = this
      val valueType =
        (providerType as IrSimpleType).arguments[0].typeOrNull
          ?: reportCompilerBug(
            "Function0 type missing type argument: ${providerType.dumpKotlinLike()}",
          )

      return with(scope) {
        irInvoke(
          dispatchReceiver = null,
          callee = context.metroSymbols.metroProviderFunction,
          typeHint = valueType.wrapInProvider(context.metroSymbols.metroProvider),
          typeArgs = listOf(valueType),
          args = listOf(fn),
        )
      }
    }

    // Already a Metro provider - no conversion needed
    return this
  }

  /**
   * Converts a Metro Provider to Function0.
   *
   * On non-JS platforms, Provider implements () -> T, so no conversion is needed. On JS, Provider
   * does not implement () -> T, so we wrap it in a lambda: `{ provider.invoke() }`.
   */
  context(context: IrMetroContext, scope: IrBuilderWithScope)
  private fun IrExpression.toFunctionType(targetKey: IrContextualTypeKey): IrExpression {
    val provider = this
    return if (context.platform.isJs()) {
      // JS: Provider does not implement () -> T, wrap in a lambda
      // For Provider<Lazy<Int>>, invoke() returns Lazy<Int>, not Int.
      val valueType =
        (provider.type as? IrSimpleType)?.arguments?.firstOrNull()?.typeOrNull
          ?: targetKey.immediateValueType()
      // Prefer the runtime helper so each site is a call instead of its own closure.
      context.metroSymbols.providerAsFunction?.let { helper ->
        return scope.irInvoke(
          callee = helper,
          typeHint = targetKey.toIrType(),
          typeArgs = listOf(valueType),
          args = listOf(provider),
        )
      }
      with(scope) {
        irBlock(resultType = targetKey.toIrType()) {
          val capturedProvider = createAndAddTemporaryVariable(provider, nameHint = "provider")
          +irLambda(
              parent = scope.parent,
              receiverParameter = null,
              valueParameters = emptyList(),
              returnType = valueType,
            ) {
              +irReturn(
                irInvoke(
                  irGet(capturedProvider),
                  callee = context.metroSymbols.providerInvoke,
                  typeHint = valueType,
                ),
              )
            }
            .also { it.function.body?.patchDeclarationParents(it.function) }
        }
      }
    } else {
      // Non-JS: Provider implements () -> T, no conversion needed
      provider
    }
  }

  /**
   * Converts a SuspendProvider to SuspendFunction0 (`suspend () -> T`).
   *
   * On non-JS platforms, a SuspendProvider IS-A `suspend () -> T`, so no conversion is needed. On
   * JS, invocation through a function TYPE compiles to a direct JS call, and a class instance
   * implementing the fun interface is not a callable JS function. It throws TypeError at runtime.
   * Wrap it in a real suspend lambda so the value handed to `suspend () -> T` sites is directly
   * callable.
   */
  context(context: IrMetroContext, scope: IrBuilderWithScope)
  private fun IrExpression.toSuspendFunctionType(targetKey: IrContextualTypeKey): IrExpression {
    val provider = this
    return if (context.platform.isJs()) {
      // JS: a SuspendProvider instance is not a callable JS function, wrap in a suspend lambda
      val valueType =
        (provider.type as? IrSimpleType)?.arguments?.firstOrNull()?.typeOrNull
          ?: targetKey.immediateValueType()
      // Prefer the runtime helper so each site is a call instead of its own closure.
      context.metroSymbols.suspendProviderAsFunction?.let { helper ->
        return scope.irInvoke(
          callee = helper,
          typeHint = targetKey.toIrType(),
          typeArgs = listOf(valueType),
          args = listOf(provider),
        )
      }
      with(scope) {
        irBlock(resultType = targetKey.toIrType()) {
          val capturedProvider =
            createAndAddTemporaryVariable(provider, nameHint = "suspendProvider")
          +irLambda(
              parent = scope.parent,
              receiverParameter = null,
              valueParameters = emptyList(),
              returnType = valueType,
              suspend = true,
            ) {
              +irReturn(
                irInvoke(
                  irGet(capturedProvider),
                  callee = context.metroSymbols.suspendProviderInvoke,
                  typeHint = valueType,
                ),
              )
            }
            .also { it.function.body?.patchDeclarationParents(it.function) }
        }
      }
    } else {
      // Non-JS: SuspendProvider implements suspend () -> T, no conversion needed
      provider
    }
  }

  /**
   * Converts a SuspendFunction0 (`suspend () -> T`) to a SuspendProvider.
   *
   * Wraps the suspend function with `suspendProvider(fn)`.
   */
  context(context: IrMetroContext, scope: IrBuilderWithScope)
  private fun IrExpression.fromSuspendFunctionToSuspendProvider(
    targetKey: IrContextualTypeKey,
  ): IrExpression {
    val fn = this
    val valueType =
      (fn.type as IrSimpleType).arguments[0].typeOrNull
        ?: reportCompilerBug(
          "SuspendFunction0 type missing type argument: ${fn.type.dumpKotlinLike()}",
        )

    return with(scope) {
      irInvoke(
        dispatchReceiver = null,
        callee = context.metroSymbols.metroSuspendProviderFunction,
        typeHint = targetKey.toIrType(),
        typeArgs = listOf(valueType),
        args = listOf(fn),
      )
    }
  }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  private fun IrExpression.toLazy(
    targetKey: IrContextualTypeKey,
    providerType: IrType = type,
  ): IrExpression =
    with(scope) {
      val provider = this@toLazy
      return irInvoke(
        dispatchReceiver = irGetObject(metroFrameworkSymbols.doubleCheckCompanionObject),
        callee = metroFrameworkSymbols.doubleCheckLazy,
        args = listOf(provider),
        typeHint = targetKey.toIrType(),
        typeArgs = listOf(providerType, targetKey.immediateValueType()),
      )
    }
}

/** Javax, Jakarta and Guice all use extension functions to convert to and from Metro providers. */
internal class InteropProviderFramework(
  builtinsFinder: CompatContext.DeclarationFinderCompat,
  interopPackage: FqName,
  adapterName: String,
) : ProviderFramework {
  private val asExternalProvider by irLazy {
    builtinsFinder.findFunctions(CallableId(interopPackage, adapterName.asName())).single()
  }

  private val asMetroProvider by irLazy {
    builtinsFinder
      .findFunctions(CallableId(interopPackage, MetroIds.StringNames.AS_METRO_PROVIDER.asName()))
      .first()
  }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun IrExpression.handleSameFramework(
    targetKey: IrContextualTypeKey,
    sourceClassId: ClassId?,
    targetClassId: ClassId?,
  ): IrExpression {
    // Same type, no conversion needed
    return this
  }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun fromMetroProvider(
    provider: IrExpression,
    targetKey: IrContextualTypeKey,
    targetClassId: ClassId?,
    providerType: IrType,
  ): IrExpression =
    with(scope) {
      return irInvoke(
        extensionReceiver = provider,
        callee = asExternalProvider,
        typeArgs = listOf(targetKey.immediateValueType()),
      )
    }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun IrExpression.toMetroProvider(
    providerType: IrType,
    sourceClassId: ClassId?,
  ): IrExpression =
    with(scope) {
      val provider = this@toMetroProvider
      // Extract the value type from the provider type
      val valueType =
        providerType.requireSimpleType().arguments[0].typeOrNull
          ?: reportCompilerBug(
            "Provider type missing type argument: ${providerType.dumpKotlinLike()}",
          )

      return irInvoke(
        extensionReceiver = provider,
        callee = asMetroProvider,
        typeArgs = listOf(valueType),
      )
    }
}

/**
 * Dagger:
 * - `dagger.Lazy`
 * - `dagger.internal.Provider`
 * - `dagger.internal.SetFactory`
 * - `dagger.internal.MapFactory`
 * - `dagger.internal.MapProviderFactory`
 */
internal class DaggerProviderFramework(
  private val symbols: DaggerSymbols,
  private val jakarta: InteropProviderFramework,
) : ProviderFramework {

  // Lazy creation functions for different provider types
  private val lazyFromDaggerProvider by irLazy {
    symbols.doubleCheckCompanionObject.requireSimpleFunction("lazyFromDaggerProvider")
  }

  private val lazyFromJavaxProvider by irLazy {
    symbols.doubleCheckCompanionObject.requireSimpleFunction("lazyFromJavaxProvider")
  }

  private val lazyFromJakartaProvider by irLazy {
    symbols.doubleCheckCompanionObject.requireSimpleFunction("lazyFromJakartaProvider")
  }

  private val lazyFromMetroProvider by irLazy {
    symbols.doubleCheckCompanionObject.requireSimpleFunction("lazyFromMetroProvider")
  }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun IrExpression.handleSameFramework(
    targetKey: IrContextualTypeKey,
    sourceClassId: ClassId?,
    targetClassId: ClassId?,
  ): IrExpression {
    val provider = this@handleSameFramework

    // Same type, no conversion
    if (sourceClassId == targetClassId) {
      return provider
    }

    // Provider -> Lazy within Dagger framework
    if (targetClassId == MetroIds.ClassIds.daggerLazy) {
      return provider.toLazy(targetKey)
    }

    // Should not reach here for Dagger-only types
    reportCompilerBug(
      "Unexpected conversion within Dagger framework: $sourceClassId -> $targetClassId",
    )
  }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun fromMetroProvider(
    provider: IrExpression,
    targetKey: IrContextualTypeKey,
    targetClassId: ClassId?,
    providerType: IrType,
  ): IrExpression =
    with(scope) {
      // Handle Dagger's Lazy type specially
      if (targetClassId == MetroIds.ClassIds.daggerLazy) {
        return provider.toLazy(targetKey, providerType)
      }

      // Convert to dagger.internal.Provider
      if (targetClassId == MetroIds.ClassIds.daggerInternalProvider) {
        return irInvoke(
          extensionReceiver = provider,
          callee = symbols.asDaggerInternalProvider,
          typeArgs = listOf(targetKey.immediateValueType()),
        )
      }

      reportCompilerBug("Unexpected Dagger provider target: $targetClassId")
    }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun IrExpression.toMetroProvider(
    providerType: IrType,
    sourceClassId: ClassId?,
  ): IrExpression {
    // Dagger providers and concrete factories use Jakarta's adapter with the declared value type.
    return with(jakarta) { this@toMetroProvider.toMetroProvider(providerType, sourceClassId) }
  }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  private fun IrExpression.toLazy(
    targetKey: IrContextualTypeKey,
    providerType: IrType = type,
  ): IrExpression =
    with(scope) {
      val provider = this@toLazy

      // Determine which lazy function to use based on the provider type
      val lazyFunction =
        providerType.rawTypeOrNull()?.let { rawType ->
          rawType
            .allSupertypesSequence(excludeSelf = false, excludeAny = true)
            .firstNotNullOfOrNull { type ->
              when (type.classOrNull?.owner?.classId) {
                MetroIds.ClassIds.daggerInternalProvider -> lazyFromDaggerProvider
                MetroIds.ClassIds.javaxProvider -> lazyFromJavaxProvider
                MetroIds.ClassIds.jakartaProvider -> lazyFromJakartaProvider
                MetroIds.ClassIds.metroProvider -> lazyFromMetroProvider
                else -> null
              }
            }
        } ?: reportCompilerBug("Unexpected provider type: ${providerType.dumpKotlinLike()}")

      return irInvoke(
        dispatchReceiver = irGetObject(symbols.doubleCheckCompanionObject),
        callee = lazyFunction,
        args = listOf(provider),
        typeHint = targetKey.toIrType(),
        typeArgs = listOf(providerType, targetKey.immediateValueType()),
      )
    }
}

context(context: IrMetroContext)
private fun IrContextualTypeKey.immediateValueType(): IrType {
  return wrappedType.immediateInnerType()?.toIrType()
    ?: reportCompilerBug("Wrapper type missing its value type: ${toIrType().dumpKotlinLike()}")
}
