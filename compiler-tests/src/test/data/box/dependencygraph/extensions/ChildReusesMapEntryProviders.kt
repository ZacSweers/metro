private var created = 0

class Item {
  init {
    created++
  }
}

@BindingContainer
object Bindings {
  @Provides @IntoMap @StringKey("a") fun first(): Item = Item()
  @Provides @IntoMap @StringKey("b") fun second(): Item = Item()
}

@DependencyGraph(bindingContainers = [Bindings::class])
interface Parent {
  val items: Provider<Map<String, Item>>
  val child: Child
}

@GraphExtension
interface Child {
  val items: Map<String, Provider<Item>>
}

fun box(): String {
  val parent = createGraph<Parent>()
  val child = parent.child
  val items = child.items
  val other = child.items
  assertNotSame(items, other)
  for (key in items.keys) {
    assertSame(items.getValue(key), other.getValue(key))
  }
  assertEquals(0, created)

  val first = items.getValue("a")
  assertNotSame(first(), first())
  assertEquals(2, created)
  assertEquals(items.keys, parent.items().keys)
  assertEquals(4, created)
  return "OK"
}
