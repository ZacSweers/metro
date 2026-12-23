// METRO_JVM_ONLY
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

import java.lang.reflect.ParameterizedType

// Even a shard with a concrete binding takes a reference to the generic graph.
@DependencyGraph(AppScope::class)
interface Graph<T : CharSequence> {
  val size: Int

  @SingleIn(AppScope::class) @Provides fun values(): List<T> = emptyList()
  @SingleIn(AppScope::class) @Provides fun size(values: List<T>): Int = values.size
}

fun box(): String {
  val impl = createGraph<Graph<String>>().javaClass
  val graphParameter = impl.typeParameters.single()
  val shards = impl.declaredFields.filter { it.type.simpleName.startsWith("Shard") }
  assertEquals(2, shards.size)

  for (field in shards) {
    val shard = field.type
    val shardParameter = shard.typeParameters.single()
    assertEquals(graphParameter.bounds.single(), shardParameter.bounds.single())

    val fieldType = field.genericType as ParameterizedType
    assertEquals(graphParameter, fieldType.actualTypeArguments.single())

    val constructor = shard.declaredConstructors.single()
    val graphType = constructor.genericParameterTypes.single() as ParameterizedType
    assertEquals(shardParameter, graphType.actualTypeArguments.single())
  }

  return "OK"
}
