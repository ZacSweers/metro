// ENABLE_SWITCHING_PROVIDERS: true
// MODULE: lib
// FILE: Library.kt
package library

@Inject
open class Service protected constructor(val message: String)

// MODULE: main(lib)
// FILE: Main.kt
package client

import library.Service

@DependencyGraph
interface Graph {
  val service: Provider<Service>

  @Provides fun message(): String = "OK"
}

// The graph can't add a constructor accessor to an already compiled class.
fun box(): String = createGraph<Graph>().service().message
