// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.MetroAnnotations.Kind
import org.jetbrains.kotlin.name.ClassId

public class ClassIds(private val options: MetroOptions = MetroOptions()) {
  public companion object {
    public fun fromOptions(options: MetroOptions): ClassIds = ClassIds(options)
  }

  // Graphs
  internal val dependencyGraphAnnotation = MetroClassIds.dependencyGraph
  internal val dependencyGraphAnnotations = options.dependencyGraphAnnotations
  internal val dependencyGraphFactoryAnnotations = options.dependencyGraphFactoryAnnotations

  // Assisted inject
  internal val assistedInjectAnnotations = options.assistedInjectAnnotations
  internal val metroAssisted = MetroClassIds.assisted
  internal val assistedAnnotations = options.assistedAnnotations
  internal val metroAssistedFactory = MetroClassIds.assistedFactory
  internal val assistedFactoryAnnotations = options.assistedFactoryAnnotations

  internal val injectAnnotations = options.injectAnnotations

  internal val topLevelFunctionInjectAnnotations = options.topLevelFunctionInjectAnnotations

  internal val allInjectAnnotations = options.allInjectAnnotations

  internal val qualifierAnnotations = options.qualifierAnnotations
  internal val scopeAnnotations = options.scopeAnnotations
  internal val bindingContainerAnnotations = options.bindingContainerAnnotations

  internal val originAnnotations = options.originAnnotations

  internal val defaultBindingAnnotation = MetroClassIds.defaultBinding

  internal val graphPrivateAnnotation = MetroClassIds.graphPrivate

  internal val exposeImplBindingAnnotation = MetroClassIds.exposeImplBinding

  internal val contributionProviderExclusionAnnotations =
    options.contributionProviderExclusionAnnotations

  internal val optionalBindingAnnotations = options.optionalBindingAnnotations

  internal val bindsAnnotations = options.bindsAnnotations

  internal val providesAnnotations = options.providesAnnotations

  // Multibindings
  internal val intoSetAnnotations = options.intoSetAnnotations
  internal val elementsIntoSetAnnotations = options.elementsIntoSetAnnotations
  internal val mapKeyAnnotations = options.mapKeyAnnotations
  internal val intoMapAnnotations = options.intoMapAnnotations
  internal val multibindsAnnotations = options.multibindsAnnotations

  internal val contributesToAnnotations = options.contributesToAnnotations
  internal val contributesBindingAnnotations = options.contributesBindingAnnotations
  internal val contributesIntoSetAnnotations = options.contributesIntoSetAnnotations
  internal val customContributesIntoSetAnnotations = options.customContributesIntoSetAnnotations
  internal val contributesIntoMapAnnotations = options.contributesIntoMapAnnotations
  internal val graphExtensionAnnotations = options.graphExtensionAnnotations
  internal val graphExtensionFactoryAnnotations = options.graphExtensionFactoryAnnotations
  internal val allGraphExtensionAndFactoryAnnotations =
    graphExtensionAnnotations + graphExtensionFactoryAnnotations

  internal val allContributesAnnotations = options.allContributesAnnotations

  /**
   * Repeatable annotations in compiled sources behave interestingly. They get an implicit
   * `Container` nested class that has an array value of the repeated annotations. For example:
   * `ContributesBinding.Container`
   *
   * Note that not all of these may actually be repeatable, but this doesn't need to resolve it for
   * sure and is just a general catch-all.
   */
  internal val allRepeatableContributesAnnotationsContainers =
    allContributesAnnotations.toContainerAnnotations()

  internal val allContributesAnnotationsWithContainers =
    allContributesAnnotations + allRepeatableContributesAnnotationsContainers

  internal val contributesBindingAnnotationsWithContainers =
    contributesBindingAnnotations + contributesBindingAnnotations.toContainerAnnotations()

  internal val contributesToAnnotationsWithContainers =
    contributesToAnnotations + contributesToAnnotations.toContainerAnnotations()

  /** All binding-like contributes annotations (everything except `@ContributesTo`). */
  internal val contributesBindingLikeAnnotations = options.contributesBindingLikeAnnotations

  internal val contributesBindingLikeAnnotationsWithContainers =
    contributesBindingLikeAnnotations + contributesBindingLikeAnnotations.toContainerAnnotations()

