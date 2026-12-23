// OPTIONAL_DEPENDENCY_BEHAVIOR: REQUIRE_OPTIONAL_BINDING
// MODULE: lib
// FILE: Library.kt
package test

@Inject class Token
class Box(val token: Lazy<Token>)

private fun wrap(token: Lazy<Token>) = Box(token)

// Only the producer can call the constructor and its private default helper.
@Inject
class Client private constructor(
  val first: Lazy<Token>,
  @OptionalBinding val second: Lazy<Token> = lazy { error("Expected an injected token") },
  @OptionalBinding val box: Box = wrap(second),
)

// MODULE: main(lib)
// FILE: Main.kt
package test

@DependencyGraph
interface AppGraph {
  val clients: Provider<Client>
}

fun box(): String {
  val clients = createGraph<AppGraph>().clients
  val client = clients()
  assertFalse(client.first.isInitialized())
  assertFalse(client.second.isInitialized())
  assertNotSame(client.first, client.second)
  assertSame(client.second, client.box.token)
  assertSame(client.second.value, client.box.token.value)
  assertFalse(client.first.isInitialized())

  val next = clients()
  assertFalse(next.second.isInitialized())
  assertNotSame(client.second, next.second)
  assertSame(next.second, next.box.token)
  return "OK"
}
