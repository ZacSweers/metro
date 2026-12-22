// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// WITH_SAMPLE_EXTENSIONS
// GENERATE_CLASSES_IN_IR: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// MODULE: lib
// FILE: EntryPoint.kt
package test

abstract class HintScope

@Target(AnnotationTarget.CLASS)
annotation class ExternalEntryPoint

@ExternalEntryPoint
interface HintedEntryPoint {
  val value: String
}

// MODULE: main(lib)
// FILE: Graph.kt
package test

@DependencyGraph(HintScope::class)
interface Graph {
  @Provides fun value(): String = "OK"
}

@MergeContributionsInIr
@DependencyGraph(HintScope::class)
interface IrGraph {
  @Provides fun value(): String = "IR"
}

fun box(): String {
  val entry: HintedEntryPoint = createGraph<Graph>()
  assertEquals("IR", (createGraph<IrGraph>() as HintedEntryPoint).value)
  return entry.value
}
