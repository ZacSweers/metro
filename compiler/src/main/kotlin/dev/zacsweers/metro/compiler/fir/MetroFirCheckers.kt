// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.api.MetroExtensionRegistrar
import dev.zacsweers.metro.compiler.api.fir.FirContributionProvider
import dev.zacsweers.metro.compiler.fir.checkers.AggregationChecker
import dev.zacsweers.metro.compiler.fir.checkers.AnnotationRolesChecker
import dev.zacsweers.metro.compiler.fir.checkers.ArrayClassKeyChecker
import dev.zacsweers.metro.compiler.fir.checkers.AsContributionChecker
import dev.zacsweers.metro.compiler.fir.checkers.AssistedInjectChecker
import dev.zacsweers.metro.compiler.fir.checkers.BindingContainerCallableChecker
import dev.zacsweers.metro.compiler.fir.checkers.BindingContainerClassChecker
import dev.zacsweers.metro.compiler.fir.checkers.ContributesToBindingContainerChecker
import dev.zacsweers.metro.compiler.fir.checkers.CreateGraphChecker
import dev.zacsweers.metro.compiler.fir.checkers.DefaultBindingChecker
import dev.zacsweers.metro.compiler.fir.checkers.DependencyGraphChecker
import dev.zacsweers.metro.compiler.fir.checkers.DependencyGraphCreatorChecker
import dev.zacsweers.metro.compiler.fir.checkers.FunctionInjectionChecker
import dev.zacsweers.metro.compiler.fir.checkers.GraphLifecycleCallChecker
import dev.zacsweers.metro.compiler.fir.checkers.GraphLifecycleChecker
import dev.zacsweers.metro.compiler.fir.checkers.InjectConstructorChecker
import dev.zacsweers.metro.compiler.fir.checkers.InteropAnnotationChecker
import dev.zacsweers.metro.compiler.fir.checkers.MapKeyChecker
import dev.zacsweers.metro.compiler.fir.checkers.MembersInjectChecker
import dev.zacsweers.metro.compiler.fir.checkers.MergedContributionChecker
import dev.zacsweers.metro.compiler.fir.checkers.MultibindsChecker
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.DeclarationCheckers
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirCallableDeclarationChecker
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirClassChecker
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirDeclarationChecker
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirFileChecker
import org.jetbrains.kotlin.fir.analysis.checkers.expression.ExpressionCheckers
import org.jetbrains.kotlin.fir.analysis.checkers.expression.FirAnnotationChecker
import org.jetbrains.kotlin.fir.analysis.checkers.expression.FirExpressionChecker
import org.jetbrains.kotlin.fir.analysis.checkers.expression.FirFunctionCallChecker
import org.jetbrains.kotlin.fir.analysis.checkers.expression.FirQualifiedAccessExpressionChecker
import org.jetbrains.kotlin.fir.analysis.extensions.FirAdditionalCheckersExtension
import org.jetbrains.kotlin.fir.declarations.FirDeclaration
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.expressions.FirStatement

internal class MetroFirCheckers(
  session: FirSession,
  extensions: MetroExtensionRegistrar,
) : FirAdditionalCheckersExtension(session) {
  private val diagnosticLevels =
    DiagnosticLevels.create(session, extensions.options, extensions.compatContext)

  override val declarationCheckers: DeclarationCheckers =
    object : DeclarationCheckers() {
      override val fileCheckers: Set<FirFileChecker> =
        if (extensions.hasFirProviders && !extensions.isIde) {
          setOf(ContributionSnapshotChecker(session))
        } else {
          emptySet()
        }

      override val classCheckers: Set<FirClassChecker>
        get() =
          setOf(
              InjectConstructorChecker,
              MembersInjectChecker,
              AssistedInjectChecker,
              AggregationChecker,
              ContributesToBindingContainerChecker,
              DependencyGraphCreatorChecker,
              DependencyGraphChecker,
              BindingContainerClassChecker,
              MergedContributionChecker,
              MapKeyChecker,
              AnnotationRolesChecker.Declaration,
              ArrayClassKeyChecker.Defaults,
              DefaultBindingChecker,
            )
            .withDiagnosticLevels()

      override val callableDeclarationCheckers: Set<FirCallableDeclarationChecker>
        get() =
          setOf(
              BindingContainerCallableChecker,
              MultibindsChecker,
              FunctionInjectionChecker,
              GraphLifecycleChecker,
            )
            .withDiagnosticLevels()
    }

  override val expressionCheckers: ExpressionCheckers =
    object : ExpressionCheckers() {
      override val annotationCheckers: Set<FirAnnotationChecker>
        get() {
          return buildSet {
            add(AnnotationRolesChecker)
            add(ArrayClassKeyChecker)
            if (session.metroFirBuiltIns.options.interopAnnotationsNamedArgSeverity.isEnabled) {
              add(InteropAnnotationChecker)
            }
          }
            .withDiagnosticLevels()
        }

      override val qualifiedAccessExpressionCheckers: Set<FirQualifiedAccessExpressionChecker>
        get() = setOf(GraphLifecycleCallChecker).withDiagnosticLevels()

      override val functionCallCheckers: Set<FirFunctionCallChecker>
        get() = setOf(CreateGraphChecker, AsContributionChecker).withDiagnosticLevels()
    }

  @JvmName("declarationCheckersWithDiagnosticLevels")
  private fun <D : FirDeclaration> Set<FirDeclarationChecker<D>>.withDiagnosticLevels():
    Set<FirDeclarationChecker<D>> {
    return diagnosticLevels?.wrapDeclarationCheckers(this) ?: this
  }

  @JvmName("expressionCheckersWithDiagnosticLevels")
  private fun <E : FirStatement> Set<FirExpressionChecker<E>>.withDiagnosticLevels():
    Set<FirExpressionChecker<E>> {
    return diagnosticLevels?.wrapExpressionCheckers(this) ?: this
  }
}

/**
 * File checks run after annotation resolution. The platform session sees the target classpath even
 * when all source files are common. Each source set can also have its own contributions.
 */
private class ContributionSnapshotChecker(session: FirSession) :
  FirFileChecker(MppCheckerKind.Platform) {
  private val snapshot by lazy {
    for (sourceSet in session.allSessions) {
      val builtIns = sourceSet.metroFirBuiltIns

      for (provider in builtIns.contributionProviders) {
        if (provider !is FirContributionProvider) {
          continue
        }

        val snapshot = provider.snapshotForIr() ?: continue
        builtIns.extensions.irContributions { snapshot }
      }
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter)
  override fun check(declaration: FirFile) = snapshot
}
