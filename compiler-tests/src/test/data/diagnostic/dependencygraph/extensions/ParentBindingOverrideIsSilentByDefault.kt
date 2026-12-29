// RUN_PIPELINE_TILL: BACKEND

// The default NONE severity reports nothing for overrides of inherited bindings.

@DependencyGraph
interface ParentGraph {
  val string: String

  @Provides fun provideString(): String = "parent"

  val childGraph: ChildGraph
}

@GraphExtension
interface ChildGraph {
  val string: String

  @Provides fun provideString(): String = "child"
}
