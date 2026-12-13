// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_DAGGER_INTEROP

import dagger.Lazy
import javax.inject.Provider

@DependencyGraph
interface AppGraph {
  val providers: Map<Int, Provider<String>>
  val lazies: Map<Int, Lazy<String>>
  val lazyProviders: Map<Int, Provider<Lazy<String>>>
  val lazyMap: Provider<Map<Int, Lazy<String>>>

  @Provides @IntoMap @IntKey(1) fun first(): String = "one"
  @Provides @IntoMap @IntKey(2) fun second(): String = "two"
  @Provides @IntoMap @IntKey(3) fun third(): String = "three"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val expected = mapOf(1 to "one", 2 to "two", 3 to "three")
  assertEquals(expected, graph.providers.mapValues { it.value.get() })
  assertEquals(expected, graph.lazies.mapValues { it.value.get() })
  assertEquals(expected, graph.lazyProviders.mapValues { it.value.get().get() })
  assertEquals(expected, graph.lazyMap.get().mapValues { it.value.get() })
  return "OK"
}
