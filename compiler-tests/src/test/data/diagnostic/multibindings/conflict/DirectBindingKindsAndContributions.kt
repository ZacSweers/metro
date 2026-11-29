// RUN_PIPELINE_TILL: FIR2IR

// Each kind of whole-collection binding conflicts with contributions to the same key.

@Inject class Strings : Set<String> by setOf("whole")

@DependencyGraph
interface <!MULTIBINDING_CONFLICT!>BindsGraph<!> {
  val strings: Set<String>

  @Binds fun bindStrings(strings: Strings): Set<String>

  @Provides @IntoSet fun provideString(): String = "a"
}

@DependencyGraph
interface <!MULTIBINDING_CONFLICT!>BoundInstanceGraph<!> {
  val strings: Set<String>

  @Provides @IntoSet fun provideString(): String = "a"

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides strings: Set<String>): BoundInstanceGraph
  }
}

interface Dependencies {
  val strings: Set<String>
}

@DependencyGraph
interface <!MULTIBINDING_CONFLICT!>IncludesGraph<!> {
  val strings: Set<String>

  @Provides @IntoSet fun provideString(): String = "a"

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes dependencies: Dependencies): IncludesGraph
  }
}

// The included graph builds its set from its own contributions. To the including graph, that's an
// accessor that returns the whole set.
@DependencyGraph
interface IncludedGraph {
  val strings: Set<String>

  @Provides @IntoSet fun provideIncluded(): String = "included"
}

@DependencyGraph
interface <!MULTIBINDING_CONFLICT!>IncludedGraphGraph<!> {
  val strings: Set<String>

  @Provides @IntoSet fun provideString(): String = "a"

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes included: IncludedGraph): IncludedGraphGraph
  }
}
