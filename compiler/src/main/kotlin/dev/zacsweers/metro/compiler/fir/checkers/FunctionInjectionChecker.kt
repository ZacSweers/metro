// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.checkers

import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.fir.FirTypeKey
import dev.zacsweers.metro.compiler.fir.MetroFirAnnotation
import dev.zacsweers.metro.compiler.fir.annotationsAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.checkers.AggregationChecker.ContributionKind
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.effectiveVisibility
import dev.zacsweers.metro.compiler.fir.generators.injectedFunctionClassId
import dev.zacsweers.metro.compiler.fir.ignoresQualifier
import dev.zacsweers.metro.compiler.fir.injectedFunctionSource
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.isSuspend
import dev.zacsweers.metro.compiler.fir.mapKeyAnnotation
import dev.zacsweers.metro.compiler.fir.metroDiagnostics
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.reportOn
import dev.zacsweers.metro.compiler.fir.resolvedBindingArgument
import dev.zacsweers.metro.compiler.fir.toClassSymbolCompat
import dev.zacsweers.metro.compiler.fir.validateBindingRef
import dev.zacsweers.metro.compiler.fir.validateInjectionSiteType
import dev.zacsweers.metro.compiler.graph.SuspendDiagnosticMessages
import dev.zacsweers.metro.compiler.memoize
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirCallableDeclarationChecker
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclaration
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassId
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.types.coneTypeOrNull
import org.jetbrains.kotlin.fir.types.isNothing
import org.jetbrains.kotlin.fir.types.isSubtypeOf
import org.jetbrains.kotlin.fir.types.renderReadableWithFqNames
import org.jetbrains.kotlin.fir.types.toLookupTag
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.SpecialNames

/**
 * Checker for injected functions.
 *
 * Note: We use [FirCallableDeclarationChecker] instead of `FirSimpleFunctionChecker` because
 * `FirSimpleFunction` was renamed to `FirNamedFunction` in Kotlin 2.3.20, causing linkage failures.
 * We filter for named functions using [CompatContext.isNamedFunction] from the compat layer.
 */
