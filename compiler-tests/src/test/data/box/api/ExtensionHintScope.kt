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
interface HintedEntryPoint

// MODULE: main(lib)
// FILE: Graph.kt
import test.HintedEntryPoint

// The generated hint name is the same as the one for test.HintScope.
abstract class test_HintScope

@DependencyGraph(test_HintScope::class)
interface Graph

@MergeContributionsInIr
@DependencyGraph(test_HintScope::class)
interface IrGraph

fun box(): String {
  assertFalse(createGraph<Graph>() is HintedEntryPoint)
  assertFalse(createGraph<IrGraph>() is HintedEntryPoint)
  return "OK"
}
