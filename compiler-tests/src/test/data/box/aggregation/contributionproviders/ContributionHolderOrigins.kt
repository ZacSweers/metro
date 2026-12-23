// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// FILE: nested.kt
interface Entry

class Outer {
  @ContributesIntoSet(AppScope::class)
  object Inner : Entry
}

@ContributesIntoSet(AppScope::class)
object OuterInner : Entry

class Other {
  @ContributesIntoSet(AppScope::class)
  object Inner : Entry
}

// FILE: flat.kt
@ContributesIntoSet(AppScope::class)
object OtherInner : Entry

@DependencyGraph(AppScope::class)
interface Graph {
  val entries: Set<Entry>
}

fun box(): String {
  val entries = createGraph<Graph>().entries
  assertEquals(setOf<Entry>(Outer.Inner, OuterInner, Other.Inner, OtherInner), entries)
  return "OK"
}
