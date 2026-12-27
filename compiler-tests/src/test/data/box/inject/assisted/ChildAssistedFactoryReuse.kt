// FORCE_PROVIDER_GETTERS: true

@AssistedInject
class Product(@Assisted val id: Int, val names: Set<String>) {
  @AssistedFactory
  interface Factory {
    fun create(id: Int): Product
  }
}

@DependencyGraph
interface Parent {
  val factory: Product.Factory
  val child: Child

  @Provides @IntoSet fun parentName(): String = "parent"
}

@GraphExtension
interface Child {
  val factory: Product.Factory
  val provider: Provider<Product.Factory>

  @Provides @IntoSet fun childName(): String = "child"
}

fun box(): String {
  val parent = createGraph<Parent>()
  val child = parent.child
  assertSame(parent.factory, parent.factory)
  assertSame(child.provider, child.provider)
  assertSame(child.factory, child.provider())
  assertNotSame(parent.factory, child.factory)
  assertEquals(setOf("parent"), parent.factory.create(1).names)
  assertEquals(setOf("parent", "child"), child.factory.create(2).names)
  return "OK"
}
