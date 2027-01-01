// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// The duplicate key error names both functions from the compiled library.
// MODULE: lib
package test

@ContributesIntoMap(AppScope::class)
@StringKey("same")
fun firstValue(): String = "first"

@ContributesIntoMap(AppScope::class)
@StringKey("same")
fun secondValue(): String = "second"

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface Graph {
  val <!DUPLICATE_MAP_KEY!>values<!>: Map<String, String>
}
