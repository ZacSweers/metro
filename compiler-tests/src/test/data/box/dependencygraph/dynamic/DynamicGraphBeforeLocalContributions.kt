// GENERATE_CONTRIBUTION_HINTS: false

// FILE: ACalls.kt
@DependencyGraph(AppScope::class)
interface AppGraph {
  val message: String

  @Provides fun count(): Int = 1
}

@BindingContainer
object OverrideCount {
  @Provides fun count(): Int = 2
}

fun box(): String {
  val graph = createDynamicGraph<AppGraph>(OverrideCount)
  assertEquals("count = 2", graph.message)
  assertEquals("count = 1", createGraph<AppGraph>().message)
  return "OK"
}

// FILE: ZBindings.kt
@ContributesTo(AppScope::class)
@BindingContainer(includes = [Messages::class])
interface Bindings

@BindingContainer
object Messages {
  @Provides fun message(count: Int): String = "count = $count"
}
