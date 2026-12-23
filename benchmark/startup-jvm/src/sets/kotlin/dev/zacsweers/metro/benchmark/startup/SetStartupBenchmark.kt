// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.benchmark.startup

import dev.zacsweers.metro.benchmark.app.component.AppComponent
import dev.zacsweers.metro.benchmark.app.component.createStartupGraph
import dev.zacsweers.metro.benchmark.app.component.resolveStartupInitializers
import dev.zacsweers.metro.benchmark.app.component.resolveStartupPlugins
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

/** Measures creation and set access on the same generated component as the combined benchmark. */
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 4, time = 1)
@Measurement(iterations = 10, time = 1)
@Fork(2)
open class SetStartupBenchmark {
  /** Single-shot mode consumes one untouched component per worker per iteration. */
  @State(Scope.Thread)
  open class FreshGraph {
    lateinit var graph: AppComponent

    @Setup(Level.Iteration)
    fun prepare() {
      graph = createStartupGraph(null)
    }
  }

  /** Reuse one component after resolving both sets once. */
  @State(Scope.Thread)
  open class WarmGraph {
    lateinit var graph: AppComponent

    @Setup
    fun prepare(blackhole: Blackhole) {
      graph = createStartupGraph(null)
      blackhole.consume(resolveStartupPlugins(graph))
      blackhole.consume(resolveStartupInitializers(graph))
    }
  }

  @Benchmark
  @BenchmarkMode(Mode.AverageTime)
  fun graphCreation(): AppComponent = createStartupGraph(null)

  @Benchmark
  @Warmup(iterations = 10_000)
  fun firstSetResolution(state: FreshGraph, blackhole: Blackhole) {
    blackhole.consume(resolveStartupPlugins(state.graph))
    blackhole.consume(resolveStartupInitializers(state.graph))
  }

  @Benchmark
  @BenchmarkMode(Mode.AverageTime)
  fun warmSetResolution(state: WarmGraph, blackhole: Blackhole) {
    blackhole.consume(resolveStartupPlugins(state.graph))
    blackhole.consume(resolveStartupInitializers(state.graph))
  }

  /** Each fork runs one sample with no component work in setup. */
  @Benchmark
  @Warmup(iterations = 0)
  @Measurement(iterations = 1)
  @Fork(10)
  fun processFirstSetResolution(blackhole: Blackhole) {
    val graph = createStartupGraph(null)
    blackhole.consume(resolveStartupPlugins(graph))
    blackhole.consume(resolveStartupInitializers(graph))
  }
}
