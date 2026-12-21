// ENABLE_CIRCUIT
// GENERATE_CONTRIBUTION_HINTS: false
// GENERATE_CLASSES_IN_IR: true
// MIN_COMPILER_VERSION: 2.4.20-dev-6138

// Disabling contribution hints makes Circuit generate the whole factory in IR.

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
class HomePresenter private constructor(val message: String) : Presenter<State> {
  @Inject constructor(prefixes: Map<String, String>, suffix: Lazy<String>) :
    this(prefixes.getValue("home") + suffix.value)

  @Composable override fun present(): State = State(message)
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val factories: Set<Presenter.Factory>

  @Provides fun prefixes(): Map<String, String> = mapOf("home" to "O")
  @Provides fun suffix(): String = "K"
}

fun box(): String {
  val factory = createGraph<AppGraph>().factories.single()
  val presenter = factory.create(HomeScreen, Navigator.NoOp, CircuitContext.EMPTY) as HomePresenter
  return presenter.message
}
