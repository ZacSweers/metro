// ENABLE_SUSPEND_PROVIDERS

class Input<T>
@Inject class Output<T>(val input: Input<T>)

@DependencyGraph(AppScope::class)
interface Graph<T> {
  val input: SuspendProvider<Input<T>>
  val output: SuspendProvider<Output<T>>

  @SingleIn(AppScope::class) @Provides suspend fun provideInput(): Input<T> = Input()
}

fun box(): String = runBlocking {
  val graph = createGraph<Graph<String>>()
  val first = graph.output()
  val second = graph.output()
  assertNotSame(first, second)
  assertSame(first.input, second.input)
  assertSame(graph.input(), first.input)
  "OK"
}
