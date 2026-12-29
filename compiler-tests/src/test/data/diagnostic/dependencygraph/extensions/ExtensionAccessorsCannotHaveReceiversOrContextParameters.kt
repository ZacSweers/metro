// RENDER_DIAGNOSTICS_FULL_TEXT
// LANGUAGE: +ContextParameters

@GraphExtension
interface LoggedInGraph {
  val int: Int
}

@DependencyGraph
interface AppGraph {
  @Provides fun provideInt(): Int = 3

  // Legal
  fun loggedInGraphFactory(): LoggedInGraph

  // Illegal
  fun <!DEPENDENCY_GRAPH_ERROR!>String<!>.loggedInGraphFactory(): LoggedInGraph

  context(<!DEPENDENCY_GRAPH_ERROR!>int<!>: Int)
  fun contextLoggedInGraphFactory(): LoggedInGraph
}
