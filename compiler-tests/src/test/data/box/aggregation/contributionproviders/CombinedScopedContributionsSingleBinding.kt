// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

abstract class OtherScope

interface Reader
interface Writer

var constructions = 0

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<Reader>())
@ContributesBinding(OtherScope::class, binding = binding<Writer>())
class Store : Reader, Writer {
  init {
    constructions++
  }
}

@DependencyGraph(AppScope::class, additionalScopes = [OtherScope::class])
interface CombinedGraph {
  val reader: Reader
  val writer: Writer
}

fun box(): String {
  val graph = createGraph<CombinedGraph>()
  assertSame<Any>(graph.reader, graph.writer)
  assertEquals(1, constructions)
  return "OK"
}
