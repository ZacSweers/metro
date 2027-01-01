// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import androidx.collection.MutableScatterMap
import androidx.collection.ScatterSet
import androidx.collection.mutableScatterSetOf
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.MetroHints
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.PLUGIN_ID
import dev.zacsweers.metro.compiler.api.ContributionHint
import dev.zacsweers.metro.compiler.api.ContributionProvider
import dev.zacsweers.metro.compiler.api.MetroExtensionRegistrar
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.fir.MetroFirTypeResolver
import dev.zacsweers.metro.compiler.fir.generators.contributionTarget
import dev.zacsweers.metro.compiler.fir.resolvedScopeClassId
import dev.zacsweers.metro.compiler.flatMapToSet
import dev.zacsweers.metro.compiler.mapNotNullToSet
import dev.zacsweers.metro.compiler.mapToSet
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.dumpKotlinLike
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName

private typealias Scope = ClassId

/** Returns null for classes without an annotation that this provider uses to select a scope. */
internal fun interface IrContributionScopes {
  context(context: IrAnnotationContext)
  fun matchesHint(declaration: IrClass, scope: ClassId): Boolean?
}

/** Binary markers and markers generated in IR carry their scope in @MetroContribution. */
context(context: IrAnnotationContext)
internal fun IrClass.contributionMarkerScopeOrNull(): ClassId? {
  if (origin == Origins.MetroContributionClassDeclaration) {
    contributionTarget?.scope?.let {
      return it
    }
  }

  return findAnnotations(MetroIds.ClassIds.metroContribution).singleOrNull()?.requireScope()
}

// External contribution lookups are visibility-sensitive. The same scope can see different
// internal hint functions depending on which graph is doing the lookup.
// Two top-level functions can request a dynamic graph in different files. Each owns its lookups.
private data class ScopeLookupKey(val scope: Scope, val caller: IrDeclaration)

