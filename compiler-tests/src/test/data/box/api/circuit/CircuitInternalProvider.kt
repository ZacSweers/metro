// ENABLE_CIRCUIT

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import dev.zacsweers.metro.internal.Factory

data object HomeScreen : Screen
data class State(val value: String) : CircuitUiState

@CircuitInject(HomeScreen::class, AppScope::class)
class HomePresenter @Inject constructor(val message: Factory<String>) : Presenter<State> {
  @Composable override fun present(): State = State(message())
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val factories: Set<Presenter.Factory>

  @Provides fun message(): Factory<String> = Factory { "OK" }
}

fun box(): String {
  val factory = createGraph<AppGraph>().factories.single()
  val presenter = factory.create(HomeScreen, Navigator.NoOp, CircuitContext.EMPTY) as HomePresenter
  return presenter.message()
}
