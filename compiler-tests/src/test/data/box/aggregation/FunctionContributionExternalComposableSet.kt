// METRO_JVM_ONLY
// ENABLE_CIRCUIT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// The graph uses the library's default prefix when it loads a composable callback into a set.

// MODULE: lib
// FILE: Content.kt
package lib

import androidx.compose.runtime.Composable

@ContributesIntoSet(AppScope::class)
fun labelContent(prefix: String = "Label"): @Composable (String) -> Unit = { println("$prefix: $it") }

// MODULE: main(lib)
// FILE: Main.kt
import androidx.compose.runtime.Composable

@DependencyGraph(AppScope::class)
interface Graph {
  val labels: Set<@Composable (String) -> Unit>
}

fun box(): String {
  assertEquals(1, createGraph<Graph>().labels.size)
  return "OK"
}
