// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

@BindingContainer
class Entries<T : Any>(private val value: T) {
  @Provides @IntoMap @StringKey("item") fun label(): String = value.toString()
}

@DependencyGraph
interface AppGraph {
  val <!DUPLICATE_MAP_KEY!>labels<!>: Map<String, String>

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes names: Entries<String>, @Includes numbers: Entries<Int>): AppGraph
  }
}
