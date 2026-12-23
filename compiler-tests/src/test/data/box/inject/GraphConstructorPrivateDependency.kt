// FILE: Request.kt
package lib

private class Token(val id: Int)

@Inject
class Request private constructor(token: Token, val label: String = token.id.toString()) {
  val id = token.id
}

@BindingContainer
object Bindings {
  @Provides private fun token(): Token = Token(7)
}

// FILE: Graph.kt
package app

import lib.Bindings
import lib.Request

@DependencyGraph(bindingContainers = [Bindings::class])
interface Graph {
  val requests: Provider<Request>
}

fun box(): String {
  // Only the factory in lib can unwrap the provider and cast its result to Token.
  val request = createGraph<Graph>().requests()
  assertEquals(7, request.id)
  assertEquals("7", request.label)
  return "OK"
}
