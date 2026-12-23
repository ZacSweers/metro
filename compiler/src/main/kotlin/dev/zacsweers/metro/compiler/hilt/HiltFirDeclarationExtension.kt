// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.hilt

import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.api.ContributionHint
import dev.zacsweers.metro.compiler.api.fir.FirContributionHintProvider
import dev.zacsweers.metro.compiler.api.fir.MetroFirDeclarationGenerationExtension
import dev.zacsweers.metro.compiler.fir.MetroFirTypeResolver
import dev.zacsweers.metro.compiler.fir.argumentAsOrNull
import dev.zacsweers.metro.compiler.fir.generators.ContributionsFirGenerator
import dev.zacsweers.metro.compiler.fir.resolveClassId
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.FirCall
import org.jetbrains.kotlin.fir.expressions.FirExpression
import org.jetbrains.kotlin.fir.expressions.FirGetClassCall
import org.jetbrains.kotlin.fir.expressions.FirVarargArgumentsExpression
import org.jetbrains.kotlin.fir.expressions.arguments
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.name.ClassId

/**
 * Bridges in-round Hilt declarations into Metro's normal contribution pipeline.
 *
 * Modules only need contribution hints; Dagger interop later recognizes them as binding containers.
 * Entry points also report [MetroFirDeclarationGenerationExtension.ContributionTarget]s so
 * [ContributionsFirGenerator] can generate the same nested contribution interface used for
 * `@ContributesTo`.
 */
internal class HiltFirDeclarationExtension(
  session: FirSession,
  private val options: MetroOptions,
) : MetroFirDeclarationGenerationExtension(session), FirContributionHintProvider {

  private val componentScopes
    get() = session.hilt.componentScopes

  // HiltSessionComponent registers the shared predicates.
  override fun FirDeclarationPredicateRegistrar.registerPredicates() {}

  override fun getContributionHints(): List<ContributionHint> {
    val hints = mutableListOf<ContributionHint>()

    // Current-compilation modules and entry points also emit hints for downstream modules.
    for (installIn in componentScopes.inRoundInstallIns) {
      if (!installIn.isModule && !installIn.isEntryPoint) continue
      for (scope in installIn.resolvedScopes(componentScopes)) {
        hints += ContributionHint(installIn.classId, scope)
      }
    }

    return hints
  }

  override fun getContributionTargets(): List<ContributionTarget> {
    if (options.generateClassesInIr) return emptyList()

    val targets = mutableListOf<ContributionTarget>()
    for (installIn in componentScopes.inRoundInstallIns) {
      if (!installIn.isEntryPoint) continue
      for (scope in installIn.resolvedScopes(componentScopes)) {
        targets += ContributionTarget(installIn.classId, scope)
      }
    }
    return targets
  }
}

/** Parsed shape of an in-round source class annotated with `@InstallIn`. */
internal data class InRoundInstallIn(
  val classId: ClassId,
  val components: List<ClassId>,
  val isModule: Boolean,
  val isEntryPoint: Boolean,
) {
  fun resolvedScopes(componentScopes: HiltComponentScopeMapping): List<ClassId> =
    components.mapNotNull(componentScopes::resolveScope).distinct()
}

/**
 * Reads the `value: Class<?>[]` argument of `@InstallIn`.
 *
 * FIR may represent the argument as a single class call, vararg class calls, or a collection
 * literal. The resolver fallback covers phases where annotation arguments have not yet been fully
 * resolved.
 */
internal fun FirAnnotation.installInComponents(
  session: FirSession,
  typeResolver: MetroFirTypeResolver?,
): List<ClassId> {
  val arg =
    argumentAsOrNull<FirExpression>(session, StandardNames.DEFAULT_VALUE_PARAMETER, index = 0)
      ?: return emptyList()
  val classCalls: List<FirGetClassCall> =
    when (arg) {
      is FirGetClassCall -> listOf(arg)
      is FirVarargArgumentsExpression -> arg.arguments.filterIsInstance<FirGetClassCall>()
      is FirCall -> arg.arguments.filterIsInstance<FirGetClassCall>()
      else -> emptyList()
    }
  return classCalls.mapNotNull { it.resolveClassId(session, typeResolver) }
}
