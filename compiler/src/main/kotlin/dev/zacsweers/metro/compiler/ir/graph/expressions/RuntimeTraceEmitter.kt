// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.expressions

import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.graph.ReceiverScope
import dev.zacsweers.metro.compiler.ir.graph.isRuntimeTracingInfra
import dev.zacsweers.metro.compiler.ir.graph.runtimeTraceContextualType
import dev.zacsweers.metro.compiler.ir.graph.runtimeTraceQualifier
import dev.zacsweers.metro.compiler.ir.graph.runtimeTraceType
import dev.zacsweers.metro.compiler.ir.irGetProperty
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.irLambda
import dev.zacsweers.metro.compiler.ir.stripOuterProviderOrLazy
import dev.zacsweers.metro.compiler.ir.stripProvider
import dev.zacsweers.metro.compiler.ir.toIrType
import dev.zacsweers.metro.compiler.ir.wrapInProvider
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irNull
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.builders.parent
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.patchDeclarationParents

/**
 * Emission points for runtime tracing:
 *
 * - [BindingExpressionGenerator.maybeTraceDirectExpression] has a direct invocation expression for
 *   the requested binding, such as `RealService(...)` or `provideString()`.
 * - [BindingExpressionGenerator.toTargetType] has a provider-ish expression (a factory, an
 *   `InstanceFactory`, or provider property), before converting it back to the requested provider
 *   framework.
 *
 * Runtime tracing is implemented here so individual binding branches do not need tracing-specific
 * code.
 *
 * - Direct values become `MetroTraceContext.trace { value }`
 * - Newly-created provider values become `TracedProvider(...)` before any final
 *   Dagger/Javax/Jakarta/Guice provider conversion.
 * - `MembersInjector<T>` values become `TracedMembersInjector(...)` so later `injectMembers(...)`
 *   calls are visible as instant events.
 * - Reads of generated provider properties are not wrapped again; those fields are expected to have
 *   been initialized with the traced provider already.
 */
