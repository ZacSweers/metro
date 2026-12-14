// MULTIBINDING_CHUNK_SIZE: 2

var reads = 0

fun read(value: String?): String? {
  reads++
  return value
}

interface Entries {
  @Provides @IntoMap @IntKey(1) fun first(): String? = read("one")
  @Provides @IntoMap @IntKey(2) fun second(): String? = read("two")
  @Provides @IntoMap @IntKey(3) fun third(): String? = read(null)
}

// Requesting a provider for the same map would route both reads through the factory.
@DependencyGraph
interface DirectGraph : Entries {
  val lazies: Map<Int, Lazy<String?>>
}

@DependencyGraph
interface AppGraph : Entries {
  val providers: Map<Int, () -> String?>
  val lazyProviders: Map<Int, () -> Lazy<String?>>
  val providerMap: () -> Map<Int, () -> String?>
  val lazyMap: () -> Map<Int, Lazy<String?>>
  val lazyProviderMap: () -> Map<Int, () -> Lazy<String?>>
}

fun box(): String {
  reads = 0
  val graph = createGraph<AppGraph>()
  val expected = mapOf(1 to "one", 2 to "two", 3 to null)
  val providers = graph.providers
  val lazies = createGraph<DirectGraph>().lazies
  val lazyProviders = graph.lazyProviders
  val deferred = lazyProviders.mapValues { it.value() }
  assertEquals(0, reads)

  assertSame(providers, graph.providerMap())
  assertSame(lazyProviders, graph.lazyProviderMap())
  assertNotSame(deferred.getValue(3), lazyProviders.getValue(3)())
  assertEquals(expected, providers.mapValues { it.value() })
  assertEquals(3, reads)

  for (entries in listOf(lazies, graph.lazyMap(), deferred)) {
    assertTrue(entries.values.none { it.isInitialized() })
    assertEquals(expected, entries.mapValues { (_, lazy) -> lazy.value })
  }

  return "OK"
}
