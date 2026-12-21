// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.checkers

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.directCallableSymbols
import dev.zacsweers.metro.compiler.fir.findInjectLikeConstructors
import dev.zacsweers.metro.compiler.fir.hasMetroDefault
import dev.zacsweers.metro.compiler.fir.isAbstract
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.isDependencyGraph
import dev.zacsweers.metro.compiler.fir.isFinal
import dev.zacsweers.metro.compiler.fir.isGraphFactory
import dev.zacsweers.metro.compiler.fir.isSuspend
import dev.zacsweers.metro.compiler.fir.metroDiagnostics
import dev.zacsweers.metro.compiler.fir.reportOn
import dev.zacsweers.metro.compiler.fir.resolvedCallableStatus
import dev.zacsweers.metro.compiler.fir.toClassSymbolCompat
import dev.zacsweers.metro.compiler.fir.validateInjectionSiteType
import dev.zacsweers.metro.compiler.memoize
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.isClass
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirClassChecker
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.getAnnotationByClassId
import org.jetbrains.kotlin.fir.declarations.hasAnnotation
import org.jetbrains.kotlin.fir.declarations.utils.classId
import org.jetbrains.kotlin.fir.declarations.utils.fromPrimaryConstructor
import org.jetbrains.kotlin.fir.symbols.impl.FirConstructorSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirEnumEntrySymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertySymbol
import org.jetbrains.kotlin.fir.types.isMarkedNullable
import org.jetbrains.kotlin.fir.types.isUnit

internal object MembersInjectChecker : FirClassChecker(MppCheckerKind.Common) {

