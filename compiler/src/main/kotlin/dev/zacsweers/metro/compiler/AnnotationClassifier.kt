// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.MetroAnnotations.Kind
import java.util.EnumSet

/** A property, its accessors and its backing field describe one callable binding. */
internal enum class AnnotationSite {
  Class,
  Callable,
  Parameter,
  Other,
}

/**
 * Matches configured annotation IDs at each declaration site. The same ID can have different
 * meanings, such as `@Provides` on a function and on a graph factory parameter.
 */
internal class AnnotationClassifier<Id>(
  private val classes: Map<Id, Kind>,
  private val callables: Map<Id, Kind>,
  private val parameters: Map<Id, Kind>,
  private val shared: Map<Id, Kind>,
  private val scopes: Set<Id>,
  private val qualifiers: Set<Id>,
  private val mapKeys: Set<Id>,
) {
  /** Resolve meta-annotations only when the caller needs them. */
  inline fun classify(
    site: AnnotationSite,
    id: Id,
    requested: Set<Kind>,
    hasMetaAnnotation: (Set<Id>) -> Boolean,
  ): Kind? {
    val direct =
      when (site) {
        AnnotationSite.Class -> classes[id]
        AnnotationSite.Callable -> callables[id]
        AnnotationSite.Parameter -> parameters[id]
        AnnotationSite.Other -> null
      }
    if (direct != null && direct in requested) {
      return direct
    }

    val common = shared[id]
    if (common != null && common in requested) {
      return common
    }

    return when {
      Kind.Scope in requested && hasMetaAnnotation(scopes) -> Kind.Scope
      Kind.Qualifier in requested && hasMetaAnnotation(qualifiers) -> Kind.Qualifier
      Kind.MapKey in requested && hasMetaAnnotation(mapKeys) -> Kind.MapKey
      else -> null
    }
  }
}

/**
 * Combines the annotations on a binding's declaration sites and keeps conflicts for diagnostics.
 */
internal class AnnotationCollector<T : Any> {
  private val present = EnumSet.noneOf(Kind::class.java)
  private var multibinds: T? = null
  private var assisted: T? = null
  private var lazyClassKey: T? = null
  private var scopes: Set<T> = emptySet()
  private var qualifiers: Set<T> = emptySet()
  private var mapKeys: Set<T> = emptySet()

  inline fun add(kind: Kind, annotation: () -> T) {
    when (kind) {
      Kind.Multibinds -> multibinds = multibinds ?: annotation()
      Kind.Assisted -> assisted = assisted ?: annotation()
      Kind.LazyClassKey -> lazyClassKey = lazyClassKey ?: annotation()
      Kind.Scope -> scopes += annotation()
      Kind.Qualifier -> qualifiers += annotation()
      Kind.MapKey -> mapKeys += annotation()
      else -> present.add(kind)
    }
  }

  fun result(): MetroAnnotations<T> =
    MetroAnnotations(
      isDependencyGraph = Kind.DependencyGraph in present,
      isDependencyGraphFactory = Kind.DependencyGraphFactory in present,
      isInject = Kind.Inject in present,
      isAssistedInject = Kind.AssistedInject in present,
      isProvides = Kind.Provides in present,
      isBinds = Kind.Binds in present,
      isBindsInstance = Kind.BindsInstance in present,
      isIntoSet = Kind.IntoSet in present,
      isElementsIntoSet = Kind.ElementsIntoSet in present,
      isIntoMap = Kind.IntoMap in present,
      isAssistedFactory = Kind.AssistedFactory in present,
      isComposable = Kind.Composable in present,
      isBindsOptionalOf = Kind.BindsOptionalOf in present,
      isOptionalBinding = Kind.OptionalBinding in present,
      isGraphPrivate = Kind.GraphPrivate in present,
      multibinds = multibinds,
      assisted = assisted,
      scope = scopes.firstOrNull(),
      scopes = scopes,
      qualifier = qualifiers.firstOrNull(),
      qualifiers = qualifiers,
      mapKey = mapKeys.firstOrNull(),
      mapKeys = mapKeys,
      lazyClassKey = lazyClassKey,
    )
}
