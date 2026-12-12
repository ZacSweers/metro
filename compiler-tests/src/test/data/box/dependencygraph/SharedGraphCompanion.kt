// MIN_COMPILER_VERSION: 2.5.20-dev-7971
// WITH_SAMPLE_EXTENSIONS
package test

@DependencyGraph
interface SharedGraph {
  val text: String

  @DependencyGraph.Factory
  fun interface Factory {
    fun build(@Provides text: String): SharedGraph
  }
}

object Marker : SharedGraph.Companion.Marker

fun box(): String {
  val factory: SharedGraph.Factory = SharedGraph.Companion
  assertEquals("factory", factory.build("factory").text)
  assertEquals("direct", SharedGraph.build("direct").text)
  val marker: SharedGraph.Companion.Marker = Marker
  assertEquals(Marker, marker)
  return "OK"
}
