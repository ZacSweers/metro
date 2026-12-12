// ENABLE_CIRCUIT
// WITH_DAGGER
// https://github.com/ZacSweers/metro/issues/3265

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitContext
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import dagger.Lazy
import javax.inject.Inject
import javax.inject.Provider

class Dep @Inject constructor()

data object HomeScreen : Screen
data object OtherScreen : Screen
data class State(val dep: Dep) : CircuitUiState

@CircuitInject(HomeScreen::class, AppScope::class)
class HomePresenter @Inject constructor(
  val lazy: Lazy<Dep>,
  val provider: Provider<Dep>,
) : Presenter<State> {
  @Composable override fun present(): State = State(lazy.get())
}

@CircuitInject(OtherScreen::class, AppScope::class)
@Composable
fun OtherPresenter(lazy: Lazy<Dep>): State = State(lazy.get())

@DependencyGraph(AppScope::class)
interface AppGraph {
  val factories: Set<Presenter.Factory>
}

fun box(): String {
  val factories = createGraph<AppGraph>().factories
  fun create(screen: Screen) =
    factories.firstNotNullOf { it.create(screen, Navigator.NoOp, CircuitContext.EMPTY) }

  val presenter = create(HomeScreen) as HomePresenter
  assertSame(presenter.lazy.get(), presenter.lazy.get())
  assertNotSame(presenter.provider.get(), presenter.provider.get())
  create(OtherScreen)

  return "OK"
}
