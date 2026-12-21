// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.DirectDeclarationsAccess
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.utils.isCompanion
import org.jetbrains.kotlin.fir.resolve.providers.firProvider
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.resolve.toRegularClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.fir.types.FirUserTypeRef
import org.jetbrains.kotlin.fir.types.classId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

/** Each entry pairs an enclosing class with the name we've already looked up there. */
internal typealias VisitedClassifiers = MutableSet<Pair<ClassId, List<Name>>>

/**
 * Finds supertypes and enclosing-scope classifiers by their written names. Generators use it when
 * they run before Kotlin has resolved a class's supertypes.
 */
internal class FirSupertypeLookup(private val session: FirSession) {
  // Kotlin replaces written references as it resolves a class. Cache successful lookups by
  // reference so a later callback sees new supertypes and can retry incomplete lookups.
  private val resolvedClasses = session.firValues<FirResolvedTypeRef, FirRegularClassSymbol>()

  /**
   * Returns the classes that [classSymbol] directly extends or implements. Unresolved source
   * supertypes are looked up by their written names. [visited] is passed to
   * [writtenClassifierOrNull]. [ownerResolver] is Kotlin's resolver for [classSymbol]'s scope, and
   * it's tried before the written-name lookup.
   */
  fun directSuperClasses(
    classSymbol: FirClassSymbol<*>,
    visited: VisitedClassifiers = mutableSetOf(),
    ownerResolver: CompatTypeResolver? = null,
  ): List<FirRegularClassSymbol> {
    val sourceClass =
      if (classSymbol.origin is FirDeclarationOrigin.Source) {
        classSymbol.moduleData.session.firProvider.getFirClassifierByFqName(classSymbol.classId)
          as? FirClass
      } else {
        null
      }

    val superTypeRefs =
      if (sourceClass != null) {
        sourceClass.superTypeRefs
      } else {
        classSymbol.resolvedSuperTypeRefs
      }

    return superTypeRefs.mapNotNull { superTypeRef ->
      val resolved = superTypeRef.resolveInOwner(ownerResolver)
      if (resolved == null) {
        val classifierId =
          writtenClassifierOrNull(superTypeRef, classSymbol, visited) ?: return@mapNotNull null
        val classId = classifierId.expandedClassId(session, visited) ?: return@mapNotNull null

        return@mapNotNull session.symbolProvider.getClassLikeSymbolByClassId(classId)
          as? FirRegularClassSymbol
      }

      if (superTypeRef is FirResolvedTypeRef) {
        resolvedClasses.getOrCompute(superTypeRef) {
          resolved.coneType.toRegularClassSymbol(session)
        }
      } else {
        // The owner resolver can supply a temporary reference during this callback.
        resolved.coneType.toRegularClassSymbol(session)
      }
    }
  }

  /**
   * Looks up a supertype or typealias target by its written name. Kotlin checks each enclosing
   * class before the file's imports. It checks the class's nested classifiers first, then its
   * companion's, then those inherited from its superclasses.
   *
   * Enclosing classes can have unresolved supertypes too. Keep [visited] across alias expansion so
   * a cyclic supertype like `class A : A.Alias()` can't restart the same lookup.
   */
  fun writtenClassifierOrNull(
    typeRef: FirTypeRef,
    owner: FirClassLikeSymbol<*>,
    visited: VisitedClassifiers,
  ): ClassId? {
    val source = typeRef.source
    val userTypeRef = typeRef as? FirUserTypeRef ?: return null
    val qualifiers = userTypeRef.qualifier.map { it.name }

    val nested = enclosingClassifierOrNull(owner.classId, qualifiers, visited)
    if (nested != null) {
      return nested
    }

    if (source == null) {
      return null
    }

    // Contribution discovery only needs the name. Kotlin checks the original type arguments later.
    val classifierTypeRef =
      typeRefFromQualifierParts(userTypeRef.isMarkedNullable, source) {
        for (name in qualifiers) {
          part(name)
        }
      }

    // Re-entering the enclosing scopes here would start a new search without the cycle guard.
    val resolver =
      if (owner.origin is FirDeclarationOrigin.Source) {
        session.metroFirCaches.fileResolverFor(owner)
      } else {
        session.metroFirCaches.typeResolverFactory.create(owner)
      }

    return resolver?.resolveType(classifierTypeRef)?.classId
  }

  /**
   * Finds the classifier that [qualifiers] names in the scopes of [owner]'s enclosing classes, or
   * null if none declares it. Nested declarations, companion members and inherited classifiers
   * precede file imports.
   */
  @OptIn(DirectDeclarationsAccess::class)
  fun enclosingClassifierOrNull(
    owner: ClassId,
    qualifiers: List<Name>,
    visited: VisitedClassifiers = mutableSetOf(),
  ): ClassId? {
    var outerClassId = owner.outerClassId
    while (outerClassId != null) {
      val outerClass = session.symbolProvider.getClassLikeSymbolByClassId(outerClassId)
      if (outerClass is FirClassSymbol<*>) {
        val nestedClassifierId = nestedClassifierOrNull(outerClass, qualifiers)
        if (nestedClassifierId != null) {
          return nestedClassifierId
        }

        val companion =
          outerClass.declarationSymbols.filterIsInstance<FirRegularClassSymbol>().firstOrNull {
            it.isCompanion
          }
        if (companion != null) {
          val companionClassifierId = nestedClassifierOrNull(companion, qualifiers)
          if (companionClassifierId != null) {
            return companionClassifierId
          }
        }
        val inheritedClassifierId = inheritedClassifierOrNull(outerClass, qualifiers, visited)
        if (inheritedClassifierId != null) {
          return inheritedClassifierId
        }
      }
      outerClassId = outerClassId.outerClassId
    }

    return null
  }

  /** Returns the ID of the classifier at [qualifiers] inside [owner], or null if none exists. */
  private fun nestedClassifierOrNull(owner: FirClassSymbol<*>, qualifiers: List<Name>): ClassId? {
    val nestedClassId = qualifiers.fold(owner.classId) { id, name -> id.createNestedClassId(name) }

    // Asking the symbol provider for a missing nested name triggers declaration generation.
    // A Hilt component lookup could then start the same annotation scan again.
    if (owner.origin is FirDeclarationOrigin.Source) {
      val provider = owner.moduleData.session.firProvider
      return provider.getFirClassifierByFqName(nestedClassId)?.symbol?.classId
    }

    return session.symbolProvider.getClassLikeSymbolByClassId(nestedClassId)?.classId
  }

  /**
   * Finds a classifier nested in one of [classSymbol]'s superclasses. Kotlin puts these in scope
   * for classes nested in [classSymbol]. It skips superinterfaces, so this does too.
   */
  private fun inheritedClassifierOrNull(
    classSymbol: FirClassSymbol<*>,
    qualifiers: List<Name>,
    visited: VisitedClassifiers,
  ): ClassId? {
    if (!visited.add(classSymbol.classId to qualifiers)) {
      return null
    }
    for (superClass in directSuperClasses(classSymbol, visited)) {
      if (superClass.classKind != ClassKind.CLASS) {
        continue
      }
      val nestedClassifierId = nestedClassifierOrNull(superClass, qualifiers)
      if (nestedClassifierId != null) {
        return nestedClassifierId
      }
      val inheritedClassifierId = inheritedClassifierOrNull(superClass, qualifiers, visited)
      if (inheritedClassifierId != null) {
        return inheritedClassifierId
      }
    }
    return null
  }
}
