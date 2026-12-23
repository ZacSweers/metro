// MODULE: lib
@ContributesTo(AppScope::class)
interface EntryPoint {
  class MetroContributionNotes

  fun message(): String = "OK"
}

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface AppGraph

fun box(): String = createGraph<AppGraph>().message()
