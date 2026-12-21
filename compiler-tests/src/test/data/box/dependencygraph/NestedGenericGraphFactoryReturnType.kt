class Feature {
  class Value(val text: String)

  fun interface Creator {
    fun create(@Provides value: Value): Graph<Value>
  }

  @DependencyGraph
  interface Graph<T : Any> {
    val value: T

    @DependencyGraph.Factory
    fun interface Factory : Creator
  }
}

fun box(): String {
  val factory: Feature.Graph.Factory = Feature.Graph
  return factory.create(Feature.Value("OK")).value.text
}
