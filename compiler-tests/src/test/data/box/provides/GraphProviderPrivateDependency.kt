// FILE: Bindings.kt
package lib

private class Token(val id: Int)

class Request(val id: Int, val label: String)

@BindingContainer
object Bindings {
  @Provides private fun token(): Token = Token(7)

  @Provides
  private fun request(token: Token, label: String = token.id.toString()): Request =
    Request(token.id, label)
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
  // The graph cannot cast the provider result to the private Token class.
  val request = createGraph<Graph>().requests()
  assertEquals(7, request.id)
  assertEquals("7", request.label)
  return "OK"
}
