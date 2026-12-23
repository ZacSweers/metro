// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: lib
abstract class OtherScope

interface A
interface B
interface C
interface D

var constructions = 0

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<A>())
@ContributesBinding(AppScope::class, binding = binding<B>())
@ContributesBinding(OtherScope::class, binding = binding<C>())
@ContributesBinding(OtherScope::class, binding = binding<D>())
internal class Service : A, B, C, D {
  init {
    constructions++
  }
}

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface AppGraph {
  val a: A
  val b: B
}

// This graph owns AppScope but only aggregates OtherScope.
@SingleIn(AppScope::class)
@DependencyGraph(OtherScope::class)
interface OtherGraph {
  val c: C
  val d: D
}

@DependencyGraph(AppScope::class, additionalScopes = [OtherScope::class])
interface CombinedGraph {
  val a: A
  val b: B
  val c: C
  val d: D
}

fun box(): String {
  val app = createGraph<AppGraph>()
  assertSame<Any>(app.a, app.b)
  assertEquals(1, constructions)

  val other = createGraph<OtherGraph>()
  assertSame<Any>(other.c, other.d)
  assertEquals(2, constructions)

  val combined = createGraph<CombinedGraph>()
  assertNotSame(app.a, combined.a)
  assertSame<Any>(combined.a, combined.b)
  assertSame<Any>(combined.a, combined.c)
  assertSame<Any>(combined.a, combined.d)
  assertEquals(3, constructions)
  return "OK"
}
