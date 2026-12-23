// ENABLE_CIRCUIT
// GENERATE_CONTRIBUTION_HINTS: false
// GENERATE_CLASSES_IN_IR: true
// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// RENDER_DIAGNOSTICS_FULL_TEXT

// FILE: Home.kt

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.subcircuit.SubCircuitInject
import com.slack.circuit.subcircuit.SubCircuitOuterEvent
import com.slack.circuit.subcircuit.SubScreen

data object HomeScreen : Screen
sealed interface HomeEvent : SubCircuitOuterEvent
data object HomeSubScreen : SubScreen<HomeEvent>

// All three functions generate HomeSubCircuitFactory.
@CircuitInject(HomeScreen::class, AppScope::class)
@Composable
fun <!CIRCUIT_INJECT_ERROR!>homeSubCircuit<!>(modifier: Modifier) = Unit

@CircuitInject(HomeScreen::class, AppScope::class)
@Composable
fun <!CIRCUIT_INJECT_ERROR!>HomeSubCircuit<!>(modifier: Modifier) = Unit

@SubCircuitInject(HomeSubScreen::class, AppScope::class)
@Composable
fun <!CIRCUIT_INJECT_ERROR!>Home<!>(modifier: Modifier) = Unit

// FILE: Other.kt

package other

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.screen.Screen

data object HomeScreen : Screen

@CircuitInject(HomeScreen::class, AppScope::class)
@Composable
fun HomeSubCircuit(modifier: Modifier) = Unit