  private fun Set<ClassId>.toContainerAnnotations() = mapToSet {
    it.createNestedClassId(MetroIds.Names.Container)
  }

  internal val graphLikeAnnotations = dependencyGraphAnnotations + graphExtensionAnnotations
  internal val graphFactoryLikeAnnotations =
    dependencyGraphFactoryAnnotations + graphExtensionFactoryAnnotations

  /**
   * Class-level annotations that act like @Inject for code gen purposes. This includes @Inject and
   * all @Contributes* annotations (ContributesBinding, ContributesIntoSet, ContributesIntoMap)
   * since they implicitly make a class injectable.
   *
   * Notes:
   * - `ContributesTo` is excluded since it's interface-only and doesn't make a class injectable.
   * - This should NOT be used for constructor/function/member injection sites.
   * - The inclusion of @Contributes* annotations can be controlled by the `contributesAsInject`
   *   option.
   */
  internal val injectLikeAnnotations = options.injectLikeAnnotations

  internal val providerTypes = options.providerTypes

  /**
   * Suspend-provider shapes that type parsing recognizes. This is intentionally independent of the
   * suspend-provider opt-in so a consuming module can validate signatures compiled elsewhere.
   */
  internal val suspendProviderModelingTypes = options.suspendProviderModelingTypes

  /**
   * Suspend-provider types used after validation. The explicit Metro type stays addressable so its
   * disabled use can be diagnosed; the function spelling joins only when the opt-in is enabled.
   */
  internal val suspendProviderTypes = options.suspendProviderTypes

  internal val suspendLazyTypes = options.suspendLazyTypes

  /** The zero-arg function types enabled as provider spellings. */
  internal val function0Types: Set<ClassId> = options.function0Types

  internal val ClassId?.isFunction0Like: Boolean
    get() = this != null && this in function0Types

  internal val nonFunctionProviderTypes by memoize { providerTypes - MetroClassIds.function0 }

  internal val lazyTypes = options.lazyTypes

  internal val includes = setOf(MetroClassIds.includes)

  /** Build the site-specific annotation tables once for these compiler options. */
  internal val annotationClassifier =
    AnnotationClassifier(
      classes =
        buildMap {
          register(Kind.AssistedFactory, assistedFactoryAnnotations)
          register(Kind.DependencyGraph, dependencyGraphAnnotations)
          register(Kind.DependencyGraphFactory, dependencyGraphFactoryAnnotations)
        },
      callables =
        buildMap {
          register(Kind.Binds, bindsAnnotations)
          register(Kind.Provides, providesAnnotations)
          register(Kind.IntoSet, intoSetAnnotations)
          register(Kind.ElementsIntoSet, elementsIntoSetAnnotations)
          register(Kind.IntoMap, intoMapAnnotations)
          register(Kind.Multibinds, multibindsAnnotations)
          register(Kind.OptionalBinding, optionalBindingAnnotations)
          put(graphPrivateAnnotation, Kind.GraphPrivate)
          put(MetroIds.ClassIds.Composable, Kind.Composable)

          if (options.enableDaggerRuntimeInterop) {
            put(MetroIds.ClassIds.daggerBindsOptionalOf, Kind.BindsOptionalOf)
            put(MetroIds.ClassIds.daggerLazyClassKey, Kind.LazyClassKey)
          }
        },
      parameters =
        buildMap {
          register(Kind.BindsInstance, providesAnnotations)
          register(Kind.Assisted, assistedAnnotations)
          register(Kind.OptionalBinding, optionalBindingAnnotations)
          put(graphPrivateAnnotation, Kind.GraphPrivate)
        },
      shared =
        buildMap {
          register(Kind.Inject, injectAnnotations)
          register(Kind.AssistedInject, assistedInjectAnnotations)
        },
      scopes = scopeAnnotations,
      qualifiers = qualifierAnnotations,
      mapKeys = mapKeyAnnotations,
    )

  private fun MutableMap<ClassId, Kind>.register(kind: Kind, ids: Set<ClassId>) {
    for (id in ids) {
      putIfAbsent(id, kind)
    }
  }

  internal val allCustomAnnotations = options.allCustomClassIds
}
