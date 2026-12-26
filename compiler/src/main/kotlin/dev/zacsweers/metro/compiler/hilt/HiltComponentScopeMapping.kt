// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.hilt

import dev.zacsweers.metro.compiler.HiltBuiltInComponents
import dev.zacsweers.metro.compiler.fir.MetroFirTypeResolver
import dev.zacsweers.metro.compiler.fir.cliCached
import dev.zacsweers.metro.compiler.fir.firValues
import dev.zacsweers.metro.compiler.fir.getOrCompute
import dev.zacsweers.metro.compiler.fir.isCli
import dev.zacsweers.metro.compiler.fir.metroFirCaches
import dev.zacsweers.metro.compiler.mapNotNullToSet
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassIdSafe
import org.jetbrains.kotlin.fir.extensions.predicateBasedProvider
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.name.ClassId

/**
 * Maps Hilt component class IDs to the Metro scope key used for contribution aggregation.
 *
 * Standard Android Hilt components are mapped directly. Custom `@DefineComponent` interfaces are
 * mapped by looking for a scope annotation on the component interface itself.
 *
 * The session shares successful lookups. Failed lookups can be retried once a later FIR phase has
 * resolved the annotations.
 */
internal class HiltComponentScopeMapping(private val session: FirSession) {

  /**
   * Successful component-to-scope lookups. Null results are retried because custom component
   * annotations may not be ready in every FIR phase.
   */
  private val cache = session.firValues<ClassId, ClassId>()

  /** Returns the Metro scope ClassId for [componentClassId], or null if no mapping is known. */
  fun resolveScope(componentClassId: ClassId): ClassId? {
    BUILT_INS[componentClassId]?.let {
      return it
    }
    if (!session.isCli()) {
      return resolveDefineComponentScope(componentClassId)
    }

    return cache.getOrCompute(componentClassId) { resolveDefineComponentScope(componentClassId) }
  }

  /** The IDE may discover new @InstallIn declarations between queries. */
  val inRoundInstallIns by session.cliCached {
    scanInRoundInstallIns(session.metroFirCaches.typeResolverFactory)
  }

  private val inRoundByClassId by session.cliCached { inRoundInstallIns.associateBy { it.classId } }

  /**
   * Reads `@InstallIn`'s components for [classSymbol]. CLI source declarations share a scan. IDE
   * requests and upstream classes read the annotation directly.
   */
  fun installInComponents(
    classSymbol: FirRegularClassSymbol,
    typeResolver: MetroFirTypeResolver?,
  ): List<ClassId> {
    if (session.isCli()) {
      inRoundByClassId[classSymbol.classId]?.let {
        return it.components
      }
    }

    val rawAnnotations = @OptIn(SymbolInternals::class) classSymbol.fir.annotations
    val installIn =
      rawAnnotations.firstOrNull { it.toAnnotationClassIdSafe(session) == HiltSymbols.InstallIn }
        ?: return emptyList()
    return installIn.installInComponents(session, typeResolver)
  }

  private fun scanInRoundInstallIns(
    typeResolverFactory: MetroFirTypeResolver.Factory,
  ): List<InRoundInstallIn> {
    val symbols =
      session.predicateBasedProvider.getSymbolsByPredicate(session.hilt.installInPredicate)
    if (symbols.isEmpty()) return emptyList()

    val result = mutableListOf<InRoundInstallIn>()
    for (symbol in symbols) {
      val classSymbol = symbol as? FirRegularClassSymbol ?: continue
      // Raw annotations are stable even if resolved annotation caches were populated early.
      val rawAnnotations = @OptIn(SymbolInternals::class) classSymbol.fir.annotations
      val installInAnnotation =
        rawAnnotations.firstOrNull { it.toAnnotationClassIdSafe(session) == HiltSymbols.InstallIn }
          ?: continue
      val annoClassIds = rawAnnotations.mapNotNullToSet { it.toAnnotationClassIdSafe(session) }

      val typeResolver = typeResolverFactory.create(classSymbol)
      val components = installInAnnotation.installInComponents(session, typeResolver)
      if (components.isEmpty()) continue

      val isModule = HiltSymbols.Module in annoClassIds
      val isEntryPoint = HiltSymbols.EntryPoint in annoClassIds
      if (!isModule && !isEntryPoint) continue

      result += InRoundInstallIn(classSymbol.classId, components, isModule, isEntryPoint)
    }
    return result
  }

  private fun resolveDefineComponentScope(componentClassId: ClassId): ClassId? {
    val componentSymbol =
      session.symbolProvider.getClassLikeSymbolByClassId(componentClassId) as? FirRegularClassSymbol
        ?: return null

    for (annotation in componentSymbol.resolvedCompilerAnnotationsWithClassIds) {
      val annotationClassId = annotation.toAnnotationClassIdSafe(session) ?: continue
      if (annotationClassId == HiltSymbols.DefineComponent) continue
      val annotationSymbol =
        session.symbolProvider.getClassLikeSymbolByClassId(annotationClassId)
          as? FirRegularClassSymbol ?: continue
      val isScope =
        annotationSymbol.resolvedCompilerAnnotationsWithClassIds.any { metaAnnotation ->
          metaAnnotation.toAnnotationClassIdSafe(session) == HiltSymbols.JavaxScope
        }
      if (isScope) return annotationClassId
    }
    return null
  }

  companion object {
    /** The 8 standard Android Hilt components and their canonical scopes. */
    val BUILT_INS: Map<ClassId, ClassId> =
      HiltBuiltInComponents.scopes.entries.associate { [component, scope] ->
        ClassId.fromString(component) to ClassId.fromString(scope)
      }
  }
}
