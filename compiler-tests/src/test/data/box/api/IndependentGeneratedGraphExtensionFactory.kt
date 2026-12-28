// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// WITH_INDEPENDENT_GRAPH_EXTENSION_PLUGIN
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// GENERATE_CLASSES_IN_IR: true

// MODULE: lib
package test

@Target(AnnotationTarget.CLASS)
annotation class GenerateGraphExtensionFactory

// Metro must discover the generated factory to emit its contribution hint.
@GenerateGraphExtensionFactory
@GraphExtension(Unit::class)
interface LoginGraph {
  val text: String
}

// MODULE: main(lib)
package test

@DependencyGraph(AppScope::class)
interface AppGraph

fun box(): String = createGraph<AppGraph>().create("OK").text
