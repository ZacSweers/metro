// RUN_PIPELINE_TILL: BACKEND

@BindingContainer
interface Names {
  @Multibinds fun names(): Set<String>
}

@DependencyGraph(bindingContainers = [Names::class])
interface AppGraph {
  @Provides @IntoSet fun name(): String = "unused"

  val count: Int
  @Provides fun count(): Int = 1
}
