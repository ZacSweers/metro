// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.benchmark.startup

import dev.zacsweers.metro.benchmark.app.component.MapGraph
import dev.zacsweers.metro.benchmark.app.component.ProviderGraph
import dev.zacsweers.metro.benchmark.app.component.ScalarGraph
import dev.zacsweers.metro.benchmark.app.component.StartupNode
import dev.zacsweers.metro.benchmark.app.component.createExtensionParent
import dev.zacsweers.metro.benchmark.app.component.createMapGraph
import dev.zacsweers.metro.benchmark.app.component.createProviderGraph
import dev.zacsweers.metro.benchmark.app.component.createScalarGraph
import dev.zacsweers.metro.benchmark.app.component.providerEntries
import java.util.concurrent.TimeUnit
import org.openjdk.jmh.annotations.Benchmark
import org.openjdk.jmh.annotations.BenchmarkMode
import org.openjdk.jmh.annotations.Fork
import org.openjdk.jmh.annotations.Level
import org.openjdk.jmh.annotations.Measurement
import org.openjdk.jmh.annotations.Mode
import org.openjdk.jmh.annotations.OutputTimeUnit
import org.openjdk.jmh.annotations.Scope
import org.openjdk.jmh.annotations.Setup
import org.openjdk.jmh.annotations.State
import org.openjdk.jmh.annotations.Warmup
import org.openjdk.jmh.infra.Blackhole

/** Keep the direct tree independent of provider storage, map entries and extension factories. */
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 4, time = 1)
@Measurement(iterations = 10, time = 1)
@Fork(2)
open class ScalarStartupBenchmark {
  /** Warmup runs the same single shots on fresh graphs so the JVM sees the full workload. */
  @State(Scope.Thread)
  open class FreshGraph {
    lateinit var graph: ScalarGraph

    @Setup(Level.Iteration)
    fun prepare() {
      graph = createScalarGraph()
    }
  }

  @State(Scope.Thread)
  open class WarmGraph {
    val graph = createScalarGraph()

    @Setup
    fun prepare(blackhole: Blackhole) {
      blackhole.consume(graph.root)
    }
  }

  @State(Scope.Thread)
  open class FreshProviderGraph {
    lateinit var graph: ProviderGraph

    @Setup(Level.Iteration)
    fun prepare() {
      graph = createProviderGraph()
    }
  }

  /** Acquire the provider before timing its first invocation. */
  @State(Scope.Thread)
  open class FreshProvider {
    lateinit var provider: () -> StartupNode

    @Setup(Level.Iteration)
    fun prepare() {
      provider = createProviderGraph().root
    }
  }

  /** Only the provider escapes setup. It owns any graph references it needs. */
  @State(Scope.Thread)
  open class EscapedProvider {
    val provider: () -> StartupNode = createProviderGraph().root
  }

  @State(Scope.Thread)
  open class FreshMapGraph {
    lateinit var graph: MapGraph

    @Setup(Level.Iteration)
    fun prepare() {
      graph = createMapGraph()
    }
  }

  /** Extract both providers in setup so invocation excludes map reads and iteration. */
  @State(Scope.Thread)
  open class WarmMap {
    val graph = createMapGraph()
    private val entries = providerEntries(graph)
    val left = checkNotNull(entries["left"])
    val right = checkNotNull(entries["right"])
  }

  @State(Scope.Thread)
  open class Parent {
    val graph = createExtensionParent()
  }

  @Benchmark @BenchmarkMode(Mode.AverageTime) fun graphCreation(): ScalarGraph = createScalarGraph()

  @Benchmark
  @Warmup(iterations = 10_000)
  fun firstScalarResolution(state: FreshGraph): StartupNode = state.graph.root

  @Benchmark
  @BenchmarkMode(Mode.AverageTime)
  fun warmScalarResolution(state: WarmGraph): StartupNode = state.graph.root

  /** Each process creates the graph and resolves its first root exactly once. */
  @Benchmark
  @Warmup(iterations = 0)
  @Measurement(iterations = 1)
  @Fork(10)
  fun processFirstScalarResolution(): StartupNode = createScalarGraph().root

  @Benchmark
  @BenchmarkMode(Mode.AverageTime)
  fun providerGraphCreation(): ProviderGraph = createProviderGraph()

  @Benchmark
  @Warmup(iterations = 10_000)
  fun firstProviderAcquisition(state: FreshProviderGraph) = state.graph.root

  @Benchmark
  @Warmup(iterations = 10_000)
  fun firstProviderInvocation(state: FreshProvider): StartupNode = state.provider()

  @Benchmark
  @BenchmarkMode(Mode.AverageTime)
  fun escapedProviderInvocation(state: EscapedProvider): StartupNode = state.provider()

  @Benchmark
  @BenchmarkMode(Mode.AverageTime)
  fun extensionCreation(state: Parent) = state.graph.createChild()

  @Benchmark
  @Warmup(iterations = 10_000)
  fun firstProviderMapRead(state: FreshMapGraph) = providerEntries(state.graph)

  @Benchmark
  @BenchmarkMode(Mode.AverageTime)
  fun repeatedProviderMapRead(state: WarmMap) = providerEntries(state.graph)

  @Benchmark
  @BenchmarkMode(Mode.AverageTime)
  fun mapProviderInvocation(state: WarmMap, blackhole: Blackhole) {
    blackhole.consume(state.left())
    blackhole.consume(state.right())
  }
}
