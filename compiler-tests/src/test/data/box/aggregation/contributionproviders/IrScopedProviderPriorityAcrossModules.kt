// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// GENERATE_CLASSES_IN_IR: true
// GENERATE_CONTRIBUTION_PROVIDERS: true

// The standard JVM suite emits a direct container hint in IR. Other suites use FIR hints.
// MODULE: lib
interface ReadStore
interface WriteStore

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<WriteStore>(), priority = 10)
@ContributesBinding(AppScope::class, binding = binding<ReadStore>())
internal class ScopedStore(val name: String) : ReadStore, WriteStore

// MODULE: main(lib)
@Inject
@ContributesBinding(AppScope::class, priority = 1)
class FallbackStore : WriteStore

@DependencyGraph(AppScope::class)
interface StoreGraph {
  val writer: WriteStore
  val reader: ReadStore

  @Provides fun name(): String = "store"
}

fun box(): String {
  val graph = createGraph<StoreGraph>()
  assertSame<Any>(graph.reader, graph.writer)
  return "OK"
}
