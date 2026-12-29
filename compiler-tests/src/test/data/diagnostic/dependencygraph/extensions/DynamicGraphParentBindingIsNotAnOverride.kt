// RUN_PIPELINE_TILL: BACKEND
// PARENT_BINDING_OVERRIDE_SEVERITY: ERROR

// A dynamic graph's replacement binding isn't an inherited binding that the child overrides.

@DependencyGraph
interface ParentGraph {
  val childGraph: ChildGraph
}

@GraphExtension
interface ChildGraph {
  val string: String

  @Provides fun provideString(): String = "child"
}

@BindingContainer
object FakeBindings {
  @Provides fun provideString(): String = "dynamic"
}

fun createChild(): ChildGraph {
  return createDynamicGraph<ParentGraph>(FakeBindings).childGraph
}
