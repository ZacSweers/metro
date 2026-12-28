// METRO_JVM_ONLY
// MODULE: lib
// FILE: Bindings.kt
package library

abstract class Bindings {
  @Provides protected fun token(): String = "OK"
}

// MODULE: main(lib)
// FILE: Main.kt
package client

@DependencyGraph
abstract class Graph : library.Bindings() {
  abstract val text: String
}

// Calling a protected member on a receiver cast to the library superclass fails JVM verification.
fun box(): String = createGraph<Graph>().text
