// FILE: Values.kt
package values

typealias Value = String

// FILE: Graph.kt
package test

import values.Value as FactoryValue

@DependencyGraph
interface Graph<T : CharSequence> {
  val value: T

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides value: FactoryValue): Graph<FactoryValue>
  }
}

fun box(): String {
  val factory: Graph.Factory = Graph
  return factory.create("OK").value
}