internal object FunctionInjectionChecker : FirCallableDeclarationChecker(MppCheckerKind.Common) {
  context(context: CheckerContext, reporter: DiagnosticReporter)
  override fun check(declaration: FirCallableDeclaration) {
    // Only check named functions (FirSimpleFunction/FirNamedFunction)
    if (declaration !is FirFunction) return
    val session = context.session
    if (!with(session.compatContext) { declaration.isNamedFunction() }) return
    val source = declaration.source ?: return
    session.trace(name = { "FunctionInjectionChecker(${declaration.symbol.callableId})" }) {
      checkImpl(declaration, source)
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun checkImpl(declaration: FirFunction, source: KtSourceElement) {
    val session = context.session
    val classIds = session.classIds

    val contributes =
      declaration.isAnnotatedWithAny(session, classIds.functionContributionAnnotations)
    if (contributes) {
      if (!checkContributions(declaration, source)) {
        return
      }
    } else {
      if (declaration.dispatchReceiverType != null) return // Instance function, setter injection
      if (!declaration.isAnnotatedWithAny(session, classIds.topLevelFunctionInjectAnnotations)) {
        return
      }
    }

    if (session.metroFirBuiltIns.options.enableTopLevelFunctionInjection) {
      val symbol = declaration.symbol as? FirNamedFunctionSymbol ?: return
      val wrapperId = symbol.injectedFunctionClassId
      val wrapper = wrapperId.toLookupTag().toClassSymbolCompat(session)
      if (wrapper != null && wrapper.injectedFunctionSource != symbol) {
        val kind =
          if (contributes) {
            "contributed"
          } else {
            "injected"
          }
        reporter.reportOn(
          source,
          metroDiagnostics.FUNCTION_INJECT_ERROR,
          "Another declaration uses the generated class name `${wrapperId.asSingleFqName()}`. Rename the $kind function.",
        )
        return
      }
    }

    if (declaration.typeParameters.isNotEmpty()) {
      for (tp in declaration.typeParameters) {
        if (tp.symbol.isReified) {
          reporter.reportOn(
            source,
            metroDiagnostics.FUNCTION_INJECT_TYPE_PARAMETERS_ERROR,
            "Injected functions cannot have reified generics.",
          )
        }
      }
    }

    declaration.symbol.receiverParameterSymbol?.let { param ->
      reporter.reportOn(
        param.source ?: source,
        metroDiagnostics.FUNCTION_INJECT_ERROR,
        "Injected functions cannot have receiver parameters.",
      )
    }

    for (contextParam in declaration.symbol.contextParameterSymbols) {
      val annotations = contextParam.metroAnnotations()
      if (annotations.isOptionalBinding) {
        reporter.reportOn(
          contextParam.source ?: source,
          metroDiagnostics.FUNCTION_INJECT_ERROR,
          "Context parameters cannot be annotated @OptionalBinding.",
        )
      }

      val unnamedAssisted =
        annotations.isAssisted && contextParam.name == SpecialNames.UNDERSCORE_FOR_UNUSED_VAR
      if (!contributes && unnamedAssisted) {
        reporter.reportOn(
          contextParam.source ?: source,
          metroDiagnostics.FUNCTION_INJECT_ERROR,
          "`_` is not allowed for `@Assisted` parameters because assisted factories require matching parameter names.",
        )
      }
    }

    val scope = declaration.symbol.metroAnnotations().scope

    if (scope != null) {
      reporter.reportOn(
        scope.fir.source ?: source,
        metroDiagnostics.FUNCTION_INJECT_ERROR,
        "Injected functions are stateless and should not be scoped.",
      )
    }

    for (param in declaration.valueParameters) {
      val annotations = param.symbol.metroAnnotations()
      if (annotations.isAssisted) {
        continue
      }

      validateInjectionSiteType(
        session = session,
        typeRef = param.returnTypeRef,
        qualifier = annotations.qualifier,
        source = param.source ?: source,
        isOptionalBinding = annotations.isOptionalBinding,
        hasDefault = param.symbol.hasDefaultValue,
      )
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun checkContributions(declaration: FirFunction, source: KtSourceElement): Boolean {
    val session = context.session
    val options = session.metroFirBuiltIns.options
    val symbol = declaration.symbol as? FirNamedFunctionSymbol ?: return false
    val annotations = symbol.metroAnnotations()
    val callableId = symbol.callableId
    val isSuspend = declaration.isSuspend(session)
    val error =
      when {
        callableId.classId != null || callableId.isLocal ->
          "Only top-level functions can contribute to multibindings."
        !options.enableTopLevelFunctionInjection ->
          "Enable `enableTopLevelFunctionInjection` to contribute a top-level function."
        !declaration.isAnnotatedWithAny(
          session,
          session.classIds.topLevelFunctionInjectAnnotations,
        ) ->
          "Annotate the function with a configured injection annotation or enable `contributesAsInject`."
        declaration.effectiveVisibility.privateApi -> "Contributed functions cannot be private."
        declaration.typeParameters.isNotEmpty() ->
          "Functions with type parameters cannot contribute to multibindings."
        isSuspend &&
          declaration.isAnnotatedWithAny(
            session,
            session.classIds.functionSetContributionAnnotations,
          ) -> "Suspend functions cannot contribute to sets."
        annotations.isComposable -> "Composable functions cannot contribute to multibindings."
        else -> null
      }

    if (error != null) {
      reporter.reportOn(source, metroDiagnostics.FUNCTION_INJECT_ERROR, error)
      return false
    }

    if (isSuspend && !options.enableSuspendProviders) {
      reporter.reportOn(
        source,
        metroDiagnostics.SUSPEND_PROVIDERS_NOT_ENABLED,
        SuspendDiagnosticMessages.SUSPEND_PROVIDERS_NOT_ENABLED,
      )
      return false
    }

    for (param in symbol.contextParameterSymbols + symbol.valueParameterSymbols) {
      if (param.metroAnnotations().isAssisted) {
        reporter.reportOn(
          param.source ?: source,
          metroDiagnostics.FUNCTION_INJECT_ERROR,
          "Contributed functions cannot have `@Assisted` parameters.",
        )
      }
    }

    symbol.validateBindingRef(annotations)
    checkContributionBindings(declaration, source, annotations)
    return true
  }

  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun checkContributionBindings(
    declaration: FirFunction,
    source: KtSourceElement,
    annotations: MetroAnnotations<MetroFirAnnotation>,
  ) {
    val session = context.session
    val returnType = declaration.returnTypeRef.coneTypeOrNull ?: return
    val returnTypeKey = declaration.returnTypeRef.mapKeyAnnotation(session)
    if (returnTypeKey != null) {
      reporter.reportOn(
        returnTypeKey.fir.source ?: declaration.returnTypeRef.source,
        metroDiagnostics.MULTIBINDS_ERROR,
        "Put the map key on the function or the `binding` type argument.",
      )
      return
    }

    val contributions =
      mutableMapOf<Triple<ClassId, FirTypeKey, MetroFirAnnotation?>, FirAnnotation>()
    val mapKeyAnnotations = session.classIds.mapKeyAnnotations

    // Count repeated keys separately because MetroAnnotations.mapKeys collapses equal annotations.
    val functionKeys by memoize {
      declaration.annotations
        .asSequence()
        .annotationsAnnotatedWithAny(session, mapKeyAnnotations)
        .toList()
    }

    for (annotation in
      declaration.annotationsIn(session, session.classIds.functionContributionAnnotations)) {
      val scope = AggregationChecker.checkedContributionScope(annotation) ?: continue
      val annotationId = annotation.toAnnotationClassId(session)
      val isMap = annotationId == MetroClassIds.contributesIntoMap
      val kind =
        if (isMap) {
          ContributionKind.CONTRIBUTES_INTO_MAP
        } else {
          ContributionKind.CONTRIBUTES_INTO_SET
        }

      AggregationChecker.checkContributionVisibility(session, declaration, annotation, kind, scope)

      val explicit = annotation.resolvedBindingArgument(session)
      val boundRef = explicit ?: declaration.returnTypeRef
      val boundType = boundRef.coneTypeOrNull ?: continue
      if (declaration.rejectIntrinsicBinding(boundRef, source, annotationId)) {
        continue
      }

      val qualifiers =
        boundRef.annotations
          .asSequence()
          .annotationsAnnotatedWithAny(session, session.classIds.qualifierAnnotations)
          .toSet()
      if (qualifiers.size > 1) {
        declaration.symbol.validateBindingRef(MetroAnnotations(qualifiers = qualifiers))
        continue
      }

      val bindingKeys =
        explicit
          ?.annotations
          .orEmpty()
          .asSequence()
          .annotationsAnnotatedWithAny(session, mapKeyAnnotations)
      val key =
        if (isMap) {
          val keys = functionKeys + bindingKeys
          val mapKey = keys.singleOrNull()
          if (mapKey == null) {
            reporter.reportOn(
              keys.getOrNull(1)?.fir?.source ?: explicit?.source ?: annotation.source,
              metroDiagnostics.MULTIBINDS_ERROR,
              "Each `@ContributesIntoMap` contribution requires exactly one map key on the function or the `binding` type argument.",
            )
            continue
          }

          checkImplicitClassKeyUsage(
            session,
            mapKey,
            implicitType = null,
            source = annotation.source,
            requireExplicitValue = true,
          )
          mapKey
        } else {
          val invalidKey = bindingKeys.firstOrNull()
          if (invalidKey != null) {
            AggregationChecker.reportUnexpectedMapKey(
              invalidKey.fir.source ?: boundRef.source ?: annotation.source,
            )
            continue
          }

          null
        }

      if (boundType.isNothing) {
        reporter.reportOn(
          explicit?.source ?: annotation.source,
          metroDiagnostics.AGGREGATION_ERROR,
          "The contributed type cannot be `Nothing`.",
        )
        continue
      }

      if (explicit != null && !returnType.isSubtypeOf(boundType, session)) {
        reporter.reportOn(
          explicit.source ?: annotation.source,
          metroDiagnostics.AGGREGATION_ERROR,
          "Return type `${returnType.renderReadableWithFqNames()}` is not a subtype of bound type `${boundType.renderReadableWithFqNames()}`.",
        )
        continue
      }

      val qualifier =
        if (annotation.ignoresQualifier(session)) {
          null
        } else {
          qualifiers.singleOrNull() ?: annotations.qualifier
        }

      val contribution = Triple(scope, FirTypeKey(session, boundType, qualifier), key)
      val existing = contributions.putIfAbsent(contribution, annotation)
      if (existing != null) {
        AggregationChecker.reportDuplicateContribution(annotation, existing, kind, scope)
      }
    }
  }
}
