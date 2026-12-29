// RUN_PIPELINE_TILL: BACKEND
// PARENT_BINDING_OVERRIDE_SEVERITY: ERROR

@SingleIn(AppScope::class) @AssistedInject class Clock

@GraphExtension
interface Child {
  @Provides fun clock(): Clock = Clock()
}

@DependencyGraph(AppScope::class)
interface Parent {
  val child: Child
}
