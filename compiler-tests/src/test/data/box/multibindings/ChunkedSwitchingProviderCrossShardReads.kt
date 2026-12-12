// MULTIBINDING_CHUNK_SIZE: 2
// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1

@Inject class First
@Inject class Third
@SingleIn(AppScope::class) @Inject class Shared
@Inject class Consumer(val entries: Map<Int, Any>)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val shared: Shared
  val consumer: () -> Consumer

  @Binds @IntoMap @IntKey(1) fun first(first: First): Any

  // Only the helper for this entry reads the graph field of the switching provider's shard.
  @Binds @IntoMap @IntKey(2) fun second(shared: Shared): Any

  @Binds @IntoMap @IntKey(3) fun third(third: Third): Any
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val entries = graph.consumer().entries
  assertSame(graph.shared, entries.getValue(2))
  assertIs<First>(entries.getValue(1))
  assertIs<Third>(entries.getValue(3))
  return "OK"
}
