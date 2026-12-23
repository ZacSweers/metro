// MULTIBINDING_CHUNK_SIZE: 2
// FORCE_PROVIDER_GETTERS: true

@HasMemberInjections
open class Parent {
  @Inject lateinit var items: Set<Int>
}

@Inject class Foo

class Child : Parent() {
  @Inject lateinit var foo: Foo
}

@DependencyGraph
interface AppGraph {
  fun inject(child: Child)

  @Provides @IntoSet fun first(): Int = 1
  @Provides @IntoSet fun second(): Int = 2
  @Provides @ElementsIntoSet fun batch(): List<Int> = listOf(3, 4)
}

fun box(): String {
  val child = Child()
  createGraph<AppGraph>().inject(child)
  assertEquals(setOf(1, 2, 3, 4), child.items)
  return "OK"
}
