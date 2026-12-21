// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.drewhamilton.poko.Poko
import dev.zacsweers.metro.compiler.MetroAnnotations.Kind
import java.util.EnumSet

@Poko
internal class MetroAnnotations<T>(
  val isDependencyGraph: Boolean = false,
  val isDependencyGraphFactory: Boolean = false,
  val isInject: Boolean = false,
  val isAssistedInject: Boolean = false,
  val isProvides: Boolean = false,
  val isBinds: Boolean = false,
  val isBindsInstance: Boolean = false,
  val isIntoSet: Boolean = false,
  val isElementsIntoSet: Boolean = false,
  val isIntoMap: Boolean = false,
  val isAssistedFactory: Boolean = false,
  val isComposable: Boolean = false,
  val isBindsOptionalOf: Boolean = false,
  val isOptionalBinding: Boolean = false,
  val isGraphPrivate: Boolean = false,
  val multibinds: T? = null,
  val assisted: T? = null,
  val scope: T? = null,
  val qualifier: T? = null,
  val mapKey: T? = null,
  val lazyClassKey: T? = null,
  // Only present for diagnostic reporting
  @Poko.Skip val scopes: Set<T> = emptySet(),
  @Poko.Skip val qualifiers: Set<T> = emptySet(),
  @Poko.Skip val mapKeys: Set<T> = emptySet(),
) {
  val isMultibinds: Boolean
    get() = multibinds != null

  val isAssisted
    get() = assisted != null

  val isScoped
    get() = scope != null

  val isQualified
    get() = qualifier != null

  val isLazyClassKey
    get() = lazyClassKey != null

  val isIntoMultibinding
    get() = isIntoSet || isElementsIntoSet || isIntoMap || (mapKey != null)

  fun copy(
    isDependencyGraph: Boolean = this.isDependencyGraph,
    isDependencyGraphFactory: Boolean = this.isDependencyGraphFactory,
    isInject: Boolean = this.isInject,
    isAssistedInject: Boolean = this.isAssistedInject,
    isProvides: Boolean = this.isProvides,
    isBinds: Boolean = this.isBinds,
    isBindsInstance: Boolean = this.isBindsInstance,
    isIntoSet: Boolean = this.isIntoSet,
    isElementsIntoSet: Boolean = this.isElementsIntoSet,
    isIntoMap: Boolean = this.isIntoMap,
    isAssistedFactory: Boolean = this.isAssistedFactory,
    isComposable: Boolean = this.isComposable,
    isBindsOptionalOf: Boolean = this.isBindsOptionalOf,
    isOptionalBinding: Boolean = this.isOptionalBinding,
    isGraphPrivate: Boolean = this.isGraphPrivate,
    multibinds: T? = this.multibinds,
    assisted: T? = this.assisted,
    scope: T? = this.scope,
    qualifier: T? = this.qualifier,
    mapKey: T? = this.mapKey,
    lazyClassKey: T? = this.lazyClassKey,
    scopes: Set<T> = this.scopes,
    qualifiers: Set<T> = this.qualifiers,
    mapKeys: Set<T> = this.mapKeys,
  ): MetroAnnotations<T> {
    return MetroAnnotations(
      isDependencyGraph = isDependencyGraph,
      isDependencyGraphFactory = isDependencyGraphFactory,
      isInject = isInject,
      isAssistedInject = isAssistedInject,
      isProvides = isProvides,
      isBinds = isBinds,
      isBindsInstance = isBindsInstance,
      isIntoSet = isIntoSet,
      isElementsIntoSet = isElementsIntoSet,
      isIntoMap = isIntoMap,
      isAssistedFactory = isAssistedFactory,
      isComposable = isComposable,
      isBindsOptionalOf = isBindsOptionalOf,
      isOptionalBinding = isOptionalBinding,
      isGraphPrivate = isGraphPrivate,
      multibinds = multibinds,
      assisted = assisted,
      scope = scope,
      qualifier = qualifier,
      mapKey = mapKey,
      lazyClassKey = lazyClassKey,
      scopes = scopes,
      qualifiers = qualifiers,
      mapKeys = mapKeys,
    )
  }

  enum class Kind {
    DependencyGraph,
    DependencyGraphFactory,
    Inject,
    AssistedInject,
    Provides,
    Binds,
    BindsInstance,
    IntoSet,
    ElementsIntoSet,
    IntoMap,
    AssistedFactory,
    Composable,
    Multibinds,
    Assisted,
    Scope,
    Qualifier,
    MapKey,
    LazyClassKey,
    BindsOptionalOf,
    OptionalBinding,
    GraphPrivate,
  }

  companion object {
    internal val ALL_KINDS = EnumSet.allOf(Kind::class.java)

    private val NONE = MetroAnnotations<Any>()

    @Suppress("UNCHECKED_CAST") fun <T> none(): MetroAnnotations<T> = NONE as MetroAnnotations<T>
  }
}

internal fun kindSetOf(vararg kinds: Kind): Set<Kind> {
  return if (kinds.isEmpty()) {
    MetroAnnotations.ALL_KINDS
  } else if (kinds.size == 1) {
    EnumSet.of(kinds[0])
  } else {
    EnumSet.of(kinds[0], *kinds.copyOfRange(1, kinds.size))
  }
}
