// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

import kotlin.reflect.KClass

@DependencyGraph
interface AppGraph {
  val <!DUPLICATE_MAP_KEY!>map<!>: Map<KClass<*>, String>

  @Provides fun strings(): List<String> = listOf("a")
  @Provides fun ints(): List<Int> = listOf(1)

  @Provides @IntoMap @ClassKey fun first(values: List<String>): String = values.single()
  @Provides @IntoMap @ClassKey fun second(values: List<Int>): String = values.single().toString()
}
