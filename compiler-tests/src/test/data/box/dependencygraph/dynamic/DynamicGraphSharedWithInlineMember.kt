@DependencyGraph interface AppGraph

@BindingContainer object Bindings

object Calls {
  fun graph() = createDynamicGraph<AppGraph>(Bindings)

  inline fun <T> read(block: (AppGraph) -> T): T =
    block(createDynamicGraph<AppGraph>(Bindings))
}

fun box(): String {
  // Ordinary callers in this file can use the constructor exported for read().
  val graph = createDynamicGraph<AppGraph>(Bindings)
  Calls.read {
    assertEquals(graph::class, it::class)
    assertEquals(Calls.graph()::class, it::class)
  }
  return "OK"
}
