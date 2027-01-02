// The app can use both wrappers without configuring the library's injection annotation.

// MODULE: lib
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// FUNCTION_INJECT_ANNOTATIONS_OVERRIDE: lib/InjectFunction
// FILE: Functions.kt
package lib

@Target(AnnotationTarget.FUNCTION)
annotation class InjectFunction

@InjectFunction
fun name(): String = "World"

@InjectFunction
fun greeting(name: Name): String = "Hello, ${name()}!"

fun greeting(name: String): String = name

// MODULE: main(lib)
// FILE: App.kt
import lib.Greeting

@DependencyGraph
interface Graph {
  val greeting: Greeting
}

fun box(): String {
  assertEquals("Hello, World!", createGraph<Graph>().greeting())
  return "OK"
}
