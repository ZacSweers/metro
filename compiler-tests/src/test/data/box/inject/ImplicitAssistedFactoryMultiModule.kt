// Members and targets can come from other modules. An included graph's member isn't a binding.
// MODULE: lib
@Inject class ApiService

@AssistedInject
class LoginScreen(val api: ApiService, @Assisted val token: String)

@AssistedInject
class Clock(val api: ApiService)

interface LoginScreenProvider {
  fun createLoginScreen(token: String): LoginScreen
}

@ContributesTo(AppScope::class)
interface ClockProvider {
  val clock: Clock
}

@DependencyGraph
interface LibGraph {
  fun createLoginScreen(token: String): LoginScreen

  val clock: Clock
}

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface AppGraph : LoginScreenProvider {
  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes libGraph: LibGraph): AppGraph
  }
}

fun box(): String {
  val libGraph = createGraph<LibGraph>()
  assertEquals("lib", libGraph.createLoginScreen("lib").token)
  assertNotNull(libGraph.clock)

  val graph = createGraphFactory<AppGraph.Factory>().create(libGraph)
  assertEquals("main", graph.createLoginScreen("main").token)
  assertNotNull(graph.clock)
  return "OK"
}
