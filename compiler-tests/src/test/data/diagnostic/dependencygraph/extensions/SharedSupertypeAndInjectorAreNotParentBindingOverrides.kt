// RUN_PIPELINE_TILL: BACKEND
// PARENT_BINDING_OVERRIDE_SEVERITY: ERROR

// The child implements the same supertype and declares the same injector as its parent. Neither is
// an explicit binding, so neither is an override.

interface BaseGraph

class Target {
  @Inject lateinit var string: String
}

@DependencyGraph
interface ParentGraph : BaseGraph {
  fun inject(target: Target)

  @Provides fun provideString(): String = "parent"

  val childGraph: ChildGraph
}

@GraphExtension
interface ChildGraph : BaseGraph {
  fun inject(target: Target)
}
