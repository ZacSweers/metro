// ENABLE_CIRCUIT
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen

data object HomeScreen : Screen
data class State(val message: String) : CircuitUiState

typealias Route = HomeScreen
typealias Message = Lazy<String>

@CircuitInject(HomeScreen::class, AppScope::class)
class HomePresenter @Inject constructor(val route: Route, val message: Message) : Presenter<State> {
  @Composable override fun present(): State = State(message.value)
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val factories: Set<Presenter.Factory>

  @Provides fun message(): String = "OK"
}

fun box(): String {
  val factory = createGraph<AppGraph>().factories.single()
  val presenter = factory.create(HomeScreen, Navigator.NoOp, CircuitContext.EMPTY) as HomePresenter
  assertSame(HomeScreen, presenter.route)
  return presenter.message.value
}
