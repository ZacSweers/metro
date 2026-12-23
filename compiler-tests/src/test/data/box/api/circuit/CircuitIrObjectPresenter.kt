// ENABLE_CIRCUIT
// GENERATE_CONTRIBUTION_HINTS: false
// GENERATE_CLASSES_IN_IR: true
// MIN_COMPILER_VERSION: 2.4.20-dev-6138

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen

data object HomeScreen : Screen
data object State : CircuitUiState

@CircuitInject(HomeScreen::class, AppScope::class)
object HomePresenter : Presenter<State> {
  @Composable override fun present(): State = State
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val factories: Set<Presenter.Factory>
}

fun box(): String {
  val factory = createGraph<AppGraph>().factories.single()
  val presenter = factory.create(HomeScreen, Navigator.NoOp, CircuitContext.EMPTY)
  assertSame(HomePresenter, presenter)
  return "OK"
}