  context(context: CheckerContext, reporter: DiagnosticReporter)
  override fun check(declaration: FirClass) {
    declaration.source ?: return
    val session = context.session
    // Cheap relevance gates before opening a trace span.
    if (declaration.symbol.isDependencyGraph(session)) return
    if (declaration.symbol.isGraphFactory(session)) return
    if (declaration.symbol.isAnnotatedWithAny(session, session.classIds.assistedFactoryAnnotations))
      return
    session.trace(name = { "MembersInjectChecker(${declaration.classId})" }) {
      checkImpl(declaration)
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun checkImpl(declaration: FirClass) {
    val session = context.session

    val isConstructorInjected by memoize {
      declaration.symbol.findInjectLikeConstructors(session, checkClass = true).firstOrNull() !=
        null
    }

    val isInClass = declaration.classKind == ClassKind.CLASS

    var hasDeclaredMemberInjections = false

    for (callable in declaration.symbol.directCallableSymbols()) {
      if (callable is FirConstructorSymbol || callable is FirEnumEntrySymbol) continue
      val annotations = callable.metroAnnotations()
      if (!annotations.isInject) continue

      if (!isInClass) {
        reporter.reportOn(
          callable.source,
          metroDiagnostics.MEMBERS_INJECT_ERROR,
          "Only regular classes can have member injections but containing class was ${declaration.classKind}.",
        )
        continue
      } else if (callable.isAbstract(session)) {
        reporter.reportOn(
          callable.resolvedCallableStatus(session).source ?: callable.source,
          metroDiagnostics.MEMBERS_INJECT_STATUS_ERROR,
          "Injected members cannot be abstract.",
        )
        continue
      } else if (callable is FirPropertySymbol && callable.fromPrimaryConstructor) {
        reporter.reportOn(
          callable.source,
          metroDiagnostics.MEMBERS_INJECT_STATUS_ERROR,
          "Constructor property parameters should not be annotated with `@Inject`. Annotate the constructor or class instead.",
        )
        continue
      }

      // Track that this class has valid declared member injections
      hasDeclaredMemberInjections = true
      val injectionSite = callable.callableId?.asSingleFqName()?.asString()

      if (callable is FirPropertySymbol) {
        validateInjectionSiteType(
          session,
          callable.resolvedReturnTypeRef,
          annotations.qualifier,
          callable.source,
          injectionSite = injectionSite,
        )
      }

      if (
        callable is FirPropertySymbol &&
          !callable.resolvedReturnTypeRef.coneType.isMarkedNullable &&
          isConstructorInjected
      ) {
        reporter.reportOn(
          callable.source,
          metroDiagnostics.MEMBERS_INJECT_WARNING,
          "Non-null injected member property in constructor-injected class should usually be moved to the inject constructor. If this has a default value, use Metro's default values support.",
        )
      }

      if (callable.isSuspend(session)) {
        reporter.reportOn(
          callable.source,
          metroDiagnostics.MEMBERS_INJECT_ERROR,
          "Injected functions cannot be suspend functions.",
        )
      } else if (callable is FirNamedFunctionSymbol && annotations.isComposable) {
        reporter.reportOn(
          callable.source,
          metroDiagnostics.MEMBERS_INJECT_ERROR,
          "Injected members cannot be composable functions.",
        )
      }

      if (callable is FirNamedFunctionSymbol) {
        if (!callable.resolvedReturnType.isUnit) {
          reporter.reportOn(
            callable.resolvedReturnTypeRef.source,
            metroDiagnostics.MEMBERS_INJECT_RETURN_TYPE_WARNING,
            "Return types for injected member functions will always be ignored.",
          )
        }

        if (callable.typeParameterSymbols.isNotEmpty()) {
          reporter.reportOn(
            callable.source,
            metroDiagnostics.MEMBERS_INJECT_TYPE_PARAMETERS_ERROR,
            "Injected member functions cannot have type parameters.",
          )
        }

        for (param in callable.valueParameterSymbols) {
          val paramAnnotations = param.metroAnnotations()
          validateInjectionSiteType(
            session,
            param.resolvedReturnTypeRef,
            paramAnnotations.qualifier,
            param.source ?: callable.source,
            injectionSite = injectionSite,
          )

          if (param.hasMetroDefault(session)) {
            val defaultValueSource =
              with(session.compatContext) { param.defaultValueSourceCompat() }
            reporter.reportOn(
              defaultValueSource ?: param.source,
              metroDiagnostics.MEMBERS_INJECT_ERROR,
              "Function member injection cannot have default values.",
            )
          }
        }
      }
    }

    // Check @HasMemberInjections requirement for non-final classes
    if (isInClass) {
      val annotation =
        declaration.symbol.getAnnotationByClassId(MetroIds.ClassIds.HasMemberInjections, session)
      val hasAnnotation = annotation != null

      // Check if any superclass has @HasMemberInjections (indicating inherited member injections)
      fun ancestorHasMemberInjections(): Boolean {
        return declaration.symbol.resolvedSuperTypes.any { superType ->
          superType.toClassSymbolCompat(session)?.let { parent ->
            parent.classKind.isClass &&
              parent.hasAnnotation(MetroIds.ClassIds.HasMemberInjections, session)
          } ?: false
        }
      }

      val needsAnnotation = hasDeclaredMemberInjections || ancestorHasMemberInjections()
      if (!declaration.isFinal && !hasAnnotation && needsAnnotation) {
        val reason =
          if (hasDeclaredMemberInjections) {
            "has declared member injections"
          } else {
            "extends a class with member injections"
          }
        reporter.reportOn(
          declaration.source,
          metroDiagnostics.MEMBERS_INJECT_ERROR,
          "Non-final class '${declaration.symbol.classId.shortClassName}' $reason and must be annotated with @HasMemberInjections.",
        )
      } else if (hasAnnotation && !needsAnnotation) {
        reporter.reportOn(
          annotation.source,
          metroDiagnostics.MEMBERS_INJECT_ERROR,
          "Class '${declaration.symbol.classId.shortClassName}' does not need to be annotated with @HasMemberInjections as it has none nor does it extend a class with any.",
        )
      }
    }
  }
}
