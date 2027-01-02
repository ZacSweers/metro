// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.MetroHints
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.api.fir.FirContributionHintProvider
import dev.zacsweers.metro.compiler.api.fir.MetroContributions
import dev.zacsweers.metro.compiler.fir.Keys
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.constructType
import dev.zacsweers.metro.compiler.fir.markAsDeprecatedHidden
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.metroFirCaches
import dev.zacsweers.metro.compiler.fir.predicates
import dev.zacsweers.metro.compiler.fir.resolvedScopeClassId
import dev.zacsweers.metro.compiler.fir.usesContributionProviderPath
import dev.zacsweers.metro.compiler.fir.visibility
import dev.zacsweers.metro.compiler.ir.transformers.HintGenerator
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.caches.FirCache
import org.jetbrains.kotlin.fir.caches.firCachesFactory
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassIdSafe
import org.jetbrains.kotlin.fir.extensions.ExperimentalTopLevelDeclarationsGenerationApi
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.MemberGenerationContext
import org.jetbrains.kotlin.fir.extensions.declarationGenerators
import org.jetbrains.kotlin.fir.extensions.extensionService
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.scopes.getSingleClassifier
import org.jetbrains.kotlin.fir.scopes.impl.declaredMemberScope
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName

private const val SERIALIZATION_GENERATOR =
  "org.jetbrains.kotlinx.serialization.compiler.fir.SerializationFirResolveExtension"

/**
 * Generates hint marker functions in FIR for classes with contributing annotations.
 *
 * Kotlin recompiles the file of every symbol a lookup predicate query returns on every incremental
 * build. That's how it keeps FIR-generated hints up to date (KT-75864). Only query for classes that
 * actually get hints.
 */
