// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.MetroAnnotations.Kind
import dev.zacsweers.metro.compiler.fir.MetroFirAnnotation
import dev.zacsweers.metro.compiler.fir.allAnnotations
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.findInjectConstructorsImpl
import dev.zacsweers.metro.compiler.fir.isCli
import dev.zacsweers.metro.compiler.fir.isResolved
import dev.zacsweers.metro.compiler.fir.metroFirCaches
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataKey
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataRegistry
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.isBodyResolve
import org.jetbrains.kotlin.fir.declarations.resolvePhase
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassIdSafe
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.resolve.getContainingClassSymbol
import org.jetbrains.kotlin.fir.resolve.toClassSymbol
import org.jetbrains.kotlin.fir.symbols.FirBasedSymbol
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirBackingFieldSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirConstructorSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertyAccessorSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertySymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirValueParameterSymbol
import org.jetbrains.kotlin.fir.types.ConeClassLikeType
import org.jetbrains.kotlin.fir.types.resolvedType
import org.jetbrains.kotlin.name.ClassId

private object MetroMarkerIndex : FirDeclarationDataKey()

/** A scope, qualifier or map key marker that IR can check first on this annotation class. */
internal var FirClass.metroMarkerIndex: Int? by FirDeclarationDataRegistry.data(MetroMarkerIndex)
  private set

@OptIn(SymbolInternals::class)
private fun FirClassSymbol<*>.hasMetroMarker(session: FirSession, names: Set<ClassId>): Boolean {
  val marker =
    resolvedCompilerAnnotationsWithClassIds.firstOrNull {
      it.isResolved && it.toAnnotationClassIdSafe(session) in names
    } ?: return false

  // An early FIR query can miss a marker that's still being resolved.
  if (!session.isCli() || origin !is FirDeclarationOrigin.Source) {
    return true
  }

  val declaration = fir
  if (declaration.annotations.size > 1 && declaration.metroMarkerIndex == null) {
    val index = declaration.annotations.indexOf(marker)
    if (index >= 0) {
      declaration.metroMarkerIndex = index
    }
  }

  return true
}

internal fun FirBasedSymbol<*>.metroAnnotations(
  session: FirSession,
  vararg kinds: Kind,
): MetroAnnotations<MetroFirAnnotation> {
  return metroAnnotations(session, kindSetOf(*kinds))
}

internal fun FirBasedSymbol<*>.metroAnnotations(
  session: FirSession,
  kinds: Set<Kind> = MetroAnnotations.ALL_KINDS,
): MetroAnnotations<MetroFirAnnotation> {
  val ids = session.classIds
  val collector = AnnotationCollector<MetroFirAnnotation>()

  fun read(site: AnnotationSite, annotation: FirAnnotation) {
    if (!annotation.isResolved) {
      return
    }

    val annotationType = annotation.resolvedType as? ConeClassLikeType ?: return
    val annotationClass = annotationType.toClassSymbol(session) ?: return
    val kind =
      ids.annotationClassifier.classify(site, annotationClass.classId, kinds) { metaAnnotations ->
        annotationClass.hasMetroMarker(session, metaAnnotations)
      } ?: return

    collector.add(kind) { MetroFirAnnotation(annotation, session) }
  }

  fun FirBasedSymbol<*>.readSite(site: AnnotationSite) {
    for (annotation in resolvedCompilerAnnotationsWithClassIds) {
      read(site, annotation)
    }
  }

  val property =
    when (this) {
      is FirPropertySymbol -> this
      is FirPropertyAccessorSymbol -> propertySymbol
      is FirBackingFieldSymbol -> propertySymbol
      else -> null
    }

  when {
    property != null -> {
      for (annotation in property.allAnnotations()) {
        read(AnnotationSite.Callable, annotation)
      }
    }

    this is FirNamedFunctionSymbol -> readSite(AnnotationSite.Callable)
    this is FirValueParameterSymbol -> readSite(AnnotationSite.Parameter)
    this is FirConstructorSymbol -> {
      readSite(AnnotationSite.Other)
      getContainingClassSymbol()?.readSite(AnnotationSite.Class)
    }

    this is FirClassSymbol<*> -> {
      readSite(AnnotationSite.Class)
      val constructor =
        findInjectConstructorsImpl(session, ids.injectAnnotations, checkClass = true).singleOrNull()
      constructor?.constructor?.readSite(AnnotationSite.Other)
    }

    else -> readSite(AnnotationSite.Other)
  }

  return collector.result()
}

/**
 * Only checker calls can reuse complete annotation results after body resolution. Generators pass
 * an explicit session and can see annotations before resolution has finished.
 */
@OptIn(SymbolInternals::class)
context(checkerContext: CheckerContext)
internal fun FirBasedSymbol<*>.metroAnnotations(
  kinds: Set<Kind> = MetroAnnotations.ALL_KINDS,
): MetroAnnotations<MetroFirAnnotation> {
  val session = checkerContext.session
  if (!fir.resolvePhase.isBodyResolve || kinds != MetroAnnotations.ALL_KINDS) {
    return metroAnnotations(session, kinds)
  }

  return session.metroFirCaches.annotations.getValue(this, null)
}
