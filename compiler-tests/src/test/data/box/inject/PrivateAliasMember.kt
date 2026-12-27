// METRO_JVM_ONLY
// MAX_INLINE_BINDING_SIZE: 2
// MODULE: lib
// FILE: Library.kt
package library

interface Api { val text: String }
private class Hidden(override val text: String) : Api
@Inject class Seed

@BindingContainer
object Services {
  @Provides private fun hidden(seed: Seed): Hidden = Hidden("OK")
  @Binds private fun Hidden.api(): Api = this
}

// The generated factory accepts Provider<Api> and injects the member before returning.
@Inject class Product(val api: Api) {
  var calls = 0
  @Inject fun install() { calls++ }
}

// MODULE: main(lib)
// FILE: Graph.kt
package client

@DependencyGraph(bindingContainers = [library.Services::class])
interface Graph {
  val product: library.Product
}

fun box(): String {
  val graph = createGraph<Graph>()
  val first = graph.product
  assertEquals(1, first.calls)
  assertNotSame(first.api, graph.product.api)
  return first.api.text
}
