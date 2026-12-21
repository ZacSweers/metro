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
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.fir.types.FirUserTypeRef
import org.jetbrains.kotlin.fir.types.classId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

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
   * [unresolvedSuperClassOrNull]. [ownerResolver] is Kotlin's resolver for [classSymbol]'s scope,
   * and it's tried before the written-name lookup.
   */
  fun directSuperClasses(
    classSymbol: FirClassSymbol<*>,
    visited: MutableSet<Pair<ClassId, List<Name>>> = mutableSetOf(),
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
        return@mapNotNull unresolvedSuperClassOrNull(superTypeRef, classSymbol, visited)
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
   * Finds an unresolved supertype from its written name. Like Kotlin, this checks each enclosing
   * class before the file's imports. At each enclosing class, it checks the class's nested
   * classifiers, then its companion's, then those inherited from its superclasses. Typealiases are
   * expanded.
   *
   * Enclosing classes' supertypes can be unresolved too, so this looks them up recursively.
   * [visited] holds each class and written name already searched, which stops cycles in invalid
   * code.
   */
  private fun unresolvedSuperClassOrNull(
    superTypeRef: FirTypeRef,
    owner: FirClassSymbol<*>,
    visited: MutableSet<Pair<ClassId, List<Name>>>,
  ): FirRegularClassSymbol? {
    val source = superTypeRef.source
    val userTypeRef = superTypeRef as? FirUserTypeRef ?: return null
    val qualifiers = userTypeRef.qualifier.map { it.name }

    val nested = enclosingClassifierOrNull(owner.classId, qualifiers, visited)
    if (nested != null) {
      return expandedRegularClassOrNull(nested)
    }

    if (source == null) {
      return null
    }

    // Finding the class only needs its qualified name, so type arguments can stay unresolved.
    val classifierTypeRef =
      typeRefFromQualifierParts(userTypeRef.isMarkedNullable, source) {
        for (name in qualifiers) {
          part(name)
        }
      }
    // Re-entering the enclosing scopes here would start a new search without the cycle guard.
    val typeResolver = session.metroFirCaches.fileResolverFor(owner) ?: return null
    val classifierId = typeResolver.resolveType(classifierTypeRef).classId ?: return null
    return expandedRegularClassOrNull(classifierId)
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
    visited: MutableSet<Pair<ClassId, List<Name>>> = mutableSetOf(),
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
    visited: MutableSet<Pair<ClassId, List<Name>>>,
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

  /**
   * Expands [classifierId] if it's a typealias. The alias's expansion can still be unresolved, so
   * this reads its written name.
   */
  private fun expandedRegularClassOrNull(classifierId: ClassId): FirRegularClassSymbol? {
    val classId = classifierId.expandedClassId(session) ?: return null
    return session.symbolProvider.getClassLikeSymbolByClassId(classId) as? FirRegularClassSymbol
  }
}
