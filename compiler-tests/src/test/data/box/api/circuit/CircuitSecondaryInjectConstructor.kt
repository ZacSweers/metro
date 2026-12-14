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

@Inject class Message {
  val value = "OK"
}

@CircuitInject(HomeScreen::class, AppScope::class)
class HomePresenter(val value: String = "Wrong constructor") : Presenter<State> {
  @Inject constructor(message: Message) : this(message.value)

  @Composable override fun present(): State = State(value)
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val factories: Set<Presenter.Factory>
}

fun box(): String {
  val factory = createGraph<AppGraph>().factories.single()
  val presenter = factory.create(HomeScreen, Navigator.NoOp, CircuitContext.EMPTY) as HomePresenter
  return presenter.value
}
