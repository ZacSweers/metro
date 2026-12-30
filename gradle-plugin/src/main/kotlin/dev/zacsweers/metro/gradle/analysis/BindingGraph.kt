// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.analysis

import com.google.common.graph.Graph
import com.google.common.graph.GraphBuilder
import com.google.common.graph.ImmutableGraph
import dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi

/**
 * A dependency graph built from a compiler report for graph analysis. Nodes are encoded binding
 * keys.
 */
@ExperimentalMetroGradleApi
public class BindingGraph
private constructor(
  private val bindings: Map<String, BindingMetadata>,
  /** The full dependency graph with all edges. */
  public val graph: Graph<String>,
  /**
   * The "eager" dependency graph containing only non-deferrable edges. Useful for cycle detection
   * and critical path analysis where deferred dependencies (Provider, Lazy) don't contribute.
   */
  public val eagerGraph: Graph<String>,
  /** The graph's name in the compiler report. */
  public val graphName: String,
  /** Key of the graph's own binding. */
  public val graphKey: String,
  /** Scope keys declared by this graph. */
  public val scopes: List<String>,
) {
  /** All binding keys in this graph. */
  public val keys: Set<String>
    get() = graph.nodes()

  /** Number of bindings in this graph. */
  public val size: Int
    get() = graph.nodes().size

  /** The root node key (the main dependency graph node). */
  public val graphRoot: String?
    get() = if (graphKey in graph.nodes()) graphKey else null

  /** Get binding metadata by key, or null if not found. */
  public fun getBinding(key: String): BindingMetadata? = bindings[key]

  /** The compiler's rendering of [key], for display. */
  public fun renderedKeyOf(key: String): String = bindings[key]?.renderedKey ?: key

  /** Get all bindings in this graph. */
  public fun getAllBindings(): Collection<BindingMetadata> = bindings.values

  /** Get fan-out (number of dependencies) for a binding. */
  internal fun fanOut(key: String): Int = if (key in graph.nodes()) graph.outDegree(key) else 0

  /**
   * Find root bindings (entry points) - bindings with no dependents. These are typically graph
   * accessors or exposed bindings.
   */
  public fun findRoots(): Set<String> = graph.nodes().filter { graph.inDegree(it) == 0 }.toSet()

  /**
   * Find leaf bindings - bindings with no dependencies. These are typically bound instances, object
   * classes, or external dependencies.
   */
  public fun findLeaves(): Set<String> = graph.nodes().filter { graph.outDegree(it) == 0 }.toSet()

  /** Creates graphs from compiler metadata. */
  public companion object {
    /** Build a [BindingGraph] from [GraphMetadata]. */
    public fun from(metadata: GraphMetadata): BindingGraph {
      val bindings = metadata.bindings.associateBy { it.key }
      val bindingKeys = bindings.keys

      // Build both full and eager graphs. A binding can depend on itself through a deferred
      // request, like `Provider<Self>`, so only the full graph takes a self-loop.
      val fullGraphBuilder = GraphBuilder.directed().allowsSelfLoops(true).build<String>()
      val eagerGraphBuilder = GraphBuilder.directed().allowsSelfLoops(false).build<String>()

      // Add all nodes first
      for (key in bindingKeys) {
        fullGraphBuilder.addNode(key)
        eagerGraphBuilder.addNode(key)
      }

      for (edge in metadata.analysisEdges()) {
        fullGraphBuilder.putEdge(edge.source, edge.target)
        if (edge.eager) {
          eagerGraphBuilder.putEdge(edge.source, edge.target)
        }
      }

      return BindingGraph(
        bindings = bindings,
        graph = ImmutableGraph.copyOf(fullGraphBuilder),
        eagerGraph = ImmutableGraph.copyOf(eagerGraphBuilder),
        graphName = metadata.graph,
        graphKey = metadata.key,
        scopes = metadata.scopes,
      )
    }
  }
}
