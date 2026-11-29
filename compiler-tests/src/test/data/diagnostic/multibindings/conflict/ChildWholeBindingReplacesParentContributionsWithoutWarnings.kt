// RUN_PIPELINE_TILL: BACKEND

// A child's whole set replaces the parent's contributions without warnings in either graph.
@DependencyGraph
interface AppGraph {
  val strings: Set<String>

  @Provides @IntoSet fun provideParent(): String = "parent"

  fun child(): ChildGraph
}

@GraphExtension
interface ChildGraph {
  val strings: Set<String>

  @Provides fun provideStrings(): Set<String> = setOf("child")
}
