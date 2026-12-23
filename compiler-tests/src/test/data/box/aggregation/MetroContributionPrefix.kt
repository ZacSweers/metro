@ContributesTo(AppScope::class)
interface EntryPoint {
  class MetroContributionNotes

  fun message(): String = "OK"
}

@DependencyGraph(AppScope::class)
interface AppGraph

fun box(): String = createGraph<AppGraph>().message()
