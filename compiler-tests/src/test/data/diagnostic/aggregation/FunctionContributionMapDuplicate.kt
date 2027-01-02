// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// The error on the map names both functions that contributed the same key.
@ContributesIntoMap(AppScope::class)
@StringKey("same")
fun firstValue(): String = "first"

@ContributesIntoMap(AppScope::class)
@StringKey("same")
fun secondValue(): String = "second"

@DependencyGraph(AppScope::class)
interface Graph {
  val <!DUPLICATE_MAP_KEY!>values<!>: Map<String, String>
}
