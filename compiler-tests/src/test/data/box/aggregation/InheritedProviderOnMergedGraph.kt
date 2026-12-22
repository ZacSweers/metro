@MergeContributionsInIr
@DependencyGraph(AppScope::class)
interface AppGraph

@ContributesTo(AppScope::class)
interface Component : ParentBindings {
  val message: String
}

interface ParentBindings {
  @Provides fun provideMessage(): String = "OK"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertEquals("OK", (graph as Component).message)
  return "OK"
}
