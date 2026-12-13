// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.reporting

import dev.zacsweers.metro.gradle.analysis.AccessorMetadata
import dev.zacsweers.metro.gradle.analysis.AssistedTargetMetadata
import dev.zacsweers.metro.gradle.analysis.BindingMetadata
import dev.zacsweers.metro.gradle.analysis.DependencyMetadata
import dev.zacsweers.metro.gradle.analysis.GraphDependencyMetadata
import dev.zacsweers.metro.gradle.analysis.GraphMetadata
import dev.zacsweers.metro.gradle.analysis.ImplicitAssistedFactoryMetadata
import dev.zacsweers.metro.gradle.analysis.InjectorMetadata
import dev.zacsweers.metro.gradle.analysis.LifecycleCallbackMetadata
import dev.zacsweers.metro.gradle.analysis.LifecycleParameterMetadata
import dev.zacsweers.metro.gradle.analysis.LifecyclePhase
import dev.zacsweers.metro.gradle.analysis.MultibindingMetadata
import dev.zacsweers.metro.gradle.analysis.RootsMetadata

/**
 * Builds a root graph report. Its report name is the dotted FQ name and its key is the ClassId
 * form, like the compiler writes them.
 */
internal fun rootGraph(
  name: String,
  packageName: String = "",
  block: ReportFixture.() -> Unit = {},
): GraphMetadata {
  val graph =
    if (packageName.isEmpty()) {
      name
    } else {
      "$packageName.$name"
    }
  val key =
    if (packageName.isEmpty()) {
      name
    } else {
      "${packageName.replace('.', '/')}/$name"
    }
  return ReportFixture(graph = graph, key = key, graphType = null, parentGraph = null)
    .apply(block)
    .build()
}

/**
 * Builds an extension report the way the compiler names it. [type] is the extension's ClassId. The
 * report name and key add `Impl.<Type>Impl` to the parent's.
 */
internal fun extensionGraph(
  type: String,
  parent: GraphMetadata,
  block: ReportFixture.() -> Unit = {},
): GraphMetadata {
  val simpleName = type.substringAfterLast('/').substringAfterLast('.')
  val implSuffix = ".Impl.${simpleName}Impl"
  return ReportFixture(
      graph = parent.graph + implSuffix,
      key = parent.key + implSuffix,
      graphType = type,
      parentGraph = parent.graph,
    )
    .apply(block)
    .build()
}

