// RUN_PIPELINE_TILL: BACKEND
// PARENT_BINDING_OVERRIDE_SEVERITY: ERROR

@SingleIn(AppScope::class) @Inject class Box<T>(val value: T)

@DependencyGraph(AppScope::class)
interface ParentGraph {
  val childGraphFactory: ChildGraph.Factory
}

@GraphExtension
interface ChildGraph {
  val box: Box<*>

  @GraphExtension.Factory
  interface Factory {
    fun create(@Provides box: Box<*>): ChildGraph
  }
}
