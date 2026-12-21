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

@Inject class MessageFactory {
  fun message(): String = "OK"
}

@CircuitInject(HomeScreen::class, AppScope::class)
class HomePresenter @Inject constructor(val factory: MessageFactory) : Presenter<State> {
  @Composable override fun present(): State = State(factory.message())
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val factories: Set<Presenter.Factory>
}

fun box(): String {
  val factory = createGraph<AppGraph>().factories.single()
  val presenter = factory.create(HomeScreen, Navigator.NoOp, CircuitContext.EMPTY) as HomePresenter
  return presenter.factory.message()
}
