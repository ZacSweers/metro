// ENABLE_SUSPEND_PROVIDERS

@DependencyGraph
interface Graph {
  val service: SuspendProvider<CharSequence>

  @Provides suspend fun left(): Int = 3

  @Provides fun right(): Long = 12L

  @Provides
  fun service(left: Int, label: String = left.toString(), right: Long): CharSequence =
    "$label-$right"
}

fun box(): String = runBlocking {
  assertEquals("3-12", createGraph<Graph>().service().toString())
  "OK"
}
