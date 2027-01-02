// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.reporting

import dev.zacsweers.metro.gradle.analysis.GraphMetadata
import dev.zacsweers.metro.graph.ExperimentalMetroGraphApi

/**
 * Picks the bindings a graph extension takes from its ancestor graphs, so a tool can generate a
 * `Dependencies` interface for turning the extension into a standalone `@DependencyGraph`.
 *
 * [graphs] are all graph reports of one compilation. Ancestors are found by following
 * [GraphMetadata.parentGraph], and descendants by the reverse.
 *
 * Walks start at the extension's roots and at the roots of every descendant extension. A walk only
 * follows reachable bindings. It emits a key when an ancestor above the target owns the binding.
 * That's a `GraphDependency` from a parent or a provider inherited from an ancestor. It keeps
 * walking through bindings the target or a descendant owns.
 *
 * Dependency checks for inherited providers follow these rules. A dependency is fine when an
 * ancestor owns it, when it's an ancestor graph instance (the provider's receiver), or when it's an
 * unscoped constructor-injected class whose own dependencies are fine. Ancestors build those
 * classes the same way. Any other binding that the target or a descendant owns resolves on the
 * parent side once the parent exposes the provider, so the accessor gets a note about it.
 */
@ExperimentalMetroGraphApi
public class GraphDependenciesResolver(graphs: List<GraphMetadata>) {
  private val reportsByExtension = mutableMapOf<GraphExtensionType, MutableList<ReportContext>>()

  /** Every extension type with at least one report, sorted by FQ name. */
  public val extensionTypes: List<GraphExtensionType>

  init {
    val contexts =
      graphs
        .sortedBy { it.graph }
        .associate { report ->
          require(report.graphType == null || report.extensionClassId != null) {
            "Missing extension class ID for ${report.graph}. Recompile with --rerun and reports enabled."
          }
          report.graph to ReportContext(report)
        }

    for (context in contexts.values) {
      val type = context.extensionType ?: continue
      val parentName =
        requireNotNull(context.report.parentGraph) { "Missing parent graph for $type." }
      val parent =
        requireNotNull(contexts[parentName]) {
          "Missing parent graph report for $parentName, required by $type. Recompile with --rerun and reports enabled."
        }

      reportsByExtension.getOrPut(type) { mutableListOf() } += context
      context.parent = parent
      parent.children += context
    }

    extensionTypes = reportsByExtension.keys.sorted()
  }

  /**
   * An exact FQ name takes precedence. Otherwise return every matching dotted suffix, so callers
   * can accept a unique simple or nested name and list the alternatives for ambiguous names.
   */
  public fun matchingExtensions(name: String): List<GraphExtensionType> {
    val query = name.trim()
    val exact = extensionTypes.singleOrNull { it.fqName == query }
    if (exact != null) {
      return listOf(exact)
    }
    return extensionTypes.filter { it.fqName.endsWith(".$query") }
  }

  /** Builds the interface spec for [target]. [target] must be one of [extensionTypes]. */
  public fun resolve(target: GraphExtensionType): GraphDependenciesSpec {
    val targetReports = reportsByExtension[target]
    requireNotNull(targetReports) { "No graph report for extension ${target.fqName}." }

    val parents = targetReports.mapNotNull { it.parent }.distinct().sortedBy { it.report.graph }
    val parentSpecs =
      parents
        .distinctBy { it.userName }
        .map { ParentGraphSpec(it.userName, it.report.aggregationScopes) }
        .sortedBy { it.graph }

    val collector = DependencyAccessors(target, parents, targetReports.ownerOrder())
    if (parentSpecs.size > 1) {
      val names = parentSpecs.joinToString { it.graph }
      collector.notes +=
        "${target.fqName} has ${parentSpecs.size} parent graphs ($names). Each parent must implement " +
          "the interface."
    }

    for (report in targetReports) {
      GraphDependencyTraversal(report, collector).collect()
    }

    // Naming accessors can add notes about collisions and unsupported qualifier targets.
    val accessors = collector.build()
    return GraphDependenciesSpec(
      extension = target,
      sourceFile = targetReports.firstNotNullOfOrNull { it.report.sourceFile },
      parents = parentSpecs,
      accessors = accessors,
      notes = collector.notes.toList(),
      typeParameters = targetReports.first().typeParameters,
    )
  }
}
