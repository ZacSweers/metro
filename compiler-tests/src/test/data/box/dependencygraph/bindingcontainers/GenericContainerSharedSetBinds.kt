// MODULE: lib
// FILE: Entries.kt
@BindingContainer
class Entries<T : Any>(private val value: T) {
  @Provides fun value(): T = value
  @Binds @IntoSet val T.bind: Any get() = this
}

// MODULE: main(lib)
// FILE: AppGraph.kt
@DependencyGraph
interface AppGraph {
  val values: Set<Any>

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes names: Entries<String>, @Includes numbers: Entries<Int>): AppGraph
  }
}

fun box(): String {
  val graph = createGraphFactory<AppGraph.Factory>().create(Entries("one"), Entries(2))
  assertEquals(setOf<Any>("one", 2), graph.values)
  return "OK"
}
