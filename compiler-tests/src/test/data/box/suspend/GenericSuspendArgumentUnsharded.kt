// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// ENABLE_GRAPH_SHARDING: false

class Input<T>
class ResultBox<T>(val input: Input<T>)

@DependencyGraph(AppScope::class)
interface Generic<T> {
  val result: SuspendProvider<ResultBox<T>>
  val input: Input<T>

  @Provides @SingleIn(AppScope::class)
  fun input(): Input<T> = Input()

  @Provides @SingleIn(AppScope::class)
  suspend fun result(value: Input<T>): ResultBox<T> = ResultBox(value)
}

fun box(): String = runBlocking {
  val graph = createGraph<Generic<String>>()
  assertSame(graph.input, graph.result().input)
  "OK"
}
