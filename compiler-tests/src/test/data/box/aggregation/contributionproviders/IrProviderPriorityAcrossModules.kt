// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// GENERATE_CLASSES_IN_IR: true
// GENERATE_CONTRIBUTION_PROVIDERS: true

// MODULE: lib
interface Reader
interface Writer

@Inject
@ContributesBinding(AppScope::class, binding = binding<Writer>(), priority = 10)
@ContributesBinding(AppScope::class, binding = binding<Reader>())
class SharedStore : Reader, Writer

// MODULE: main(lib)
@Inject
@ContributesBinding(AppScope::class, priority = 1)
class DefaultWriter : Writer

@DependencyGraph(AppScope::class)
interface AppGraph {
  val writer: Writer
  val reader: Reader
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertIs<SharedStore>(graph.writer)
  assertIs<SharedStore>(graph.reader)
  return "OK"
}