internal class RuntimeTraceEmitter(
  context: IrMetroContext,
  private val thisReceiver: IrValueParameter,
  private val traceContextProperty: IrProperty,
  private val receiverScope: ReceiverScope = ReceiverScope.Graph,
) : IrMetroContext by context {
  context(scope: IrBuilderWithScope)
  fun traceDirectExpression(
    expression: IrExpression,
    request: DirectExpressionRequest,
  ): IrExpression {
    val traceContext = traceContextFor(request.contextualTypeKey) ?: return expression
    val traced =
      with(scope) {
        irRuntimeTraceSpan(
          traceContext = traceContext,
          qualifier = request.contextualTypeKey.runtimeTraceQualifier(),
          type = request.contextualTypeKey.runtimeTraceType(),
          contextualType = request.contextualTypeKey.runtimeTraceContextualType(),
          kind = request.bindingKind,
          returnType = request.contextualTypeKey.typeKey.type,
          isSuspend = request.isSuspend,
        ) {
          expression
        }
      }
    return traced ?: expression
  }

  context(scope: IrBuilderWithScope)
  fun traceProviderExpression(
    expression: IrExpression,
    request: ProviderExpressionRequest,
  ): IrExpression {
    if (request.origin == ProviderExpressionOrigin.ProviderProperty) return expression
    val traceContext = traceContextFor(request.contextualTypeKey) ?: return expression
    return expression.toTracedMetroProvider(
      contextualTypeKey = request.contextualTypeKey,
      traceContext = traceContext,
      bindingKind = request.bindingKind,
      providerType = request.providerType,
    )
  }

  context(scope: IrBuilderWithScope)
  fun traceSuspendProviderExpression(
    expression: IrExpression,
    request: ProviderExpressionRequest,
  ): IrExpression {
    if (request.origin == ProviderExpressionOrigin.ProviderProperty) return expression
    // Requires a metro-trace runtime with suspend support; skip gracefully on older runtimes.
    val tracedSuspendProvider = metroSymbols.tracedSuspendProvider ?: return expression
    val traceContext = traceContextFor(request.contextualTypeKey) ?: return expression
    val valueContextKey = request.contextualTypeKey.suspendProviderValueContextualTypeKey()
    val qualifier = valueContextKey.runtimeTraceQualifier()
    val type = valueContextKey.runtimeTraceType()
    return with(scope) {
      irCallConstructor(
          tracedSuspendProvider.constructors.first { it.owner.isPrimary },
          listOf(valueContextKey.toIrType()),
        )
        .apply {
          this.type = tracedSuspendProvider.typeWith(valueContextKey.toIrType())
          // traceContext
          arguments[0] = traceContext
          // qualifier
          arguments[1] = qualifier.toNullableStringExpression()
          // type
          arguments[2] = irString(type)
          // kind
          arguments[3] = request.bindingKind.toNullableStringExpression()
          // provider
          arguments[4] = expression
        }
    }
  }

  /** Returns the value key inside a suspend provider request. */
  private fun IrContextualTypeKey.suspendProviderValueContextualTypeKey(): IrContextualTypeKey {
    return if (isWrappedInSuspendProvider) {
      stripOuterProviderOrLazy()
    } else {
      this
    }
  }

  context(scope: IrBuilderWithScope)
  fun traceMembersInjectorExpression(
    expression: IrExpression,
    targetTypeKey: IrContextualTypeKey,
  ): IrExpression {
    val traceContext = traceContextFor(targetTypeKey) ?: return expression
    return expression.wrapInTracedMembersInjector(
      targetTypeKey = targetTypeKey,
      traceContext = traceContext,
    )
  }

  context(scope: IrBuilderWithScope)
  private fun traceContextFor(contextualTypeKey: IrContextualTypeKey): IrExpression? {
    if (contextualTypeKey.isRuntimeTracingInfra) return null
    return scope.irGetProperty(receiverScope.graph(thisReceiver), traceContextProperty)
  }

  /**
   * Converts a provider-valued expression to Metro's `Provider` type before tracing it.
   *
   * `TracedProvider` delegates to Metro `Provider<T>`, so provider expressions from Dagger, Javax,
   * Jakarta, Guice, or function providers must be normalized before decoration. The regular
   * provider conversion path converts the traced Metro provider back to the requested provider or
   * lazy type afterward.
   */
  context(scope: IrBuilderWithScope)
  private fun IrExpression.toTracedMetroProvider(
    contextualTypeKey: IrContextualTypeKey,
    traceContext: IrExpression,
    bindingKind: String?,
    providerType: IrType?,
  ): IrExpression {
    val traceContextualTypeKey = contextualTypeKey.providerValueContextualTypeKey()
    val providerValueType = traceContextualTypeKey.toIrType()
    val canonicalTraceProviderTarget = traceContextualTypeKey.wrapInProvider()
    val metroProvider =
      with(scope) {
        with(metroSymbols.providerTypeConverter) {
          if (providerType == null) {
            this@toTracedMetroProvider.convertTo(canonicalTraceProviderTarget)
          } else {
            this@toTracedMetroProvider.convertTo(
              canonicalTraceProviderTarget,
              providerType = providerType,
            )
          }
        }
      }
    return metroProvider.wrapInTracedProvider(
      contextualTypeKey = traceContextualTypeKey,
      providerValueType = providerValueType,
      traceContext = traceContext,
      bindingKind = bindingKind,
    )
  }

  /** Returns the value key inside a provider request, preserving inner wrappers like `Lazy<T>`. */
  private fun IrContextualTypeKey.providerValueContextualTypeKey(): IrContextualTypeKey {
    return if (isWrappedInProvider) {
      stripProvider()
    } else {
      this
    }
  }

  context(scope: IrBuilderWithScope)
  private fun String?.toNullableStringExpression() =
    with(scope) {
      if (this@toNullableStringExpression == null) {
        irNull()
      } else {
        irString(this@toNullableStringExpression)
      }
    }

  context(scope: IrBuilderWithScope)
  private fun IrExpression.wrapInTracedProvider(
    contextualTypeKey: IrContextualTypeKey,
    providerValueType: IrType,
    traceContext: IrExpression,
    bindingKind: String?,
  ): IrExpression {
    val tracedProvider = metroSymbols.tracedProvider!!
    val qualifier = contextualTypeKey.runtimeTraceQualifier()
    val type = contextualTypeKey.runtimeTraceType()
    return with(scope) {
      val qualifierExpression = qualifier.toNullableStringExpression()
      val kindExpression = bindingKind.toNullableStringExpression()
      irCallConstructor(
          tracedProvider.constructors.first { it.owner.isPrimary },
          listOf(providerValueType),
        )
        .apply {
          this.type = tracedProvider.typeWith(providerValueType)
          // traceContext
          arguments[0] = traceContext
          // qualifier
          arguments[1] = qualifierExpression
          // type
          arguments[2] = irString(type)
          // kind
          arguments[3] = kindExpression
          // provider
          arguments[4] = this@wrapInTracedProvider
        }
    }
  }

  context(scope: IrBuilderWithScope)
  private fun IrExpression.wrapInTracedMembersInjector(
    targetTypeKey: IrContextualTypeKey,
    traceContext: IrExpression,
  ): IrExpression {
    val tracedMembersInjector = metroSymbols.tracedMembersInjector!!
    val targetType = targetTypeKey.toIrType()
    val qualifier = targetTypeKey.runtimeTraceQualifier()
    val type = targetTypeKey.runtimeTraceType()
    return with(scope) {
      irCallConstructor(
          tracedMembersInjector.constructors.first { it.owner.isPrimary },
          listOf(targetType),
        )
        .apply {
          this.type = tracedMembersInjector.typeWith(targetType)
          // traceContext
          arguments[0] = traceContext
          // qualifier
          arguments[1] = qualifier.toNullableStringExpression()
          // type
          arguments[2] = irString(type)
          // injector
          arguments[3] = this@wrapInTracedMembersInjector
        }
    }
  }
}

