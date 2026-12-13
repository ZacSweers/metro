// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// WITH_INDEPENDENT_GRAPH_PLUGIN
// MODULE: lib
// FILE: Service.kt
package lib

@ContributesTo(AppScope::class)
interface Service {
  val text: String
}

// MODULE: main(lib)
// GENERATE_CLASSES_IN_IR: true
// FILE: Main.kt
package test

@Target(AnnotationTarget.CLASS)
annotation class GenerateGraphFactory

@GenerateGraphFactory
class Application

fun box(): String {
  val service: lib.Service = createGraphFactory<Application.AppGraph.Factory>().create("OK")
  return service.text
}