internal class ContributionHintFirGenerator(
  session: FirSession,
  private val externalHintExtensions: List<FirContributionHintProvider>,
  private val hasMetroExtensionGenerators: Boolean,
  localPackage: FqName?,
) : FirDeclarationGenerationExtension(session) {

  // Local markers only signal scope membership changes. Graphs never discover bindings from them.
  private val localOnly = localPackage != null
  private val markerPackage = localPackage ?: MetroIds.FqNames.metroHintsPackage

  private fun contributedClassSymbols(): List<FirClassSymbol<*>> {
    val contributedClasses =
      session.predicateBasedProvider.getSymbolsByPredicate(
        session.predicates.contributesAnnotationPredicate,
      )

    val wrappers = session.metroFirCaches.contributingFunctionWrappers()
    return (contributedClasses + nestedGraphExtensionFactories() + wrappers)
      .filterIsInstance<FirClassSymbol<*>>()
      .filterNot { it.visibility(session) == Visibilities.Private }
      .distinct()
  }

  private fun nestedGraphExtensionFactories(): List<FirClassSymbol<*>> {
    // The contribution predicate finds source factories but can miss generated nested factories.
    if (!hasMetroExtensionGenerators && !hasOtherFirGenerators()) {
      return emptyList()
    }

    return session.predicateBasedProvider
      .getSymbolsByPredicate(session.predicates.graphExtensionPredicate)
      .filterIsInstance<FirClassSymbol<*>>()
      .flatMap { graphExtension ->
        val memberScope = graphExtension.declaredMemberScope(session, memberRequiredPhase = null)
        memberScope.getClassifierNames().mapNotNull { name ->
          memberScope.getSingleClassifier(name) as? FirClassSymbol<*>
        }
      }
      .filter { nestedClass ->
        nestedClass.annotationsIn(session, session.classIds.allContributesAnnotations).any()
      }
  }

  private fun hasOtherFirGenerators(): Boolean {
    // Metro registers its composite and, on newer compilers, a shared companion generator.
    val metroGeneratorCount =
      if (session.compatContext.supportsSharedCompanions) {
        2
      } else {
        1
      }

    // Serialization generates serializers and companions.
    // An exact match keeps the scan if Kotlin renames the generator or adds another one.
    val generators = session.extensionService.declarationGenerators
    return generators.count { it.javaClass.name != SERIALIZATION_GENERATOR } != metroGeneratorCount
  }

  /**
   * Each hint overload maps its contributing class to the scope of its IR-generated provider
   * container, if any.
   */
  private val contributedClassesByScope:
    FirCache<Unit, Map<CallableId, Map<FirClassSymbol<*>, ClassId?>>, Unit> =
    session.firCachesFactory.createCache { _, _ ->
      val callableIds = mutableMapOf<CallableId, MutableMap<FirClassSymbol<*>, ClassId?>>()

      fun hintsFor(scope: ClassId) =
        callableIds.getOrPut(CallableId(markerPackage, MetroHints.hintFunctionName(scope))) {
          mutableMapOf()
        }

      val builtIns = session.metroFirBuiltIns
      val generateContributionProviders =
        !localOnly && builtIns.options.generateContributionProviders
      val generateClassesInIr = builtIns.options.generateClassesInIr

      val contributingClasses = contributedClassSymbols()
      for (contributingClass in contributingClasses) {
        val contributions =
          contributingClass
            .annotationsIn(session, session.classIds.allContributesAnnotations)
            .toList()

        if (contributions.isEmpty()) {
          continue
        }

        val typeResolver = contributingClass.contributionResolver(session) ?: continue

        val useContributionProviders =
          generateContributionProviders && contributingClass.usesContributionProviderPath(session)
        val useIrContainer = generateClassesInIr && useContributionProviders
        val otherScopes = mutableSetOf<ClassId>()
        for (annotation in contributions) {
          val scope = annotation.resolvedScopeClassId(session, typeResolver) ?: continue
          val needsContainer =
            useIrContainer &&
              annotation.toAnnotationClassIdSafe(session) in
                session.classIds.contributesBindingLikeAnnotations
          if (!needsContainer) {
            otherScopes += scope
            continue
          }

          // Use the source class until IR generates the container.
          val hints = hintsFor(scope)

          // Skip the container ID when two binding scopes produce the same hint name.
          val ambiguous = contributingClass in hints && hints[contributingClass] != scope
          hints[contributingClass] =
            if (ambiguous) {
              null
            } else {
              scope
            }
        }

        val useFirContainer = !generateClassesInIr && useContributionProviders
        val referenceContainer =
          useFirContainer &&
            contributions.any { annotation ->
              val classId = annotation.toAnnotationClassIdSafe(session) ?: return@any false
              classId !in session.classIds.contributesToAnnotations
            }

        if (!referenceContainer) {
          // Process @ContributesTo last so it can't hide a binding in the same scope.
          for (scope in otherScopes) {
            hintsFor(scope).putIfAbsent(contributingClass, null)
          }

          continue
        }

        // FIR-generated provider containers can be used directly as hint parameters.
        val containers =
          MetroContributions.containerScopes(
            contributingClass.classId,
            otherScopes,
            builtIns.options.maxGeneratedClassNameLength,
          )
        for ([containerClassId, scope] in containers) {
          val containerSymbol =
            session.symbolProvider.getClassLikeSymbolByClassId(containerClassId)
              as? FirClassSymbol<*> ?: continue
          hintsFor(scope)[containerSymbol] = null
        }
      }

      // Collect hints from external extensions
      externalHintExtensions
        .flatMap { it.getContributionHints() }
        .forEach { hint ->
          val classSymbol =
            session.symbolProvider.getClassLikeSymbolByClassId(hint.contributingClassId)
              as? FirClassSymbol<*> ?: return@forEach
          hintsFor(hint.scope).putIfAbsent(classSymbol, null)
        }

      callableIds
    }

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    register(session.predicates.contributesAnnotationPredicate)
    register(session.predicates.functionContributionPredicate)
    register(session.predicates.graphExtensionPredicate)
    register(session.predicates.graphExtensionFactoryPredicate)

    // Exclude assisted factories even when ContributionsFirGenerator isn't registered.
    val options = session.metroFirBuiltIns.options
    if (options.generateClassesInIr && options.generateContributionProviders) {
      register(session.predicates.assistedFactoryAnnotationPredicate)
    }

    for (extension in externalHintExtensions) {
      with(extension) { registerPredicates() }
    }
  }

  @ExperimentalTopLevelDeclarationsGenerationApi
  override fun getTopLevelCallableIds(): Set<CallableId> {
    return contributedClassesByScope.getValue(Unit, Unit).keys
  }

  @OptIn(ExperimentalTopLevelDeclarationsGenerationApi::class)
  override fun generateFunctions(
    callableId: CallableId,
    context: MemberGenerationContext?,
  ): List<FirNamedFunctionSymbol> {
    val contributionsToScope =
      contributedClassesByScope.getValue(Unit, Unit)[callableId] ?: return emptyList()
    return contributionsToScope.entries
      .sortedBy { it.key.classId.asFqNameString() }
      .map { [contributingClass, bindingScope] ->
        val containingFileName =
          HintGenerator.hintFileName(contributingClass.classId, callableId.callableName)
        with(session.compatContext) {
            createTopLevelFunction(
              Keys.ContributionHint,
              callableId,
              session.builtinTypes.unitType.coneType,
              containingFileName = containingFileName,
            ) {
              visibility =
                if (localOnly) {
                  Visibilities.Internal
                } else {
                  contributingClass.visibility(session)
                }
              valueParameter(MetroIds.Names.contributed, { contributingClass.constructType(it) })
            }
          }
          .apply {
            markAsDeprecatedHidden(session)
            if (bindingScope != null) {
              contributionHintBindingScope = bindingScope
            }
          }
          .symbol as FirNamedFunctionSymbol
      }
  }

  override fun hasPackage(packageFqName: FqName): Boolean {
    return if (packageFqName == markerPackage) {
      true
    } else {
      super.hasPackage(packageFqName)
    }
  }
}
