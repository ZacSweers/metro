// ENABLE_CIRCUIT
// GENERATE_CLASSES_IN_IR: false
// MIN_COMPILER_VERSION: 2.4

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen

object Detail : Screen
object State : CircuitUiState

@Inject
@CircuitInject(Detail::class, AppScope::class)
class DetailPresenter : Presenter<State> {
  @Composable override fun present() = State
}
