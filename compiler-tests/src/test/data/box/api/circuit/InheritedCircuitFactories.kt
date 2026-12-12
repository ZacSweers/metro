// ENABLE_CIRCUIT

// FILE: Base.kt
package base

import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.presenter.Presenter as CircuitPresenter
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.runtime.ui.Ui as CircuitUi

object Detail : Screen {
  object State : CircuitUiState
}

interface BasePresenter : CircuitPresenter<Detail.State>
interface BaseUi : CircuitUi<Detail.State>

// FILE: Feature.kt
package feature

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import base.BasePresenter
import base.BaseUi
import base.Detail as DetailScreen
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.ui.Ui
import dev.zacsweers.metro.AppScope as FeatureScope

@Inject
@CircuitInject(DetailScreen::class, FeatureScope::class)
class DetailPresenter : BasePresenter {
  @Composable override fun present() = DetailScreen.State
}

@Inject
@CircuitInject(DetailScreen::class, FeatureScope::class)
class DetailUi : BaseUi {
  @Composable override fun Content(state: DetailScreen.State, modifier: Modifier) {}
}

@DependencyGraph(FeatureScope::class)
interface Graph {
  val presenters: Set<Presenter.Factory>
  val uis: Set<Ui.Factory>
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals(1, graph.presenters.size)
  assertEquals(1, graph.uis.size)
  return "OK"
}
