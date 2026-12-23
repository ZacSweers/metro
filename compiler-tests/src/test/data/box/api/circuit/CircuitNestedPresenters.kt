// ENABLE_CIRCUIT

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen

data object State : CircuitUiState

data object Home : Screen {
  @CircuitInject(Home::class, AppScope::class)
  object ScreenPresenter : Presenter<State> {
    @Composable override fun present(): State = State
  }
}

data class Details(val id: String) : Screen {
  @CircuitInject(Details::class, AppScope::class)
  class ScreenPresenter @Inject constructor(val screen: Details) : Presenter<State> {
    @Composable override fun present(): State = State
  }
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val factories: Set<Presenter.Factory>
}

fun box(): String {
  val factories = createGraph<AppGraph>().factories
  fun create(screen: Screen) =
    factories.mapNotNull { it.create(screen, Navigator.NoOp, CircuitContext.EMPTY) }.single()

  assertSame(Home.ScreenPresenter, create(Home))
  val details = Details("OK")
  val presenter = create(details) as Details.ScreenPresenter
  assertSame(details, presenter.screen)
  return presenter.screen.id
}
