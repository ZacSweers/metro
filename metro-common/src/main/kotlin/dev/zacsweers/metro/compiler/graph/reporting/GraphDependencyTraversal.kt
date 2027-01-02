// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.reporting

import dev.zacsweers.metro.gradle.analysis.BindingMetadata
import dev.zacsweers.metro.gradle.analysis.RootsMetadata

/** Walk the target first so a shared key keeps its most direct request. */
internal class GraphDependencyTraversal(
  private val target: ReportContext,
  private val collector: DependencyAccessors,
) {
  private val visited = mutableSetOf<Pair<ReportContext, String>>()

  fun collect() {
    for (graph in target.subtree()) {
      val roots = graph.report.roots ?: continue
      for (key in roots.requestedKeys()) {
        graph.visit(key, isDescendant = graph !== target)
      }
    }
  }

  /** Keep the original request's location when a delegate leads back up to the target. */
  private fun ReportContext.visit(key: String, isDescendant: Boolean) {
    if (!visited.add(this to key)) {
      return
    }

    // Unused defaults and absent optionals have no entry.
    val binding = bindings[key] ?: return
    val instance = ancestorInstance(binding)
    if (instance != null) {
      val note =
        "`$userName` injects the `${instance.userName}` graph itself. Consider " +
          "injecting the bindings it uses."
      collector.emit(target, binding, listOf(instance.userName), scope = null, isDescendant, note)
      return
    }

    val owner = binding.inheritedOwner
    if (owner != null) {
      val parent = target.ancestor(owner)
      if (parent != null) {
        // Delegates resolve entirely in the parent. Copied providers may use local inputs.
        if (binding.graphDependency != null) {
          collector.emit(target, binding, listOf(owner), parent.bindings[key]?.scope, isDescendant)
        } else {
          val note = conflictNote(binding, owner)
          collector.emit(target, binding, listOf(owner), binding.scope, isDescendant, note)
        }
        return
      }

      val local = ancestor(owner)
      if (local == null && owner !in names) {
        collector.notes +=
          "${report.graph} names $owner as the owner of ${binding.renderedKey}, but " +
            "no ancestor report matches that name. The binding is treated as the extension's own."
      } else if (binding.graphDependency != null) {
        local?.visit(key, isDescendant)
        return
      }
    }

    // The standalone graph keeps its own instance, factory inputs and included dependencies.
    if (binding.graphDependency != null || binding.bindingKind == "BoundInstance") {
      return
    }

    val sources = binding.multibinding?.sources
    if (sources == null) {
      binding.dependencyKeys().forEach { visit(it, isDescendant) }
    } else {
      visitMultibinding(binding, sources, isDescendant)
    }
  }

  /** Including a whole collection alongside local contributions is a MultibindingConflict. */
  private fun ReportContext.visitMultibinding(
    binding: BindingMetadata,
    sources: List<String>,
    isDescendant: Boolean,
  ) {
    val local = mutableListOf<String>()
    val inherited = mutableListOf<Pair<BindingMetadata, String>>()

    for (key in sources) {
      val source = bindings[key] ?: continue
      val owner = source.inheritedOwner
      if (owner != null && target.ancestor(owner) != null) {
        inherited += source to owner
      } else {
        local += key
      }
    }

    val owners = inherited.map { it.second }.distinct()
    if (owners.isNotEmpty() && local.isEmpty()) {
      val note = inherited.firstNotNullOfOrNull { [source, owner] ->
        conflictNote(source, owner, contribution = true)
      }
      collector.emit(target, binding, owners, scope = null, isDescendant, note)
      return
    }

    if (owners.isNotEmpty()) {
      val names = owners.sorted().joinToString { "`$it`" }
      collector.exclude(
        binding.key,
        "Both $names and `$userName` contribute to `${binding.renderedKey}`. A graph " +
          "can't include the whole collection and also contribute to it, so move the " +
          "contributions from $names into the standalone graph.",
      )
    }

    local.forEach { visit(it, isDescendant) }
  }

  private fun BindingMetadata.isFromParent(): Boolean =
    inheritedOwner?.let(target::ancestor) != null

  /** Synthetic aliases can expose an ancestor graph through one of its supertypes. */
  private fun ReportContext.ancestorInstance(binding: BindingMetadata): ReportContext? {
    var current = binding
    if (current.aliasTarget != null) {
      val seen = mutableSetOf<String>()
      while (current.isSynthetic && seen.add(current.key)) {
        current = bindings[current.aliasTarget] ?: break
      }
    }

    if (current.bindingKind != "BoundInstance") {
      return null
    }

    return target.ancestors.firstOrNull { it.report.key == current.key }
  }

  /** An inherited provider runs in the parent after conversion, so its inputs must work there. */
  private fun ReportContext.conflictNote(
    binding: BindingMetadata,
    owner: String,
    contribution: Boolean = false,
  ): String? {
    val conflict = firstLocalInput(binding) ?: return null
    val subject =
      if (contribution) {
        "The contribution `${binding.declaration ?: binding.nameHint}`"
      } else {
        "This provider"
      }
    val move =
      if (contribution) {
        "the contribution"
      } else {
        "this provider"
      }

    return "$subject depends on `${conflict.renderedKey}`, which `$userName` provides " +
      "itself. `$owner` must provide it too, or move $move into the standalone graph."
  }

  /** Follow inputs the parent can recreate until one requires the extension. */
  private fun ReportContext.firstLocalInput(binding: BindingMetadata): BindingMetadata? {
    val seen = mutableSetOf<String>()
    val pending = ArrayDeque(binding.dependencyKeys())
    while (pending.isNotEmpty()) {
      val key = pending.removeFirst()
      if (!seen.add(key)) {
        continue
      }

      val input = bindings[key] ?: continue
      if (ancestorInstance(input) != null || input.bindingKind == "Absent") {
        continue
      }

      if (input.graphDependency != null && input.isFromParent()) {
        continue
      }

      if (!canRecreate(input)) {
        return input
      }

      pending.addAll(input.dependencyKeys())
    }

    return null
  }

  private fun ReportContext.canRecreate(binding: BindingMetadata): Boolean {
    if (binding.inheritedOwner != null) {
      return binding.isFromParent()
    }

    return when (binding.bindingKind) {
      "ConstructorInjected",
      "ObjectClass" -> !binding.isScoped
      "Alias" -> binding.isSynthetic
      "AssistedFactory",
      "MembersInjected",
      "CustomWrapper" -> true
      "Multibinding" -> {
        // An inherited empty @Multibinds already reported its owner in inheritedFrom.
        val sources = binding.multibinding?.sources.orEmpty()
        sources.isNotEmpty() && sources.all { bindings[it]?.isFromParent() == true }
      }
      else -> false
    }
  }
}

private fun RootsMetadata.requestedKeys(): List<String> = buildList {
  // Inherited multibinding requests belong to an ancestor's accessors.
  accessors.filterNot { it.isInherited }.mapTo(this) { it.key }
  injectors.mapTo(this) { it.key }
  implicitAssistedFactories.forEach { factory -> factory.dependencies.mapTo(this) { it.key } }
  lifecycleCallbacks.forEach { callback -> callback.parameters.mapTo(this) { it.request.key } }
}

/** Assisted factories list their target's dependencies separately. */
private fun BindingMetadata.dependencyKeys(): List<String> = buildList {
  dependencies.mapTo(this) { it.key }
  assistedTarget?.dependencies?.mapTo(this) { it.key }
  aliasTarget?.takeUnless { it in this }?.let { add(it) }
}

/** Copied bindings name their source directly. Delegates record it on the graph dependency. */
private val BindingMetadata.inheritedOwner: String?
  get() {
    inheritedFrom?.let {
      return it
    }
    val delegate = graphDependency?.takeIf { it.fromParent } ?: return null
    return delegate.ownerGraph ?: delegate.ownerKey
  }
