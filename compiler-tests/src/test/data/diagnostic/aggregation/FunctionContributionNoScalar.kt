// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// Contributing to Set<String> leaves the graph without a binding for String.
@ContributesIntoSet(AppScope::class)
fun provideText(): String = "text"

@DependencyGraph(AppScope::class)
interface Graph {
  val texts: Set<String>
  val <!MISSING_BINDING!>text<!>: String
}
