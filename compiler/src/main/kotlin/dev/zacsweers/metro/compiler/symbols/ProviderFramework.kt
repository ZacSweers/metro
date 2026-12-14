// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.symbols

import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.allSupertypesSequence
import dev.zacsweers.metro.compiler.ir.asContextualTypeKey
import dev.zacsweers.metro.compiler.ir.createAndAddTemporaryVariable
import dev.zacsweers.metro.compiler.ir.implements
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
 * 4. Add to list passed into [ProviderTypeConverter.frameworks]
 */
internal sealed interface ProviderFramework {
  /** Returns true if this framework handles the given ClassId. */
  fun isApplicable(classId: ClassId): Boolean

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

  /**
   * Creates a `Lazy` from a provider expression in this framework.
   *
   * [this] may be from any framework.
   */
  context(context: IrMetroContext, scope: IrBuilderWithScope)
  fun IrExpression.toLazy(targetKey: IrContextualTypeKey, providerType: IrType = type): IrExpression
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

  private val kotlinLazyClassId = ClassId(FqName("kotlin"), "Lazy".asName())

  override fun isApplicable(classId: ClassId): Boolean {
    return classId == metroFrameworkSymbols.canonicalProviderType.owner.classId ||
      classId == kotlinLazyClassId ||
      classId == Symbols.ClassIds.metroSuspendProvider ||
      (enableFunctionProviders && classId == Symbols.ClassIds.function0) ||
      (enableFunctionProviders && classId == Symbols.ClassIds.suspendFunction0)
  }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun IrExpression.handleSameFramework(
    targetKey: IrContextualTypeKey,
    sourceClassId: ClassId?,
    targetClassId: ClassId?,
  ): IrExpression {
    val provider = this@handleSameFramework

    // Metro Provider -> Kotlin Lazy
    if (targetClassId == kotlinLazyClassId) {
      return provider.toLazy(targetKey)
    }

    // Provider -> Function0 (but not Function0 -> Function0, which is a no-op)
    if (
      enableFunctionProviders &&
        targetClassId == Symbols.ClassIds.function0 &&
        sourceClassId != Symbols.ClassIds.function0
    ) {
      return provider.toFunctionType(targetKey)
    }

    // Function0 -> Provider
    if (
      enableFunctionProviders &&
        sourceClassId == Symbols.ClassIds.function0 &&
        targetClassId != Symbols.ClassIds.function0
    ) {
      return provider.toMetroProvider(providerType = provider.type, sourceClassId = sourceClassId)
    }

    // SuspendProvider -> SuspendFunction0
    if (
      enableFunctionProviders &&
        targetClassId == Symbols.ClassIds.suspendFunction0 &&
        sourceClassId != Symbols.ClassIds.suspendFunction0
    ) {
      return provider.toSuspendFunctionType(targetKey)
    }

    // SuspendFunction0 -> SuspendProvider
    if (
      enableFunctionProviders &&
        sourceClassId == Symbols.ClassIds.suspendFunction0 &&
        targetClassId == Symbols.ClassIds.metroSuspendProvider
    ) {
      return provider.fromSuspendFunctionToSuspendProvider(targetKey)
    }

    // Otherwise, no conversion needed (Provider -> Provider, Function0 -> Function0, etc.)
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
    if (targetClassId == kotlinLazyClassId) {
      return provider.toLazy(targetKey, providerType)
    }

    // Metro Provider -> Function0
    if (enableFunctionProviders && targetClassId == Symbols.ClassIds.function0) {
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
    if (sourceClassId == Symbols.ClassIds.function0) {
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
  override fun IrExpression.toLazy(
    targetKey: IrContextualTypeKey,
    providerType: IrType,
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

/** Javax: `javax.inject.Provider` */
internal class JavaxProviderFramework(private val symbols: JavaxSymbols) : ProviderFramework {

  override fun isApplicable(classId: ClassId): Boolean {
    return classId == JavaxSymbols.ClassIds.JAVAX_PROVIDER_CLASS_ID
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
        callee = symbols.asJavaxProvider,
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
        callee = symbols.asMetroProvider,
        typeArgs = listOf(valueType),
      )
    }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun IrExpression.toLazy(
    targetKey: IrContextualTypeKey,
    providerType: IrType,
  ): IrExpression {
    // Javax has no Lazy concept, this should be handled by another interop
    reportCompilerBug(
      "Javax providers do not support lazy without Dagger interop enabled. " +
        "Enable Dagger interop to use Lazy with javax.inject.Provider.",
    )
  }
}

/** Jakarta: `jakarta.inject.Provider` */
internal class JakartaProviderFramework(private val symbols: JakartaSymbols) : ProviderFramework {

  override fun isApplicable(classId: ClassId): Boolean {
    return classId == JakartaSymbols.ClassIds.JAKARTA_PROVIDER_CLASS_ID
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
        callee = symbols.asJakartaProvider,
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
        callee = symbols.asMetroProvider,
        typeArgs = listOf(valueType),
      )
    }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun IrExpression.toLazy(
    targetKey: IrContextualTypeKey,
    providerType: IrType,
  ): IrExpression {
    // Javax has no Lazy concept, this should be handled by another interop
    reportCompilerBug(
      "Jakarta providers do not support lazy without Dagger interop enabled. " +
        "Enable Dagger interop to use Lazy with jakarta.inject.Provider.",
    )
  }
}

/**
 * Guice:
 * - `com.google.inject.Provider`
 * - Conversion to Kotlin Lazy (via `GuiceInteropDoubleCheck`)
 */
internal class GuiceProviderFramework(
  private val symbols: GuiceSymbols,
  delegates: List<ProviderFramework>,
) : BaseDelegatingProviderFramework(delegates) {

  private val kotlinLazyClassId = ClassId(FqName("kotlin"), "Lazy".asName())

  private val lazyFromGuiceProvider by irLazy {
    symbols.guiceDoubleCheckCompanionObject.requireSimpleFunction("lazyFromGuiceProvider")
  }

  private val lazyFromMetroProvider by irLazy {
    symbols.guiceDoubleCheckCompanionObject.requireSimpleFunction("lazyFromMetroProvider")
  }

  override fun isApplicable(classId: ClassId): Boolean {
    return classId == GuiceSymbols.ClassIds.provider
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
      // Handle Guice's own provider type
      if (targetClassId == GuiceSymbols.ClassIds.provider) {
        return irInvoke(
          extensionReceiver = provider,
          callee = symbols.asGuiceProvider,
          typeArgs = listOf(targetKey.immediateValueType()),
        )
      }

      // Delegate to base class for javax/jakarta
      return super.fromMetroProvider(provider, targetKey, targetClassId, providerType)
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
        (providerType as IrSimpleType).arguments[0].typeOrNull
          ?: reportCompilerBug(
            "Provider type missing type argument: ${providerType.dumpKotlinLike()}",
          )

      return irInvoke(
        extensionReceiver = provider,
        callee = symbols.asMetroProvider,
        typeArgs = listOf(valueType),
      )
    }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun IrExpression.toLazy(
    targetKey: IrContextualTypeKey,
    providerType: IrType,
  ): IrExpression =
    with(scope) {
      val provider = this@toLazy
      val targetClassId = targetKey.rawType?.classOrNull?.owner?.classId

      // Only support conversion to Kotlin Lazy
      if (targetClassId != kotlinLazyClassId) {
        reportCompilerBug(
          "Guice providers only support conversion to Kotlin Lazy, not $targetClassId",
        )
      }

      // Determine which lazy function to use based on the provider type
      val lazyFunction =
        providerType.rawTypeOrNull()?.let { rawType ->
          rawType
            .allSupertypesSequence(excludeSelf = false, excludeAny = true)
            .firstNotNullOfOrNull { type ->
              when (type.classOrNull?.owner?.classId) {
                GuiceSymbols.ClassIds.provider -> lazyFromGuiceProvider
                Symbols.ClassIds.metroProvider -> lazyFromMetroProvider
                else -> null
              }
            }
        } ?: reportCompilerBug("Unexpected provider type: ${providerType.dumpKotlinLike()}")

      return irInvoke(
        dispatchReceiver = irGetObject(symbols.guiceDoubleCheckCompanionObject),
        callee = lazyFunction,
        args = listOf(provider),
        typeHint = targetKey.toIrType(),
        typeArgs = listOf(providerType, targetKey.immediateValueType()),
      )
    }
}

/** Base class for frameworks that support delegation to javax/jakarta providers. */
internal abstract class BaseDelegatingProviderFramework(
  protected val delegates: List<ProviderFramework>,
) : ProviderFramework {

  /**
   * Default implementation that delegates to one of the delegate frameworks. Subclasses should
   * handle their own types first, then call super for delegation.
   */
  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun fromMetroProvider(
    provider: IrExpression,
    targetKey: IrContextualTypeKey,
    targetClassId: ClassId?,
    providerType: IrType,
  ): IrExpression =
    with(scope) {
      val resolvedTargetClassId =
        targetClassId ?: reportCompilerBug("Missing target class ID for $targetKey")

      delegates
        .find { it.isApplicable(resolvedTargetClassId) }
        ?.let { delegate ->
          return with(delegate) {
            fromMetroProvider(provider, targetKey, targetClassId, providerType)
          }
        }

      reportCompilerBug("No delegate found for target type $resolvedTargetClassId")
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
  delegates: List<ProviderFramework>,
) : BaseDelegatingProviderFramework(delegates) {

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

  override fun isApplicable(classId: ClassId): Boolean {
    return classId in symbols.primitives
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
    if (targetClassId == DaggerSymbols.ClassIds.DAGGER_LAZY_CLASS_ID) {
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
      if (targetClassId == DaggerSymbols.ClassIds.DAGGER_LAZY_CLASS_ID) {
        return provider.toLazy(targetKey, providerType)
      }

      // Convert to dagger.internal.Provider
      if (targetClassId == DaggerSymbols.ClassIds.DAGGER_INTERNAL_PROVIDER_CLASS_ID) {
        return irInvoke(
          extensionReceiver = provider,
          callee = symbols.asDaggerInternalProvider,
          typeArgs = listOf(targetKey.immediateValueType()),
        )
      }

      // Delegate to base class for javax/jakarta
      return super.fromMetroProvider(provider, targetKey, targetClassId, providerType)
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

      val implementsJakarta =
        providerType.implements(JakartaSymbols.ClassIds.JAKARTA_PROVIDER_CLASS_ID)

      if (implementsJakarta) {
        return irInvoke(
          extensionReceiver = provider,
          callee = symbols.jakartaSymbols.asMetroProvider,
          typeArgs = listOf(valueType),
        )
      }

      // Delegate back up to the type converter, which'll choose the appropriate provider type
      // converter
      return with(context.metroSymbols.providerTypeConverter) {
        val type = valueType.wrapInProvider(context.metroSymbols.metroProvider)
        provider.convertTo(
          type.asContextualTypeKey(null, false, false, null),
          // This is only here if it's a dagger.internal.Provider.
          // Remap ("cast") as a jakarta provider and let it handle this
          providerType = valueType.wrapInProvider(symbols.jakartaSymbols.jakartaProvider),
        )
      }
    }

  context(context: IrMetroContext, scope: IrBuilderWithScope)
  override fun IrExpression.toLazy(
    targetKey: IrContextualTypeKey,
    providerType: IrType,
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
                DaggerSymbols.ClassIds.DAGGER_INTERNAL_PROVIDER_CLASS_ID -> lazyFromDaggerProvider
                JavaxSymbols.ClassIds.JAVAX_PROVIDER_CLASS_ID -> lazyFromJavaxProvider
                JakartaSymbols.ClassIds.JAKARTA_PROVIDER_CLASS_ID -> lazyFromJakartaProvider
                Symbols.ClassIds.metroProvider -> lazyFromMetroProvider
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
