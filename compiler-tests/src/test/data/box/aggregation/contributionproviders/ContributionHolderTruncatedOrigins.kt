// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// MAX_GENERATED_CLASS_NAME_LENGTH: 96

// MODULE: lib
interface Entry

// The names have the same String hash and differ only after the truncated prefix.
@ContributesIntoSet(AppScope::class)
object OuterOuterOuterOuterOuterOuterOuterOuterOuterOuterOuterOuterAa : Entry

@ContributesIntoSet(AppScope::class)
object OuterOuterOuterOuterOuterOuterOuterOuterOuterOuterOuterOuterBB : Entry

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface Graph {
  val entries: Set<Entry>
}

fun box(): String {
  val expected = setOf<Entry>(
    OuterOuterOuterOuterOuterOuterOuterOuterOuterOuterOuterOuterAa,
    OuterOuterOuterOuterOuterOuterOuterOuterOuterOuterOuterOuterBB,
  )
  assertEquals(expected, createGraph<Graph>().entries)
  return "OK"
}
