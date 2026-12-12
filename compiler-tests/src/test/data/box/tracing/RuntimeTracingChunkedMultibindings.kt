// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_RUNTIME_TRACING
// IGNORE_BACKEND: JS_IR

import androidx.tracing.Tracer
import dev.zacsweers.metro.trace.internal.testMetroTrace

@DependencyGraph
interface AppGraph {
  val strings: Set<String>
  val intsByName: Map<String, Int>

  @Provides @IntoSet fun first(): String = "first"
  @Provides @IntoSet fun second(): String = "second"
  @Provides @IntoSet fun third(): String = "third"

  @Provides @IntoMap @StringKey("one") fun one(): Int = 1
  @Provides @IntoMap @StringKey("two") fun two(): Int = 2
  @Provides @IntoMap @StringKey("three") fun three(): Int = 3

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Provides tracer: Tracer): AppGraph
  }
}

fun box(): String {
  testMetroTrace {
    fun assertMultibinding(accessor: String, type: String, element: String) {
      assertInstant(
        name = "AppGraph.$accessor",
        graph = "AppGraph",
        path = "AppGraph",
        callable = accessor,
        type = type,
        kind = "Accessor",
      )
      assertTrace(name = type, graph = "AppGraph", path = "AppGraph", type = type, kind = "Multibinding")
      repeat(3) {
        assertTrace(name = element, graph = "AppGraph", path = "AppGraph", type = element, kind = "Provided")
      }
    }

    val graph = createGraphFactory<AppGraph.Factory>().create(tracer)
    assertEquals(setOf("first", "second", "third"), graph.strings)
    assertMultibinding("strings", "Set<String>", "String")

    assertEquals(mapOf("one" to 1, "two" to 2, "three" to 3), graph.intsByName)
    assertMultibinding("intsByName", "Map<String, Int>", "Int")
  }
  return "OK"
}
