// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.hilt

import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.api.ContributionHint
import dev.zacsweers.metro.compiler.api.fir.FirContributionHintProvider
import dev.zacsweers.metro.compiler.api.fir.MetroFirDeclarationGenerationExtension
import dev.zacsweers.metro.compiler.fir.Keys
import dev.zacsweers.metro.compiler.fir.MetroFirTypeResolver
import dev.zacsweers.metro.compiler.fir.argumentAsOrNull
import dev.zacsweers.metro.compiler.fir.callableDeclarations
import dev.zacsweers.metro.compiler.fir.callableSymbols
import dev.zacsweers.metro.compiler.fir.cliCached
import dev.zacsweers.metro.compiler.fir.effectiveVisibility
import dev.zacsweers.metro.compiler.fir.generateMemberFunction
import dev.zacsweers.metro.compiler.fir.generators.ContributionsFirGenerator
import dev.zacsweers.metro.compiler.fir.isAbstract
import dev.zacsweers.metro.compiler.fir.isSuspend
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.resolveClassId
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.descriptors.EffectiveVisibility
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.origin
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.FirCall
import org.jetbrains.kotlin.fir.expressions.FirExpression
import org.jetbrains.kotlin.fir.expressions.FirGetClassCall
import org.jetbrains.kotlin.fir.expressions.FirVarargArgumentsExpression
import org.jetbrains.kotlin.fir.expressions.arguments
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.MemberGenerationContext
import org.jetbrains.kotlin.fir.plugin.createMemberProperty
import org.jetbrains.kotlin.fir.resolve.getContainingClassSymbol
import org.jetbrains.kotlin.fir.resolve.toSymbol
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertySymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.types.classId
import org.jetbrains.kotlin.fir.types.isSubtypeOf
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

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

  // Kotlin copies the internal entry point receiver to fake overrides inherited through a Java
  // wrapper.
  // An abstract override on the graph gives the accessor a visible receiver before FIR2IR
  // validation.
  private val wrappedAccessors by session.cliCached {
    buildMap {
      for ([wrapper, original] in session.hilt.wrappedEntryPoints) {
        val entry = original.toSymbol(session) as? FirRegularClassSymbol ?: continue
        val members =
          entry.callableSymbols(session).filter { member ->
            if (!member.isAccessor() || !member.isAbstract(session)) {
              return@filter false
            }

            val declaringClass = member.getContainingClassSymbol()
            declaringClass?.effectiveVisibility(session) == EffectiveVisibility.Internal
          }
        if (members.isNotEmpty()) {
          put(wrapper, members)
        }
      }
    }
  }

  private fun FirCallableSymbol<*>.isAccessor(): Boolean {
    if (receiverParameterSymbol != null || typeParameterSymbols.isNotEmpty()) {
      return false
    }

    if (contextParameterSymbols.isNotEmpty()) {
      return false
    }

    return when (this) {
      is FirNamedFunctionSymbol -> valueParameterSymbols.isEmpty() && !isSuspend(session)
      is FirPropertySymbol -> isVal
      else -> false
    }
  }

  private val wrappedNames by session.cliCached {
    buildSet {
      for (members in wrappedAccessors.values) {
        members.mapTo(this) { it.name }
      }
    }
  }

  @OptIn(SymbolInternals::class)
  override fun getCallableNamesForClass(
    classSymbol: FirClassSymbol<*>,
    context: MemberGenerationContext,
  ): Set<Name> {
    if (!session.metroFirBuiltIns.contributionSupertypes.needTransformSupertypes(classSymbol.fir)) {
      return emptySet()
    }

    // FIR asks for names before it adds the contributed supertypes to this graph.
    return wrappedNames
  }

  private inline fun <reified T : FirCallableSymbol<*>> accessor(
    owner: FirClassSymbol<*>,
    name: Name,
  ): T? {
    val declared = owner.callableDeclarations(session, includeSelf = true, includeAncestors = false)
    if (declared.any { it is T && it.name == name && it.isAccessor() }) {
      return null
    }

    val accessors = wrappedAccessors
    val candidates =
      owner.resolvedSuperTypes.mapNotNull { type ->
        accessors[type.classId]?.firstOrNull { it is T && it.name == name } as? T
      }

    if (candidates.isEmpty()) {
      return null
    }

    // An existing parent may already supply a narrower return type or a concrete implementation.
    val parents =
      owner
        .callableDeclarations(session, includeSelf = false, includeAncestors = true)
        .filter { it is T && it.name == name && it.isAccessor() }
        .toList()
    if (parents.any { !it.isAbstract(session) }) {
      return null
    }

    // Multiple entry points can declare the same accessor with covariant return types.
    val inherited = candidates + parents
    return candidates.firstOrNull { candidate ->
      inherited.all { candidate.resolvedReturnType.isSubtypeOf(it.resolvedReturnType, session) }
    }
  }

  @OptIn(SymbolInternals::class)
  override fun generateFunctions(
    callableId: CallableId,
    context: MemberGenerationContext?,
  ): List<FirNamedFunctionSymbol> {
    val owner = context?.owner ?: return emptyList()
    val original =
      accessor<FirNamedFunctionSymbol>(owner, callableId.callableName) ?: return emptyList()
    val function =
      generateMemberFunction(
        owner,
        original.resolvedReturnTypeRef,
        callableId,
        Keys.MetroGraphAccessorCallableOverride.origin,
        modality = Modality.ABSTRACT,
      )
    function.replaceAnnotations(original.fir.annotations)
    return listOf(function.symbol as FirNamedFunctionSymbol)
  }

  @OptIn(SymbolInternals::class)
  override fun generateProperties(
    callableId: CallableId,
    context: MemberGenerationContext?,
  ): List<FirPropertySymbol> {
    val owner = context?.owner ?: return emptyList()
    val original = accessor<FirPropertySymbol>(owner, callableId.callableName) ?: return emptyList()
    val property =
      createMemberProperty(
        owner,
        Keys.MetroGraphAccessorCallableOverride,
        callableId.callableName,
        original.resolvedReturnType,
        isVal = true,
        hasBackingField = false,
      ) {
        modality = Modality.ABSTRACT
      }
    property.replaceAnnotations(original.fir.annotations)
    property.getter?.replaceAnnotations(original.fir.getter?.annotations.orEmpty())
    return listOf(property.symbol)
  }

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
