// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.MetroAnnotations.Kind
import java.util.EnumSet
import org.jetbrains.kotlin.name.ClassId

/** A property, its accessors and its backing field describe one callable binding. */
public enum class AnnotationSite {
  Class,
  Callable,
  Parameter,
  Other,
}

/**
 * Matches configured annotation IDs at each declaration site. The same ID can have different
 * meanings, such as `@Provides` on a function and on a graph factory parameter.
 */
public class AnnotationClassifier
internal constructor(
  @PublishedApi internal val options: MetroOptions,
) {
  private val classes =
    buildMap<ClassId, Kind> {
      register(Kind.AssistedFactory, options.assistedFactoryAnnotations)
      register(Kind.DependencyGraph, options.dependencyGraphAnnotations)
      register(Kind.DependencyGraphFactory, options.dependencyGraphFactoryAnnotations)
    }

  private val callables =
    buildMap<ClassId, Kind> {
      register(Kind.Binds, options.bindsAnnotations)
      register(Kind.Provides, options.providesAnnotations)
      register(Kind.IntoSet, options.intoSetAnnotations)
      register(Kind.ElementsIntoSet, options.elementsIntoSetAnnotations)
      register(Kind.IntoMap, options.intoMapAnnotations)
      register(Kind.Multibinds, options.multibindsAnnotations)
      register(Kind.OptionalBinding, options.optionalBindingAnnotations)
      put(MetroClassIds.graphPrivate, Kind.GraphPrivate)
      put(MetroClassIds.composable, Kind.Composable)

      if (options.enableDaggerRuntimeInterop) {
        put(MetroClassIds.daggerBindsOptionalOf, Kind.BindsOptionalOf)
        put(MetroClassIds.daggerLazyClassKey, Kind.LazyClassKey)
      }
    }

  private val parameters =
    buildMap<ClassId, Kind> {
      register(Kind.BindsInstance, options.providesAnnotations)
      register(Kind.Assisted, options.assistedAnnotations)
      register(Kind.OptionalBinding, options.optionalBindingAnnotations)
      put(MetroClassIds.graphPrivate, Kind.GraphPrivate)
    }

  private val shared =
    buildMap<ClassId, Kind> {
      register(Kind.Inject, options.injectAnnotations)
      register(Kind.AssistedInject, options.assistedInjectAnnotations)
    }

  private fun MutableMap<ClassId, Kind>.register(kind: Kind, ids: Set<ClassId>) {
    for (id in ids) {
      putIfAbsent(id, kind)
    }
  }

  @PublishedApi
  internal fun directKind(site: AnnotationSite, id: ClassId, requested: Set<Kind>): Kind? {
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

    return shared[id]?.takeIf { it in requested }
  }

  /** Resolve meta-annotations only when the caller needs them. */
  public inline fun classify(
    site: AnnotationSite,
    id: ClassId,
    requested: Set<Kind>,
    hasMetaAnnotation: (Set<ClassId>) -> Boolean,
  ): Kind? {
    val direct = directKind(site, id, requested)
    if (direct != null) {
      return direct
    }

    return when {
      Kind.Scope in requested && hasMetaAnnotation(options.scopeAnnotations) -> Kind.Scope
      Kind.Qualifier in requested && hasMetaAnnotation(options.qualifierAnnotations) ->
        Kind.Qualifier
      Kind.MapKey in requested && hasMetaAnnotation(options.mapKeyAnnotations) -> Kind.MapKey
      else -> null
    }
  }
}

/**
 * Combines the annotations on a binding's declaration sites and keeps conflicts for diagnostics.
 */
public class AnnotationCollector<T : Any> {
  @PublishedApi internal val present: EnumSet<Kind> = EnumSet.noneOf(Kind::class.java)
  @PublishedApi internal var multibinds: T? = null
  @PublishedApi internal var assisted: T? = null
  @PublishedApi internal var lazyClassKey: T? = null
  @PublishedApi internal var scopes: Set<T> = emptySet()
  @PublishedApi internal var qualifiers: Set<T> = emptySet()
  @PublishedApi internal var mapKeys: Set<T> = emptySet()

  public inline fun add(kind: Kind, annotation: () -> T) {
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

  public fun result(): MetroAnnotations<T> =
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
