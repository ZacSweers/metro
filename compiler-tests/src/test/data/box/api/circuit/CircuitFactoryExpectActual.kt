// ENABLE_CIRCUIT
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// LANGUAGE: +MultiPlatformProjects
// MIN_COMPILER_VERSION: 2.3.20

// MODULE: common
// FILE: Home.kt

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.screen.Screen

data object Home : Screen

@CircuitInject(Home::class, AppScope::class)
@Composable
expect fun HomeUi(modifier: Modifier)

// MODULE: platform()()(common)
// FILE: Home.platform.kt

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.ui.Ui

@CircuitInject(Home::class, AppScope::class)
@Composable
actual fun HomeUi(modifier: Modifier) = Unit

@DependencyGraph(AppScope::class)
interface AppGraph {
  val factories: Set<Ui.Factory>
}

fun box(): String {
  assertEquals(1, createGraph<AppGraph>().factories.size)
  return "OK"
}
