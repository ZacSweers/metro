// METRO_JVM_ONLY
// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

import java.lang.reflect.ParameterizedType

@Inject class Consumer(val names: Set<String>)

@DependencyGraph
interface AppGraph {
  val consumer: Provider<Consumer>

  @Provides @IntoSet fun first(): String = "first"
  @Provides @IntoSet fun second(): String = "second"
  @Provides @IntoSet fun third(): String = "third"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertEquals(setOf("first", "second", "third"), graph.consumer().names)

  val helpers = graph.javaClass.declaredClasses.flatMap { it.declaredMethods.toList() }
    .filter { it.name.startsWith("addMultibindingChunk") }
    .filter { it.parameterTypes.first().simpleName == "SwitchingProvider" }
  assertTrue(helpers.isNotEmpty())

  for (helper in helpers) {
    assertEquals(1, helper.typeParameters.size)
    val owner = helper.genericParameterTypes.first() as ParameterizedType
    assertEquals(helper.typeParameters.single(), owner.actualTypeArguments.single())
  }

  return "OK"
}
