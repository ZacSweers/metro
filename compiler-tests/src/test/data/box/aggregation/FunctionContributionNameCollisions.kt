// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// Metro keeps both map keys with the same hash and both sets with different type arguments.

interface Sender

@ContributesIntoMap(AppScope::class, binding<@StringKey("Aa") Sender>())
@ContributesIntoMap(AppScope::class, binding<@StringKey("BB") Sender>())
fun sendText(): Sender = object : Sender {}

interface GenericSender<T>

@ContributesIntoSet(AppScope::class, binding<GenericSender<String>>())
@ContributesIntoSet(AppScope::class, binding<GenericSender<*>>())
fun sendGeneric(): GenericSender<String> = object : GenericSender<String> {}

@DependencyGraph(AppScope::class)
interface Graph {
  val exact: Set<GenericSender<String>>
  val projected: Set<GenericSender<*>>
  val senders: Map<String, Sender>
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals(setOf("Aa", "BB"), graph.senders.keys)
  assertEquals(1, graph.exact.size)
  assertEquals(1, graph.projected.size)
  return "OK"
}
