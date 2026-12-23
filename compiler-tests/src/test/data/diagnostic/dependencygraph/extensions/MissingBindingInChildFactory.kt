// RUN_PIPELINE_TILL: FIR2IR

interface Missing

@DependencyGraph
interface Parent {
  val label: String
  val child: Child.Factory

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides label: String): Parent
  }
}

@GraphExtension
interface Child {
  val <!MISSING_BINDING!>missing<!>: Missing

  @GraphExtension.Factory
  fun interface Factory {
    fun create(): Child
  }
}
