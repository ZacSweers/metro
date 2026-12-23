// GENERATE_ASSISTED_FACTORIES

class Token
class Copy(val source: Token)

@AssistedInject
class Product(val token: Token, @Assisted val copy: Copy = Copy(token)) {
  @AssistedFactory
  fun interface Factory {
    fun create(copy: Copy): Product
  }
}

@DependencyGraph
interface Graph {
  val factory: Product.Factory
  @Provides fun token(): Token = Token()
}

fun box(): String {
  val direct = Product(Token())
  assertSame(direct.token, direct.copy.source)

  val created = createGraph<Graph>().factory.create(direct.copy)
  assertSame(direct.copy, created.copy)
  assertNotSame(direct.token, created.token)
  return "OK"
}