/** Mirrors the binding shapes the compiler reports. Dependencies are unwrapped keys. */
internal class ReportFixture(
  private val graph: String,
  private val key: String,
  private val graphType: String?,
  private val parentGraph: String?,
) {
  private val bindings = mutableListOf<BindingMetadata>()
  private val accessors = mutableListOf<AccessorMetadata>()
  private val injectors = mutableListOf<InjectorMetadata>()
  private val lifecycleCallbacks = mutableListOf<LifecycleCallbackMetadata>()
  private val assistedFactories = mutableListOf<ImplicitAssistedFactoryMetadata>()

  init {
    binding(binding(key, "BoundInstance", nameHint = "${key.substringAfterLast('.')}Provider"))
  }

  fun accessor(
    key: String,
    name: String? = null,
    isProperty: Boolean = true,
    wrapperType: String? = null,
    isInherited: Boolean = false,
    isSuspend: Boolean = false,
  ) {
    accessors +=
      AccessorMetadata(
        key = key,
        isDeferrable = wrapperType != null,
        wrapperType = wrapperType,
        name = name,
        isProperty = isProperty,
        isSuspend = isSuspend,
        isInherited = isInherited,
        declaringGraph =
          if (isInherited) {
            parentGraph
          } else {
            null
          },
      )
  }

  fun injector(key: String, name: String) {
    injectors += InjectorMetadata(key, name = name)
  }

  fun assistedFactory(target: String, dependency: String) {
    assistedFactories +=
      ImplicitAssistedFactoryMetadata(
        name = "create$target",
        target = target,
        dependencies = listOf(DependencyMetadata(dependency, false)),
      )
  }

  fun onClose(vararg keys: String) {
    lifecycleCallbacks +=
      LifecycleCallbackMetadata(
        phase = LifecyclePhase.CLOSE,
        declaration = "$graph.close",
        parameters = keys.map { LifecycleParameterMetadata(it, DependencyMetadata(it, false)) },
      )
  }

  fun injected(key: String, vararg dependencies: String, scope: String? = null) {
    binding(binding(key, "ConstructorInjected", dependencies.toList(), scope = scope))
  }

  fun provided(
    key: String,
    vararg dependencies: String,
    inheritedFrom: String? = null,
    scope: String? = null,
    qualifierParameters: List<String>? = null,
  ) {
    binding(
      binding(key, "Provided", dependencies.toList(), scope = scope)
        .copy(inheritedFrom = inheritedFrom, qualifierParameters = qualifierParameters),
    )
  }

  fun alias(
    key: String,
    target: String,
    inheritedFrom: String? = null,
    isSynthetic: Boolean = false,
  ) {
    binding(
      binding(key, "Alias", listOf(target))
        .copy(aliasTarget = target, inheritedFrom = inheritedFrom, isSynthetic = isSynthetic),
    )
  }

  /** A binding owned by [owner] and reached through its graph instance. */
  fun fromParent(key: String, owner: GraphMetadata, ownerGraph: String = owner.userName()) {
    binding(
      binding(key, "GraphDependency", listOf(owner.key))
        .copy(graphDependency = GraphDependencyMetadata(owner.key, ownerGraph, fromParent = true)),
    )
  }

  /** A binding from this graph's own `@Includes` dependency. */
  fun fromIncludes(key: String, includedKey: String) {
    binding(
      binding(key, "GraphDependency", listOf(includedKey))
        .copy(graphDependency = GraphDependencyMetadata(includedKey, includedKey)),
    )
  }

  /** An ancestor's graph instance, which extensions report with the `parent` name hint. */
  fun parentInstance(ancestor: GraphMetadata) {
    binding(binding(ancestor.key, "BoundInstance", nameHint = "parent"))
  }

  fun multibinding(key: String, vararg sources: String) {
    binding(
      binding(key, "Multibinding", sources.toList())
        .copy(
          multibinding =
            MultibindingMetadata("SET", allowEmpty = false, sources = sources.toList()),
        ),
    )
  }

  fun assistedFactory(key: String, target: String, vararg targetDependencies: String) {
    binding(
      binding(key, "AssistedFactory")
        .copy(
          assistedTarget =
            AssistedTargetMetadata(
              key = target,
              bindingKind = "ConstructorInjected",
              nameHint = target,
              dependencies = targetDependencies.map { DependencyMetadata(it, false) },
            ),
        ),
    )
  }

  fun binding(metadata: BindingMetadata) {
    bindings.removeAll { it.key == metadata.key }
    bindings += metadata
  }

  fun build(): GraphMetadata =
    GraphMetadata(
      graph = graph,
      key = key,
      scopes = emptyList(),
      aggregationScopes = emptyList(),
      roots =
        RootsMetadata(
          accessors.toList(),
          injectors.toList(),
          lifecycleCallbacks.toList(),
          assistedFactories.toList(),
        ),
      bindings = bindings.toList(),
      graphType = graphType,
      parentGraph = parentGraph,
    )

  private fun binding(
    key: String,
    kind: String,
    dependencies: List<String> = emptyList(),
    nameHint: String = key,
    scope: String? = null,
  ): BindingMetadata =
    BindingMetadata(
      key = key,
      bindingKind = kind,
      scope = scope,
      isScoped = scope != null,
      nameHint = nameHint,
      dependencies = dependencies.map { DependencyMetadata(it, hasDefault = false) },
    )
}

/** The dotted user-declared name that `ownerGraph` and `inheritedFrom` use for this graph. */
internal fun GraphMetadata.userName(): String {
  val type = graphType ?: return graph
  return type.replace('/', '.')
}
