@BindingContainer
interface Entries {
  @Multibinds val optionalItems: Set<Int>?
}

@DependencyGraph(bindingContainers = [Entries::class])
interface AppGraph {
  val items: Set<Int>

  @Provides @IntoSet fun first(): Int = 1
}

fun box(): String {
  assertEquals(setOf(1), createGraph<AppGraph>().items)
  return "OK"
}
