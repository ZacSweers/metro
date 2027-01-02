// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// MIN_COMPILER_VERSION: 2.3

// Metro hides the wrappers for both composable and ordinary functions from Objective-C.

// FILE: Composable.kt
package androidx.compose.runtime

annotation class Composable

annotation class Stable

annotation class NonRestartableComposable

// FILE: main.kt
import androidx.compose.runtime.Composable

@Composable
@Inject
fun ComposableApp(message: String) {
}

@Inject
fun NonComposableApp(message: String) {
}
