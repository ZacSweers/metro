// METRO_JVM_ONLY
// ENABLE_SWITCHING_PROVIDERS: false
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

interface Api

@Inject @SingleIn(AppScope::class) class Client : Api
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Loop(val self: Provider<Loop>)

@DependencyGraph(AppScope::class)
interface Graph {
  val client: Client
  val provider: Provider<Client>
  val lazy: Lazy<Client>
  val service: Service
  val api: Provider<Api>
  val loop: Loop

  @Binds val Client.bindApi: Api
}

// FILE: Test.kt

/** Access through a provider or an alias must observe the same graph-owned cache. */
fun box(): String {
  val graph = createGraph<Graph>()
  assertSame(graph.client, graph.provider())
  assertSame(graph.client, graph.lazy.value)
  assertSame(graph.client, graph.service.client)
  assertSame(graph.client, graph.api())
  assertSame(graph.loop, graph.loop.self())
  assertNotSame(graph.client, createGraph<Graph>().client)
  return "OK"
}

// The cycle still stores a delegate. Only direct constructor factories get concrete fields.
// @Graph$Impl.class:
// 2 final Ldev/zacsweers/metro/internal/DoubleCheck;
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/DoubleCheck\.invoke
// 1 NEW dev/zacsweers/metro/internal/DelegateFactory