/**
 * Describes the binding value represented by a direct expression.
 *
 * [contextualTypeKey] supplies the canonical trace type, the requested contextual type, and the
 * qualifier. [bindingKind] is the implementation kind, such as `Provided` or `ConstructorInjected`,
 * recorded as optional metadata.
 */
internal data class DirectExpressionRequest(
  val contextualTypeKey: IrContextualTypeKey,
  val bindingKind: String?,
  /**
   * True when [BindingExpressionGenerator.maybeTraceDirectExpression]'s expression contains suspend
   * calls (the binding is transitively suspend in this graph). The trace wrapper must then be a
   * suspend lambda passed to `MetroTraceContext.traceSuspend`; a non-suspend trace lambda would be
   * invalid IR.
   */
  val isSuspend: Boolean = false,
)

/**
 * Describes the binding value represented by a provider expression.
 *
 * [origin] distinguishes newly-created providers from reads of cached provider properties, which
 * matters because generated provider properties are decorated when their field initializer is
 * emitted. Interop conversion still runs after decoration, so a Dagger/Javax/Jakarta/Guice wrapper
 * delegates to the traced Metro provider rather than bypassing tracing.
 */
internal data class ProviderExpressionRequest(
  val contextualTypeKey: IrContextualTypeKey,
  val bindingKind: String?,
  val origin: ProviderExpressionOrigin,
  val providerType: IrType? = null,
)

/**
 * Identifies how a provider expression was produced.
 *
 * Runtime tracing uses this to avoid wrapping a generated provider property a second time. The
 * provider property itself should still be traced; the field initializer is where that tracing
 * wrapper is emitted.
 */
internal enum class ProviderExpressionOrigin {
  /** A newly generated provider expression, such as a factory call or `InstanceFactory`. */
  NewExpression,
  /** A read of a stored provider property. */
  ProviderProperty,
}

/**
 * Builds `traceContext.trace(qualifier, type, contextualType, kind) { body() }`, or `traceSuspend`
 * when [isSuspend] is true.
 *
 * Returns null when [isSuspend] is true and the metro-trace runtime predates suspend tracing. A
 * suspend call in a non-suspend trace lambda would be invalid IR, so callers skip tracing then.
 */
context(context: IrMetroContext)
internal fun IrBuilderWithScope.irRuntimeTraceSpan(
  traceContext: IrExpression,
  qualifier: String?,
  type: String,
  contextualType: String?,
  kind: String?,
  returnType: IrType,
  isSuspend: Boolean,
  body: IrBuilderWithScope.() -> IrExpression,
): IrExpression? {
  val traceFunction =
    if (isSuspend) {
      context.metroSymbols.metroTraceContextTraceSuspend ?: return null
    } else {
      context.metroSymbols.metroTraceContextTrace!!
    }
  fun String?.orNullExpression(): IrExpression =
    if (this == null) {
      irNull()
    } else {
      irString(this)
    }
  val block =
    irLambda(
      parent = parent,
      receiverParameter = null,
      valueParameters = emptyList(),
      returnType = returnType,
      suspend = isSuspend,
    ) {
      +irReturn(body())
    }
  // The body can be built outside the lambda, so reparent any declarations it contains.
  block.function.body?.patchDeclarationParents(block.function)
  return irInvoke(
    dispatchReceiver = traceContext,
    callee = traceFunction,
    typeHint = returnType,
    typeArgs = listOf(returnType),
    args =
      listOf(
        qualifier.orNullExpression(),
        irString(type),
        contextualType.orNullExpression(),
        kind.orNullExpression(),
        block,
      ),
  )
}
