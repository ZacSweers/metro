// GENERATE_CONTRIBUTION_HINTS: false

// FILE: ACalls.kt
@DependencyGraph(AppScope::class)
interface AppGraph {
  val message: String

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides count: Int): AppGraph
  }
}

@BindingContainer
object OverrideCount {
  @Provides fun count(): Int = 2
}

class Example {
  val factory = createDynamicGraphFactory<AppGraph.Factory>(OverrideCount)
}

fun box(): String {
  val graph = Example().factory.create(1)
  assertEquals("count = 2", graph.message)
  return "OK"
}

// FILE: ZBindings.kt
@ContributesTo(AppScope::class)
@BindingContainer
object Messages {
  @Provides fun message(count: Int): String = "count = $count"
}
