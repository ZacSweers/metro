// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.fir.Keys
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.firValues
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.isAttachedExtensionMember
import dev.zacsweers.metro.compiler.fir.markAsDeprecatedHidden
import dev.zacsweers.metro.compiler.fir.predicates
import dev.zacsweers.metro.compiler.fir.rawOverride
import dev.zacsweers.metro.compiler.fir.rawStatusCompat
import dev.zacsweers.metro.compiler.metroAnnotations
import java.util.EnumSet
import org.jetbrains.kotlin.config.LanguageFeature
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.DirectDeclarationsAccess
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.MemberGenerationContext
import org.jetbrains.kotlin.fir.extensions.NestedClassGenerationContext
import org.jetbrains.kotlin.fir.languageVersionSettings
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.plugin.createDefaultPrivateConstructor
import org.jetbrains.kotlin.fir.plugin.createNestedClass
import org.jetbrains.kotlin.fir.resolve.getContainingClassSymbol
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirConstructorSymbol
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames
import org.jetbrains.kotlin.platform.isJs
import org.jetbrains.kotlin.platform.isWasm
import org.jetbrains.kotlin.platform.jvm.isJvm
import org.jetbrains.kotlin.platform.konan.isNative

/**
 * Generates mirror class declarations for `@Binds` and `@Multibinds`-annotated members, as well as
 * `@DefaultBinding`-annotated classes.
 */
internal class BindingMirrorClassFirGenerator(
  session: FirSession,
  private val useDirectBindingDeclarations: Boolean,
) : FirDeclarationGenerationExtension(session) {

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    register(session.predicates.bindsAnnotationPredicate)
    register(session.predicates.multibindsAnnotationPredicate)
    register(session.predicates.bindsOptionalOfAnnotationPredicate)
    register(session.predicates.defaultBindingAnnotationPredicate)
  }

  // The constructor callbacks use this set to recognize mirrors created by this extension.
  private val mirrorClassesToGenerate = session.firValues<ClassId, Unit>()

  override fun getCallableNamesForClass(
    classSymbol: FirClassSymbol<*>,
    context: MemberGenerationContext,
  ): Set<Name> {
    // Only generate constructor for the mirror class
    return if (mirrorClassesToGenerate.getValueIfComputed(classSymbol.classId) != null) {
      setOf(SpecialNames.INIT)
    } else {
      emptySet()
    }
  }

  override fun generateConstructors(context: MemberGenerationContext): List<FirConstructorSymbol> {
    return if (mirrorClassesToGenerate.getValueIfComputed(context.owner.classId) != null) {
      // Private constructor to prevent instantiation
      listOf(createDefaultPrivateConstructor(context.owner, Keys.Default).symbol)
    } else {
      emptyList()
    }
  }

  @OptIn(DirectDeclarationsAccess::class)
  override fun getNestedClassifiersNames(
    classSymbol: FirClassSymbol<*>,
    context: NestedClassGenerationContext,
  ): Set<Name> {
    val result = mutableSetOf<Name>()

    val needsBindingMirror =
      classSymbol.declarationSymbols.filterIsInstance<FirCallableSymbol<*>>().any { callable ->
        val annotations =
          callable.metroAnnotations(
            session,
            kinds =
              EnumSet.of(
                MetroAnnotations.Kind.Binds,
                MetroAnnotations.Kind.Multibinds,
                MetroAnnotations.Kind.BindsOptionalOf,
              ),
          )
        val isBinding =
          annotations.isBinds || annotations.isMultibinds || annotations.isBindsOptionalOf
        isBinding && (!useDirectBindingDeclarations || !callable.canBeReadDirectly(session))
      }

    if (needsBindingMirror) {
      mirrorClassesToGenerate.getValue(
        classSymbol.classId.createNestedClassId(MetroIds.Names.BindsMirrorClass),
        Unit,
      )
      result += MetroIds.Names.BindsMirrorClass
    }

    // Check if this class has @DefaultBinding annotation
    if (classSymbol.isAnnotatedWithAny(session, setOf(session.classIds.defaultBindingAnnotation))) {
      mirrorClassesToGenerate.getValue(
        classSymbol.classId.createNestedClassId(MetroIds.Names.DefaultBindingMirrorClass),
        Unit,
      )
      result += MetroIds.Names.DefaultBindingMirrorClass
    }

    return result
  }

  override fun generateNestedClassLikeDeclaration(
    owner: FirClassSymbol<*>,
    name: Name,
    context: NestedClassGenerationContext,
  ): FirClassLikeSymbol<*>? {
    return when (name) {
      MetroIds.Names.BindsMirrorClass -> {
        createNestedClass(owner, name, Keys.BindingMirrorClassDeclaration) {
            modality = Modality.ABSTRACT
          }
          .apply { markAsDeprecatedHidden(session) }
          .symbol
      }
      MetroIds.Names.DefaultBindingMirrorClass -> {
        createNestedClass(owner, name, Keys.DefaultBindingMirrorClassDeclaration) {
            modality = Modality.ABSTRACT
          }
          .apply { markAsDeprecatedHidden(session) }
          .symbol
      }
      else -> null
    }
  }
}

/** Checks whether another compilation can read this binding from the owner's metadata. */
@OptIn(SymbolInternals::class)
private fun FirCallableSymbol<*>.canBeReadDirectly(session: FirSession): Boolean {
  if (fir.isAttachedExtensionMember == true) {
    return false
  }

  val callableVisibility = rawStatusCompat(session).visibility
  if (callableVisibility == Visibilities.Unknown && rawOverride(session)) return false
  if (callableVisibility != Visibilities.Public && callableVisibility != Visibilities.Unknown) {
    return false
  }

  return getContainingClassSymbol()?.isEffectivelyPublicInRawFir(session) != false
}

@OptIn(SymbolInternals::class)
internal fun FirClassLikeSymbol<*>.isEffectivelyPublicInRawFir(session: FirSession): Boolean {
  var current: FirClassLikeSymbol<*>? = this
  while (current != null) {
    val classVisibility = current.rawStatusCompat(session).visibility
    if (classVisibility != Visibilities.Public && classVisibility != Visibilities.Unknown) {
      return false
    }
    current = current.getContainingClassSymbol()
  }
  return true
}

internal fun FirSession.shouldUseDirectBindingDeclarations(
  omitRedundantMirrors: Boolean,
  compatContext: CompatContext,
): Boolean {
  if (!omitRedundantMirrors) {
    return false
  }

  if (!compatContext.supportsAnnotationArgumentInvalidation) {
    return false
  }

  val platform = moduleData.platform
  val usesKlib = platform.isJs() || platform.isWasm() || platform.isNative()
  val usesReadableJvmMetadata =
    platform.isJvm() &&
      languageVersionSettings.supportsFeature(LanguageFeature.AnnotationsInMetadata)
  return usesKlib || usesReadableJvmMetadata
}
