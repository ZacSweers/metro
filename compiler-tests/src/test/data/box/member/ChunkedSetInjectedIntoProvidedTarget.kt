// MULTIBINDING_CHUNK_SIZE: 2

@Inject
class Target {
  lateinit var items: Set<Int>

  @Inject
  fun initialize(items: Set<Int>) {
    this.items = items
  }
}

@DependencyGraph
interface AppGraph {
  val target: () -> Target
  fun inject(target: Target)

  @Provides @IntoSet fun first(): Int = 1
  @Provides @IntoSet fun second(): Int = 2
  @Provides @ElementsIntoSet fun batch(): List<Int> = listOf(3, 4)
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val target = Target()
  graph.inject(target)
  assertEquals(setOf(1, 2, 3, 4), target.items)
  assertEquals(target.items, graph.target().items)
  return "OK"
}
