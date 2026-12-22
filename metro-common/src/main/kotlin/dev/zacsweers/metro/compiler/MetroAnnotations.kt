// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.drewhamilton.poko.Poko
import dev.zacsweers.metro.compiler.MetroAnnotations.Kind
import java.util.EnumSet

/** The binding annotations found across all sites of a declaration. */
@Poko
public class MetroAnnotations<T>(
  public val isDependencyGraph: Boolean = false,
  public val isDependencyGraphFactory: Boolean = false,
  public val isInject: Boolean = false,
  public val isAssistedInject: Boolean = false,
  public val isProvides: Boolean = false,
  public val isBinds: Boolean = false,
  public val isBindsInstance: Boolean = false,
  public val isIntoSet: Boolean = false,
  public val isElementsIntoSet: Boolean = false,
  public val isIntoMap: Boolean = false,
  public val isAssistedFactory: Boolean = false,
  public val isComposable: Boolean = false,
  public val isBindsOptionalOf: Boolean = false,
  public val isOptionalBinding: Boolean = false,
  public val isGraphPrivate: Boolean = false,
  public val multibinds: T? = null,
  public val assisted: T? = null,
  public val scope: T? = null,
  public val qualifier: T? = null,
  public val mapKey: T? = null,
  public val lazyClassKey: T? = null,
  // Only present for diagnostic reporting
  @Poko.Skip public val scopes: Set<T> = emptySet(),
  @Poko.Skip public val qualifiers: Set<T> = emptySet(),
  @Poko.Skip public val mapKeys: Set<T> = emptySet(),
) {
  public val isMultibinds: Boolean
    get() = multibinds != null

  public val isAssisted: Boolean
    get() = assisted != null

  public val isScoped: Boolean
    get() = scope != null

  public val isQualified: Boolean
    get() = qualifier != null

  public val isLazyClassKey: Boolean
    get() = lazyClassKey != null

  public val isIntoMultibinding: Boolean
    get() = isIntoSet || isElementsIntoSet || isIntoMap || (mapKey != null)

  public fun copy(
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

  public enum class Kind {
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

  public companion object {
    public val ALL_KINDS: Set<Kind> =
      java.util.Collections.unmodifiableSet(EnumSet.allOf(Kind::class.java))

    private val NONE = MetroAnnotations<Any>()

    @Suppress("UNCHECKED_CAST")
    public fun <T> none(): MetroAnnotations<T> = NONE as MetroAnnotations<T>
  }
}

public fun kindSetOf(vararg kinds: Kind): Set<Kind> {
  return if (kinds.isEmpty()) {
    MetroAnnotations.ALL_KINDS
  } else if (kinds.size == 1) {
    EnumSet.of(kinds[0])
  } else {
    EnumSet.of(kinds[0], *kinds.copyOfRange(1, kinds.size))
  }
}
