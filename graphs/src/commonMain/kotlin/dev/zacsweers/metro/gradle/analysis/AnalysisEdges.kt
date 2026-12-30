// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.analysis

import dev.zacsweers.metro.graph.ExperimentalMetroGraphApi

/** An edge in the recorded graph used for analysis. */
@ExperimentalMetroGraphApi
public data class AnalysisEdge(val source: String, val target: String, val eager: Boolean)

/**
 * Resolves recorded dependencies and root edges for graph analysis.
 *
 * Accessors and lifecycle callback parameters are roots. The compiler doesn't treat a root as a
 * dependency of the graph instance, so a root edge is never eager.
 */
@ExperimentalMetroGraphApi
public fun GraphMetadata.analysisEdges(): List<AnalysisEdge> = buildList {
  val bindingKeys = bindings.mapTo(mutableSetOf()) { it.key }
  for (binding in bindings) {
    for (dependency in binding.dependencies) {
      if (dependency.key in bindingKeys) {
        add(AnalysisEdge(binding.key, dependency.key, !dependency.isDeferrable))
      }
    }
  }
  for (callback in roots?.lifecycleCallbacks.orEmpty()) {
    for (parameter in callback.parameters) {
      val request = parameter.request
      if (request.key in bindingKeys) {
        add(AnalysisEdge(key, request.key, eager = false))
      }
    }
  }
  for (accessor in roots?.accessors.orEmpty()) {
    if (accessor.key in bindingKeys) {
      add(AnalysisEdge(key, accessor.key, eager = false))
    }
  }
}
