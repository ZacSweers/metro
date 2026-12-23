// MODULE: lib
@DependencyGraph
interface LibraryGraph {
  val prefix: String
  val suffixes: Set<Char>

  @Provides fun prefix(): String = "O"
  @Provides @IntoSet fun suffix(): Char = 'K'
}

// MODULE: main(lib)
@DependencyGraph
interface AppGraph {
  val prefix: String
  val suffixes: Set<Char>

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Includes library: LibraryGraph): AppGraph
  }
}

fun box(): String {
  val graph = createGraphFactory<AppGraph.Factory>().create(createGraph<LibraryGraph>())
  return graph.prefix + graph.suffixes.single()
}
