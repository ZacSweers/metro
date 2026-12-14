// ENABLE_SUSPEND_PROVIDERS

private var starts = 0

@GraphExtension
interface Child : CloseableGraph {
  val name: String

  @OnGraphInit suspend fun start() {
    starts++
  }
}

@DependencyGraph
interface Parent : CloseableGraph {
  suspend fun createChild(@Provides name: String): Child
}

fun box(): String {
  val parent = createGraph<Parent>()
  val child = runBlocking { parent.createChild("OK") }
  // A suspend creator must finish suspend init callbacks before it returns the graph.
  check(starts == 1)
  parent.close()
  return child.name
}