@Inject
@SingleIn(GraphProcessingScope::class)
internal class IrContributionData(
  private val local: LocalDeclarationIndex,
  private val metroContext: IrMetroContext,
  private val metroDeclarations: MetroDeclarations,
  val contributionProviders: List<ContributionProvider>,
  extensions: MetroExtensionRegistrar,
) {
  private val localContributionPackage = extensions.localContributions?.markerPackage

  // The main compiler thread can populate these caches after source contribution collection ends.
  private val externalContributions = MutableScatterMap<ScopeLookupKey, Set<IrType>>()
  private val scopeHintCache = MutableScatterMap<Scope, CallableId>()

  private fun scopeHintFor(scope: Scope): CallableId =
    scopeHintCache.getOrPut(scope) { MetroHints.hintCallableId(scope) }

  private val externalBindingContainerContributions =
    MutableScatterMap<ScopeLookupKey, ScatterSet<IrClass>>()

  private val directSupertypes = MutableScatterMap<ScopeLookupKey, Set<IrClass>>()

  // Keep the original hints for contribution-provider metadata and diagnostic visibility checks.
  private class ScopeHints(
    val functions: Collection<IrSimpleFunctionSymbol>,
    val visibleClasses: Set<IrClass>,
  )

  private val hintsByCaller = MutableScatterMap<ScopeLookupKey, ScopeHints>()
  private val markerNames = MutableScatterMap<Scope, Set<FqName>>()

  context(traceScope: TraceScope)
  fun getContributions(scope: Scope, callingDeclaration: IrDeclaration): Set<IrType> = buildSet {
    local.contributions.markers(scope)?.forEach(::add)
    addAll(findExternalContributions(scope, callingDeclaration))
  }

  context(traceScope: TraceScope)
  fun getBindingContainerContributions(
    scope: Scope,
    callingDeclaration: IrDeclaration,
  ): Set<IrClass> = buildSet {
    local.contributions.containers(scope)?.forEach(::add)
    findExternalBindingContainerContributions(scope, callingDeclaration).forEach(::add)
  }

  /**
   * Returns source-level interfaces that should be added directly as graph supertypes.
   *
   * Legacy FIR generation stores most contributions as nested `MetroContribution` markers, and the
   * merger promotes those markers back to their parent classes. IR-only class generation skips
   * those FIR markers, so direct `@ContributesTo` interfaces are tracked here and merged as raw
   * supertypes.
   */
  context(traceScope: TraceScope)
  fun getDirectSupertypes(scope: Scope, callingDeclaration: IrDeclaration): Set<IrClass> {
    return directSupertypes.getOrPut(ScopeLookupKey(scope, callingDeclaration)) {
      trace("Look up direct supertypes for $scope") {
        buildSet {
          // Interfaces contributed in this compilation are collected before metadata hint lookup.
          local.contributions.supertypes(scope)?.forEach(::add)

          if (metroContext.options.generateClassesInIr) {
            // Cross-module direct interfaces are discovered from regular contribution hints. Hidden
            // generated markers are metadata-visible too, but only source interfaces belong in the
            // graph impl's direct supertype list.
            addAll(
              scopeHints(scope, callingDeclaration).visibleClasses.filter {
                it.isDirectContributedInterface(scope)
              },
            )
          }
        }
      }
    }
  }

  private fun IrClass.isDirectContributedInterface(scope: Scope): Boolean {
    if (kind != ClassKind.INTERFACE) {
      return false
    }

    val irClass = this
    if (with(metroContext) { irClass.isBindingContainer() }) {
      return false
    }

    if (isDirectContributionTo(scope)) {
      return true
    }

    if (contributionProviders.isEmpty()) {
      return false
    }

    // Different scopes can produce the same hint name.
    val hint = ContributionHint(classIdOrFail, scope)
    return contributionProviders.any { provider ->
      val matches =
        provider.isHintedSupertype(hint) { id ->
          with(metroContext) { findAnnotations(id).any() }
        }
      if (!matches) {
        return@any false
      }

      val filter = provider as? IrContributionScopes ?: return@any true
      with(metroContext) { filter.matchesHint(irClass, scope) == true }
    }
  }

  private fun IrClass.isDirectContributionTo(scope: Scope): Boolean {
    return scope in directContributionScopes()
  }

  private fun IrClass.directContributionScopes(): Set<Scope> {
    return with(metroContext) {
      repeatableAnnotationsIn(
          metroSymbols.classIds.contributesToAnnotationsWithContainers,
          irBody = { annotations -> annotations.mapNotNull { it.scopeOrNull() } },
          firBody = { session, annotations ->
            val typeResolver = MetroFirTypeResolver.forIrUse()
            annotations.mapNotNull {
              it.resolvedScopeClassId(session, typeResolver)
            }
          },
        )
        .toSet()
    }
  }

  private fun IrClass.bindingContainerHintMatches(scope: Scope): Boolean {
    val declaredScopes = directContributionScopes()
    if (scope in declaredScopes) {
      return true
    }

    // A Hilt module can specify its scope through @InstallIn.
    val container = this
    for (provider in contributionProviders) {
      if (provider is IrContributionScopes) {
        val matches = with(metroContext) { provider.matchesHint(container, scope) }
        if (matches != null) {
          return matches
        }
      }
    }

    return declaredScopes.isEmpty()
  }

  /**
   * Record scope and marker dependencies once per request before looking in the merge caches. Every
   * caller needs a lookup even when the results for this scope are already available.
   */
  fun trackScopeHintLookup(scope: Scope, callingDeclaration: IrDeclaration) {
    val scopeHint = scopeHintFor(scope)
    val markers =
      markerNames.getOrPut(scope) {
        contributionProviders.flatMapToSet { it.lookupFqNames(scope) }
      }

    with(metroContext) {
      trackClassLookup(callingDeclaration, scopeHint.packageName, scopeHint.callableName.asString())

      // This lookup also covers the first contribution added to a previously empty scope.
      if (localContributionPackage != null) {
        trackClassLookup(
          callingDeclaration,
          localContributionPackage,
          scopeHint.callableName.asString(),
        )
      }

      for (name in markers) {
        trackClassLookup(callingDeclaration, name.parent(), name.shortName().asString())
      }
    }
  }

  private fun scopeHints(scope: Scope, callingDeclaration: IrDeclaration): ScopeHints {
    val key = ScopeLookupKey(scope, callingDeclaration)
    hintsByCaller[key]?.let {
      return it
    }

    val functionsInPackage =
      context(metroContext) { callingDeclaration.lookupFunctions(scopeHintFor(scope)) }

    context(metroContext) {
      writeDiagnostic("discovered-hints-ir", "${scope.asFqNameString()}.txt") {
        functionsInPackage.map { it.owner.dumpKotlinLike() }.sorted().joinToString("\n") +
          "\n----\nCalled by:\n${callingDeclaration.expectAsOrNull<IrDeclarationWithName>()?.name}"
      }
    }

    val contributingClasses =
      functionsInPackage
        .filter { hintFunctionSymbol ->
          val hintFunction = hintFunctionSymbol.owner
          if (hintFunction.visibility == DescriptorVisibilities.INTERNAL) {
            context(metroContext) { hintFunction.isVisibleAsInternalTo(callingDeclaration) }
          } else {
            true
          }
        }
        .mapToSet { contribution ->
          // This is the single value param
          contribution.owner.regularParameters.single().type.classOrFail.owner.also {
            // Ensure we also track the contributing class, not just the hint
            context(metroContext) { trackClassLookup(callingDeclaration, it) }
          }
        }

    val hints = ScopeHints(functionsInPackage, contributingClasses)
    hintsByCaller[key] = hints
    return hints
  }

  fun findNonFriendInternalContributionClassesForScopeInHints(
    scope: Scope,
    callingDeclaration: IrDeclaration,
  ): Set<IrClass> {
    trackScopeHintLookup(scope, callingDeclaration)
    val hints = scopeHints(scope, callingDeclaration)
    val allClasses =
      hints.functions.mapToSet { function ->
        val declaration = function.owner.regularParameters.single().type.classOrFail.owner
        context(metroContext) { trackClassLookup(callingDeclaration, declaration) }
        declaration
      }

    return allClasses - hints.visibleClasses
  }

  context(traceScope: TraceScope)
  private fun findExternalContributions(
    scope: Scope,
    callingDeclaration: IrDeclaration,
  ): Set<IrType> {
    return externalContributions.getOrPut(ScopeLookupKey(scope, callingDeclaration)) {
      trace("Look up external contributions for $scope") {
        val hints = scopeHints(scope, callingDeclaration)
        getScopedContributions(hints.visibleClasses, scope, bindingContainersOnly = false)
      }
    }
  }

  context(traceScope: TraceScope)
  private fun findExternalBindingContainerContributions(
    scope: Scope,
    callingDeclaration: IrDeclaration,
  ): Set<IrClass> {
    return externalBindingContainerContributions
      .getOrPut(ScopeLookupKey(scope, callingDeclaration)) {
        trace("Look up external contributions for $scope") {
          val hints = scopeHints(scope, callingDeclaration)
          val contributingClasses = hints.visibleClasses
          val finalSet = mutableScatterSetOf<IrClass>()
          // nativeContributions
          getScopedContributions(contributingClasses, scope, bindingContainersOnly = true).forEach {
            it.classOrNull
              ?.owner
              ?.takeIf { irClass -> metroDeclarations.findBindingContainer(irClass) != null }
              ?.let(finalSet::add)
          }
          contributingClasses.forEach { irClass ->
            if (!irClass.isDirectContributionTo(scope)) {
              return@forEach
            }
            if (metroDeclarations.findBindingContainer(irClass) != null) {
              finalSet.add(irClass)
            }
          }
          // Non-friend internal source hints remain excluded from normal contributions. Their
          // validated public contribution-provider containers can still be consumed downstream.
          for (hintFunction in hints.functions) {
            val container =
              lookupContributionProviderContainer(hintFunction.owner, scope, callingDeclaration)
                ?: continue
            if (metroDeclarations.findBindingContainer(container) != null) {
              finalSet.add(container)
            }
          }
          finalSet
        }
      }
      .asSet()
  }

  private fun lookupContributionProviderContainer(
    hint: IrSimpleFunction,
    scope: Scope,
    callingDeclaration: IrDeclaration,
  ): IrClass? {
    return context(metroContext) {
      val bytes =
        metroContext.metadataDeclarationRegistrarCompat.getCustomMetadataExtension(hint, PLUGIN_ID)
          ?: return null
      val contributingClass = hint.regularParameters.single().type.classOrFail.owner
      trackClassLookup(callingDeclaration, contributingClass)
      val containerClassId = ClassId.fromString(bytes.decodeToString())
      val container = callingDeclaration.lookupClass(containerClassId)?.owner ?: return null
      if (!container.isContributionProviderContainerFor(contributingClass.classIdOrFail, scope)) {
        return null
      }
      container
    }
  }

  /**
   * Confirms that a class found at the recorded container ID is the public contribution-provider
   * container generated for [contributingClassId] in [scope].
   *
   * FIR hints use the source class when its container is generated in IR, so downstream lookup must
   * verify the container's visibility, scope, and `@Origin` data before accepting it.
   */
  context(context: IrAnnotationContext)
  private fun IrClass.isContributionProviderContainerFor(
    contributingClassId: ClassId,
    scope: Scope,
  ): Boolean {
    if (!visibility.isPublicAPI) return false
    if (!isDirectContributionTo(scope)) return false
    val originAnnotation =
      findAnnotations(MetroIds.ClassIds.metroOrigin).singleOrNull() ?: return false
    return originAnnotation.originOrNull() == contributingClassId &&
      originAnnotation.originContextOrNull() ==
        MetroIds.StringNames.CONTRIBUTION_PROVIDER_ORIGIN_CONTEXT
  }

  // Replacement processing is intentionally NOT done here. It's handled in
  // IrContributionMerger.computeContributions() after exclusions are applied, so that
  // excluded classes don't have their `replaces` effect applied.
  context(traceScope: TraceScope)
  private fun getScopedContributions(
    contributingClasses: Collection<IrClass>,
    scope: Scope,
    bindingContainersOnly: Boolean,
  ): Set<IrType> =
    trace("Get scoped contributions for $scope") {
      contributingClasses.flatMapToSet { irClass ->
        with(metroContext) {
          if (irClass.isBindingContainer()) {
            // Top-level @BindingContainer class
            if (bindingContainersOnly && irClass.bindingContainerHintMatches(scope)) {
              setOf(irClass.defaultType)
            } else {
              emptySet()
            }
          } else {
            // Walk nested @MetroContribution classes; route by their own @BindingContainer
            // annotation so pure-binding contributions land in the binding-container bucket
            // instead of being merged in as graph supertypes.
            irClass.nestedClasses.mapNotNullToSet { nestedClass ->
              if (nestedClass.contributionMarkerScopeOrNull() != scope) {
                return@mapNotNullToSet null
              }

              val isNestedContainer = nestedClass.isBindingContainer()
              if (bindingContainersOnly == isNestedContainer) {
                nestedClass.defaultType
              } else {
                null
              }
            }
          }
        }
      }
    }
}
