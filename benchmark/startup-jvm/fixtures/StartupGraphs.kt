// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.benchmark.app.component

import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provider
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.StringKey
import dev.zacsweers.metro.createGraph

/** Keep contributions to the application scope out of the scalar workloads. */
abstract class StartupScope private constructor()

/** Retain both children so the harness can inspect every node after R8. */
open class StartupNode(val left: StartupNode? = null, val right: StartupNode? = null)

// Separate roots let the compiler choose storage independently for each access pattern.
@DependencyGraph(StartupScope::class)
interface ScalarGraph : LaterEntries {
  val root: Node1
}

@DependencyGraph(StartupScope::class)
interface ProviderGraph : LaterEntries {
  val root: () -> Node1
}

/** Reads return new maps. Only invoking an entry provider should construct its subtree. */
@DependencyGraph(StartupScope::class)
interface MapGraph {
  val entries: Map<String, Provider<StartupNode>>

  @Provides @IntoMap @StringKey("left") fun left(node: Node2): StartupNode = node

  @Provides @IntoMap @StringKey("right") fun right(node: Node3): StartupNode = node
}

/** The extension has the same root. Creating the extension leaves the root untouched. */
@GraphExtension
interface ChildGraph {
  val root: Node1

  @GraphExtension.Factory
  interface Factory {
    fun createChild(): ChildGraph
  }
}

@DependencyGraph(StartupScope::class)
interface ExtensionParent : ChildGraph.Factory

// JMH calls these functions from outside the optimized JAR.
fun createScalarGraph(): ScalarGraph = createGraph<ScalarGraph>()

fun createProviderGraph(): ProviderGraph = createGraph<ProviderGraph>()

fun createMapGraph(): MapGraph = createGraph<MapGraph>()

fun createExtensionParent(): ExtensionParent = createGraph<ExtensionParent>()

/** Keep the direct Provider map in the graph. A function-valued binding would cache the map. */
fun providerEntries(graph: MapGraph): Map<String, () -> StartupNode> = graph.entries
