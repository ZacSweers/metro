// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: api
interface Entry

// MODULE: nested(api)
class Outer {
  @ContributesIntoSet(AppScope::class)
  object Inner : Entry
}

// MODULE: flat(api)
@ContributesIntoSet(AppScope::class)
object OuterInner : Entry

// MODULE: main(nested, flat, api)
@DependencyGraph(AppScope::class)
interface Graph {
  val entries: Set<Entry>
}

fun box(): String {
  assertEquals(setOf<Entry>(Outer.Inner, OuterInner), createGraph<Graph>().entries)
  return "OK"
}
