// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// Generated providers let the app use internal library functions through public types.

// MODULE: lib
@ContributesIntoSet(AppScope::class)
internal fun greeting(): String = "hello"

interface Screen { val title: String }
internal object Home : Screen { override val title = "OK" }

@ContributesIntoMap(AppScope::class, binding = binding<Screen>())
@StringKey("home")
internal fun homeScreen(): Home = Home

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface Graph {
  val greetings: Set<String>
  val screens: Map<String, Screen>
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals(setOf("hello"), graph.greetings)
  return graph.screens.getValue("home").title
}
