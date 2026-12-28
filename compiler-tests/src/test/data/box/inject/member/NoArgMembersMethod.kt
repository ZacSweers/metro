// MODULE: lib
// FILE: Team.kt

class Team {
  var calls = 0

  @Inject
  fun members() {
    calls++
  }
}

// MODULE: main(lib)
// FILE: Graph.kt

@DependencyGraph
interface Graph {
  fun inject(team: Team)
  val injector: MembersInjector<Team>
}

fun box(): String {
  val graph = createGraph<Graph>()
  val team = Team()
  // The graph resolves the helper from the library's metadata.
  graph.inject(team)
  assertEquals(1, team.calls)
  graph.injector.injectMembers(team)
  assertEquals(2, team.calls)
  return "OK"
}
