// ENABLE_TOP_LEVEL_FUNCTION_INJECTION

// A downstream graph calls the wrapper constructor directly and passes the provider through.

// MODULE: lib
// FILE: Greeter.kt
// EXTERNAL_FILE
@Inject class Greeter {
  fun greet(): String = "Hello"
}

// FILE: Functions.kt
@Inject
fun greeting(greeter: Greeter): String = greeter.greet()

// MODULE: main(lib)
@DependencyGraph
interface Graph {
  val greeting: Greeting
}
