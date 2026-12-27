// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.checkers

import dev.zacsweers.metro.compiler.fir.argumentAsOrNull
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.isResolved
import dev.zacsweers.metro.compiler.fir.metroDiagnostics
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.reportOn
import org.jetbrains.kotlin.KtRealSourceElementKind
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirClassChecker
import org.jetbrains.kotlin.fir.analysis.checkers.expression.FirAnnotationChecker
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.getAnnotationByClassId
import org.jetbrains.kotlin.fir.declarations.getAnnotationRetention
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassLikeSymbol
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.FirPropertyAccessExpression
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.references.toResolvedCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.load.java.JvmAnnotationNames
import org.jetbrains.kotlin.name.ClassId

/**
 * Checks qualifier and scope retention and reports annotations with conflicting Metro roles.
 *
 * Metro processes these roles independently during code generation. Checking each source use
 * prevents duplicate generated annotations and also covers annotation types declared in
 * dependencies.
 */
internal object AnnotationRolesChecker : FirAnnotationChecker(MppCheckerKind.Common) {
  private val javaRetention = ClassId.topLevel(JvmAnnotationNames.RETENTION_ANNOTATION)

  context(context: CheckerContext, reporter: DiagnosticReporter)
  override fun check(expression: FirAnnotation) {
    val source = expression.source ?: return
    if (context.containingDeclarations.lastOrNull()?.source?.kind != KtRealSourceElementKind) return
    if (!expression.isResolved) return

    val session = context.session
    val annotationClass =
      expression.toAnnotationClassLikeSymbol(session) as? FirRegularClassSymbol ?: return
    val classIds = session.metroFirBuiltIns.classIds
    val isQualifier = annotationClass.isAnnotatedWithAny(session, classIds.qualifierAnnotations)
    val isScope = annotationClass.isAnnotatedWithAny(session, classIds.scopeAnnotations)
    val requiresBinaryRetention = isQualifier || isScope
    val checkedAtDeclaration =
      annotationClass.origin is FirDeclarationOrigin.Source &&
        annotationClass.moduleData == session.moduleData
    if (requiresBinaryRetention && !checkedAtDeclaration) {
      annotationClass.checkRetention(source)
    }

    val roles = buildList {
      if (isQualifier) {
        add("qualifier")
      }
      if (isScope) {
        add("scope")
      }
      if (annotationClass.isAnnotatedWithAny(session, classIds.mapKeyAnnotations)) {
        add("map key")
      }
    }
    if (roles.size < 2) return

    reporter.reportOn(
      source,
      metroDiagnostics.CONFLICTING_ANNOTATION_ROLES,
      annotationClass.name.asString(),
      roles.joinToString(),
    )
  }

  /** Check source annotations once at their declaration, even if they have no uses. */
  object Declaration : FirClassChecker(MppCheckerKind.Common) {
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: FirClass) {
      if (declaration.classKind != ClassKind.ANNOTATION_CLASS) {
        return
      }
      if (declaration.origin !is FirDeclarationOrigin.Source) {
        return
      }

      val session = context.session
      val classIds = session.metroFirBuiltIns.classIds
      val symbol = declaration.symbol
      if (
        symbol.isAnnotatedWithAny(session, classIds.qualifierAnnotations) ||
          symbol.isAnnotatedWithAny(session, classIds.scopeAnnotations)
      ) {
        symbol.checkRetention(declaration.source)
      }
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun FirClassSymbol<*>.checkRetention(source: KtSourceElement?) {
    val session = context.session
    if (
      getAnnotationRetention(session) == AnnotationRetention.SOURCE ||
        hasJavaSourceRetention(session)
    ) {
      reporter.reportOn(source, metroDiagnostics.INVALID_ANNOTATION_RETENTION, name.asString())
    }
  }

  // Kotlin also accepts the deprecated Java @Retention on Kotlin declarations.
  private fun FirClassSymbol<*>.hasJavaSourceRetention(session: FirSession): Boolean {
    val retention = getAnnotationByClassId(javaRetention, session) ?: return false
    val argument =
      retention.argumentAsOrNull<FirPropertyAccessExpression>(
        session,
        StandardNames.DEFAULT_VALUE_PARAMETER,
        0,
      ) ?: return false
    return argument.calleeReference.toResolvedCallableSymbol()?.name?.asString() ==
      AnnotationRetention.SOURCE.name
  }
}
