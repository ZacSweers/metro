// ENABLE_SUSPEND_PROVIDERS

// MODULE: lib
@BindingContainer
object Bindings {
  fun message(): String = "wrong overload"

  @Provides suspend fun message(value: Int): String = "message $value"
}

// MODULE: main(lib)
@DependencyGraph(bindingContainers = [Bindings::class])
interface Graph {
  val message: SuspendProvider<String>

  @Provides fun value(): Int = 2
}

fun box(): String = runBlocking {
  assertEquals("message 2", createGraph<Graph>().message())
  "OK"
}
