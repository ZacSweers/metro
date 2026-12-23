// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: lib
abstract class OtherScope

interface Cache<T> {
  val value: T
}

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@ContributesBinding(OtherScope::class, priority = 1)
internal class Store<T : Any>(override val value: T) : Cache<T>

// MODULE: main(lib)
@DependencyGraph(AppScope::class, additionalScopes = [OtherScope::class])
interface CombinedGraph {
  val strings: Cache<String>
  val integers: Cache<Int>

  @Provides fun string(): String = "one"
  @Provides fun int(): Int = 2
}

fun box(): String {
  val graph = createGraph<CombinedGraph>()
  assertEquals("one", graph.strings.value)
  assertEquals(2, graph.integers.value)
  assertSame(graph.strings, graph.strings)
  assertSame(graph.integers, graph.integers)
  assertNotSame<Any>(graph.strings, graph.integers)
  return "OK"
}
