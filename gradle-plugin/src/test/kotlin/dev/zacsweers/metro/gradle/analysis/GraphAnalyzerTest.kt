// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.analysis

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

class GraphAnalyzerTest {
  @Test
  fun `an accessor root outside the eager graph has no paths`() {
    val metadata = graph(binding("test.Value"))
    val graph = BindingGraph.from(metadata)
    assertThat(graph.graph.nodes()).contains(metadata.graph)
    assertThat(graph.eagerGraph.nodes()).doesNotContain(metadata.graph)

    val result = GraphAnalyzer(graph).computePathsToRoot()

    assertThat(result).isEqualTo(PathsToRootResult("", emptyMap()))
  }

  @Test
  fun `a recorded graph instance has an eager path only to itself`() {
    val metadata =
      graph(
        binding("test.Value"),
        binding("test.AppGraph.Impl.ChildImpl", kind = "BoundInstance"),
      )
    val result = GraphAnalyzer(BindingGraph.from(metadata)).computePathsToRoot()

    assertThat(result.rootKey).isEqualTo(metadata.graph)
    assertThat(result.paths)
      .isEqualTo(
        mapOf(
          metadata.graph to listOf(metadata.graph),
          "test.Value" to emptyList(),
        ),
      )
  }

  @Test
  fun `an init callback parameter that depends on the graph is a root`() {
    val callback =
      LifecycleCallbackMetadata(
        phase = LifecyclePhase.INIT,
        declaration = "test.AppGraph.start",
        parameters =
          listOf(LifecycleParameterMetadata("starter", DependencyMetadata("test.Starter", false))),
      )
    val starter =
      binding("test.Starter")
        .copy(dependencies = listOf(DependencyMetadata("test.AppGraph", false)))
    val metadata =
      GraphMetadata(
        graph = "test.AppGraph",
        key = "test.AppGraph",
        scopes = emptyList(),
        aggregationScopes = emptyList(),
        roots = RootsMetadata(lifecycleCallbacks = listOf(callback)),
        bindings = listOf(binding("test.AppGraph", kind = "BoundInstance"), starter),
      )
    val graph = BindingGraph.from(metadata)
    val analyzer = GraphAnalyzer(graph)

    assertThat(graph.graph.hasEdgeConnecting("test.AppGraph", "test.Starter")).isTrue()
    assertThat(graph.eagerGraph.hasEdgeConnecting("test.AppGraph", "test.Starter")).isFalse()
    assertThat(analyzer.findLongestPaths().longestPaths)
      .isEqualTo(listOf(listOf("test.Starter", "test.AppGraph")))
    assertThat(
        analyzer.computeDominators().dominators.single { it.key == "test.Starter" }.dominatedKeys,
      )
      .isEqualTo(listOf("test.AppGraph"))
    assertThat(analyzer.computePathsToRoot().paths)
      .isEqualTo(mapOf("test.AppGraph" to listOf("test.AppGraph"), "test.Starter" to emptyList()))
  }

  @Test
  fun `a binding that defers itself keeps its edge in the full graph`() {
    val self =
      binding("test.S")
        .copy(dependencies = listOf(DependencyMetadata("test.S", false, wrapperType = "Provider")))
    val graph = BindingGraph.from(graph(self))
    val fan =
      GraphAnalyzer(graph).computeFanAnalysis(topN = 1).bindings.single { it.key == "test.S" }

    assertThat(graph.graph.hasEdgeConnecting("test.S", "test.S")).isTrue()
    assertThat(graph.eagerGraph.hasEdgeConnecting("test.S", "test.S")).isFalse()
    assertThat(fan.fanIn).isEqualTo(1)
    assertThat(fan.fanOut).isEqualTo(1)
    assertThat(GraphAnalyzer(graph).computeBetweennessCentrality().centralityScores.map { it.key })
      .isEqualTo(listOf("test.S"))
  }

  @Test
  fun `a dependency on an implicitly deferrable binding is not eager`() {
    // The compiler breaks this cycle at the edge into the implicitly deferrable binding.
    val deferrable =
      binding("test.Deferrable")
        .copy(
          dependencies = listOf(DependencyMetadata("test.Consumer", false)),
          isImplicitlyDeferrable = true,
        )
    val consumer =
      binding("test.Consumer")
        .copy(dependencies = listOf(DependencyMetadata("test.Deferrable", false)))
    val graph = BindingGraph.from(graph(deferrable, consumer))
    val analyzer = GraphAnalyzer(graph)

    assertThat(graph.graph.hasEdgeConnecting("test.Consumer", "test.Deferrable")).isTrue()
    assertThat(graph.eagerGraph.hasEdgeConnecting("test.Consumer", "test.Deferrable")).isFalse()
    assertThat(graph.eagerGraph.hasEdgeConnecting("test.Deferrable", "test.Consumer")).isTrue()
    assertThat(analyzer.findLongestPaths().longestPaths)
      .isEqualTo(listOf(listOf("test.Deferrable", "test.Consumer")))
    assertThat(
        analyzer
          .computeDominators()
          .dominators
          .single { it.key == "test.Deferrable" }
          .dominatedKeys,
      )
      .isEqualTo(listOf("test.Consumer"))
  }

  private fun graph(vararg bindings: BindingMetadata): GraphMetadata =
    GraphMetadata(
      graph = "test.AppGraph.Impl.ChildImpl",
      key = "test.AppGraph.Impl.ChildImpl",
      graphType = "test.ChildGraph",
      parentGraph = "test.AppGraph",
      scopes = emptyList(),
      aggregationScopes = emptyList(),
      roots = RootsMetadata(accessors = listOf(AccessorMetadata("test.Value", name = "value"))),
      bindings = bindings.toList(),
    )

  private fun binding(key: String, kind: String = "ConstructorInjected"): BindingMetadata =
    BindingMetadata(
      key = key,
      bindingKind = kind,
      isScoped = false,
      nameHint = key.substringAfterLast('.'),
      dependencies = emptyList(),
    )
}
