// WITH_INDEPENDENT_GRAPH_PLUGIN
// GENERATE_CLASSES_IN_IR: false
// MIN_COMPILER_VERSION: 2.4

package test

annotation class GenerateGraphFactory

@ContributesTo(AppScope::class)
interface Service {
  val text: String
}

@GenerateGraphFactory
class Application

fun service(graph: Application.AppGraph): Service = graph
