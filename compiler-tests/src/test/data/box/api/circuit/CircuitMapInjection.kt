// ENABLE_CIRCUIT

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen

data object HomeScreen : Screen
data class State(val value: String) : CircuitUiState

@CircuitInject(HomeScreen::class, AppScope::class)
class HomePresenter @Inject constructor(val values: Map<String, String>) : Presenter<State> {
  @Composable override fun present(): State = State(values.getValue("key"))
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val factories: Set<Presenter.Factory>

  @Provides fun values(): Map<String, String> = mapOf("key" to "OK")
}

fun box(): String {
  val factory = createGraph<AppGraph>().factories.single()
  val presenter = factory.create(HomeScreen, Navigator.NoOp, CircuitContext.EMPTY) as HomePresenter
  return presenter.values.getValue("key")
}
