// MODULE: lib
@BindingContainer
class Entries<T : Any>(private val value: T?) {
  @Provides @IntoMap @IntKey(1) @Named("names") fun name(): T? = value
}

// MODULE: main(lib)
@DependencyGraph
interface AppGraph {
  @Named("names") @Multibinds val names: Map<Int, String?>?
  @Multibinds(allowEmpty = true) val unqualified: Map<Int, String?>?
  @Named("names") @Multibinds(allowEmpty = true) val nonNullValues: Map<Int, String>?

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes entries: Entries<String>): AppGraph
  }
}

fun box(): String {
  val graph = createGraphFactory<AppGraph.Factory>().create(Entries(null))
  assertEquals(mapOf(1 to null), graph.names)
  assertEquals(emptyMap(), graph.unqualified)
  assertEquals(emptyMap(), graph.nonNullValues)
  return "OK"
}
