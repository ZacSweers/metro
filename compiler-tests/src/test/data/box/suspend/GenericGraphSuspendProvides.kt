// ENABLE_SUSPEND_PROVIDERS

class Input<T>
class Output<T>(val input: Input<T>)

@DependencyGraph
interface Graph<T> {
  val output: SuspendProvider<Output<T>>

  @Provides suspend fun input(): Input<T> = Input()
  @Provides fun output(input: Input<T>): Output<T> = Output(input)
}

fun box(): String = runBlocking {
  val output = createGraph<Graph<String>>().output
  assertNotSame(output().input, output().input)
  "OK"
}
