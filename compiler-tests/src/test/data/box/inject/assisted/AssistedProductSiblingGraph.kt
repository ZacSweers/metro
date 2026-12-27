@GraphExtension interface Sibling

@AssistedInject
class Product(@Assisted val id: Int, val sibling: Sibling) {
  @AssistedFactory
  interface Factory {
    fun create(id: Int): Product
  }
}

@GraphExtension
interface Reader {
  val factory: Product.Factory
}

@DependencyGraph
interface Parent : CloseableGraph {
  val reader: Reader
  val sibling: Sibling
}

fun box(): String {
  val parent = createGraph<Parent>()
  val factory = parent.reader.factory
  assertNotSame(factory.create(1).sibling, factory.create(2).sibling)
  parent.close()
  assertFailsWith<IllegalStateException> { factory.create(3) }
  return "OK"
}
