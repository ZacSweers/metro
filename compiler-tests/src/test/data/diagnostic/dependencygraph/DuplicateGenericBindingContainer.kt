// RENDER_DIAGNOSTICS_FULL_TEXT

package test

@BindingContainer
class Module<T : Any>(private val value: T) {
  @Provides fun provideValue(): T = value
}

@DependencyGraph
interface AppGraph {
  val text: String

  @DependencyGraph.Factory
  interface Factory {
    fun create(
      @Includes first: Module<String>,
      @Includes <!GRAPH_CREATORS_ERROR!>second<!>: Module<String>,
    ): AppGraph
  }
}
