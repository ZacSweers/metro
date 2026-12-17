// METRO_JVM_ONLY
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// GENERATE_CLASSES_IN_IR: false
// CHECK_BYTECODE_TEXT

// FILE: Composable.kt
package androidx.compose.runtime

@Target(AnnotationTarget.FUNCTION, AnnotationTarget.TYPE)
annotation class Composable

@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class Stable

@Target(AnnotationTarget.FUNCTION)
annotation class NonRestartableComposable

// FILE: Main.kt
import androidx.compose.runtime.Composable

@Inject
@Composable
fun Render(): String = "OK"

@DependencyGraph
interface RenderGraph {
  val render: Render
}

fun box(): String = createGraph<RenderGraph>().render.invoke()

// @Render.class:
// 1 @Landroidx/compose/runtime/NonRestartableComposable;
// 1 @Landroidx/compose/runtime/Stable;
