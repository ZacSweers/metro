// ENABLE_CIRCUIT

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen

data object HomeScreen : Screen
data class State(val message: String) : CircuitUiState

@CircuitInject(HomeScreen::class, AppScope::class)
@Composable
fun HomePresenter(route: HomeScreen, screen: String): State = State("$route: $screen")

@DependencyGraph(AppScope::class)
abstract class AppGraph {
  abstract val factories: Set<Presenter.Factory>

  var creations = 0

  @Provides fun message(): String {
    creations++
    return "OK"
  }
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val factory = graph.factories.single()
  assertNotNull(factory.create(HomeScreen, Navigator.NoOp, CircuitContext.EMPTY))
  assertEquals(1, graph.creations)
  return "OK"
}
