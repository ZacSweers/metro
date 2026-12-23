// MULTIBINDING_CHUNK_SIZE: 2

class Target {
  @Inject lateinit var items: Set<Int>
}

@DependencyGraph
interface AppGraph {
  fun inject(target: Target)
  val injector: MembersInjector<Target>

  @Provides @IntoSet fun first(): Int = 1
  @Provides @IntoSet fun second(): Int = 2
  @Provides @ElementsIntoSet fun batch(): List<Int> = listOf(3, 4)
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val direct = Target()
  graph.inject(direct)
  assertEquals(setOf(1, 2, 3, 4), direct.items)

  val target = Target()
  graph.injector.injectMembers(target)
  assertEquals(direct.items, target.items)
  return "OK"
}
