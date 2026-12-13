// WITH_SAMPLE_EXTENSIONS
// GENERATE_CLASSES_IN_IR: false
// MIN_COMPILER_VERSION: 2.4
// MAX_COMPILER_VERSION: 2.5.20-dev-8101

package test

@Target(AnnotationTarget.CLASS)
annotation class GenerateGraphFactory

@ContributesTo(AppScope::class)
interface Service {
  val text: String
}

@GenerateGraphFactory
class Application

@DependencyGraph
interface Graph {
  @DependencyGraph.Factory
  interface Factory {
    fun create(): Graph
  }
}
