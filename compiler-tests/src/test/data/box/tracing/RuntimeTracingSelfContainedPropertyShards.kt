// ENABLE_RUNTIME_TRACING
// IGNORE_BACKEND: JS_IR
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

import androidx.tracing.Tracer
import dev.zacsweers.metro.trace.internal.testMetroTrace

@SingleIn(AppScope::class) @Inject class First
@SingleIn(AppScope::class) @Inject class Second

@DependencyGraph(AppScope::class)
interface AppGraph {
  val first: First
  val second: Second

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Provides tracer: Tracer): AppGraph
  }
}

fun box(): String {
  testMetroTrace {
    val graph = createGraphFactory<AppGraph.Factory>().create(tracer)
    fun assertAccessorTrace(accessor: String, type: String) {
      assertInstant(
        name = "AppGraph.$accessor",
        graph = "AppGraph",
        path = "AppGraph",
        callable = accessor,
        type = type,
        kind = "Accessor",
      )
    }

    val first = graph.first
    assertAccessorTrace("first", "First")
    assertTrace(name = "First", graph = "AppGraph", path = "AppGraph", type = "First", kind = "ConstructorInjected")
    assertSame(first, graph.first)
    assertAccessorTrace("first", "First")

    val second = graph.second
    assertAccessorTrace("second", "Second")
    assertTrace(name = "Second", graph = "AppGraph", path = "AppGraph", type = "Second", kind = "ConstructorInjected")
    assertSame(second, graph.second)
    assertAccessorTrace("second", "Second")
  }
  return "OK"
}
