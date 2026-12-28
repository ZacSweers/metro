@BindingContainer
class Entries<T : Any>(private val value: T) {
  @Provides @IntoSet @SingleIn(AppScope::class)
  fun element(): T = value

  @Provides @ElementsIntoSet @Named("batch") @SingleIn(AppScope::class)
  fun elements(): Set<T> = setOf(value)
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val child: ChildGraph

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes entries: Entries<String>): AppGraph
  }
}

@GraphExtension
interface ChildGraph {
  val names: Set<String>
  @Named("batch") val batch: Set<String>

  @Provides @IntoSet fun child(): String = "child"
  @Provides @IntoSet @Named("batch") fun childBatch(): String = "more"
}

fun box(): String {
  val child = createGraphFactory<AppGraph.Factory>().create(Entries("parent")).child
  assertEquals(setOf("parent", "child"), child.names)
  assertEquals(setOf("parent", "more"), child.batch)
  return "OK"
}
