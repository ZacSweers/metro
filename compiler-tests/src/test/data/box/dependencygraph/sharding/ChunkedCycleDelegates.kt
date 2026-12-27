// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 1
// STATEMENTS_PER_INIT_FUN: 1

@SingleIn(AppScope::class) @Inject class Seed

// Both self-cycles need delegates. Their shared cycle keeps them in one shard after Seed.
@SingleIn(AppScope::class)
@Inject
class First(val self: Provider<First>, val second: SuspendProvider<Second>, val seed: Seed)

class Second(val self: SuspendProvider<Second>, val first: Provider<First>, val seed: Seed)

@DependencyGraph(AppScope::class)
interface TestGraph {
  val first: First
  val seed: Seed

  @Provides
  @SingleIn(AppScope::class)
  suspend fun second(self: SuspendProvider<Second>, first: Provider<First>, seed: Seed): Second =
    Second(self, first, seed)
}

fun box(): String = runBlocking {
  val graph = createGraph<TestGraph>()
  val first = graph.first
  val second = first.second()

  assertSame(first, first.self())
  assertSame(second, second.self())
  assertSame(first, second.first())
  assertSame(graph.seed, first.seed)
  assertSame(graph.seed, second.seed)
  "OK"
}
