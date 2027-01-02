// METRO_JVM_ONLY
// ENABLE_CIRCUIT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// The graph must call the generated map provider with the signature Compose emits.

import androidx.compose.runtime.Composable

@ContributesIntoMap(AppScope::class)
@StringKey("home")
fun homeContent(): @Composable () -> Unit = { error("Content should only run in composition") }

@DependencyGraph(AppScope::class)
interface Graph {
  val screens: Map<String, @Composable () -> Unit>
}

fun box(): String {
  assertEquals("home", createGraph<Graph>().screens.keys.single())
  return "OK"
}
