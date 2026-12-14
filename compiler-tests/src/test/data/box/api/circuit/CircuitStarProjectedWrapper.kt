// ENABLE_CIRCUIT

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen

data object HomeScreen : Screen
data class State(val value: Any?) : CircuitUiState

@CircuitInject(HomeScreen::class, AppScope::class)
class HomePresenter @Inject constructor(val item: Lazy<*>) : Presenter<State> {
  @Composable override fun present(): State = State(item.value)
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val factories: Set<Presenter.Factory>

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes source: Source): AppGraph
  }
}

interface Source {
  val item: Lazy<*>
}

fun box(): String {
  val source = object : Source {
    override val item = lazy { "OK" }
  }
  val factory = createGraphFactory<AppGraph.Factory>().create(source).factories.single()
  val presenter = factory.create(HomeScreen, Navigator.NoOp, CircuitContext.EMPTY) as HomePresenter
  assertSame(source.item, presenter.item)
  return presenter.item.value as String
}
