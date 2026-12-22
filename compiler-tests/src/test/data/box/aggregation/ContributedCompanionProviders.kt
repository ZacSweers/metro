// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// GENERATE_CLASSES_IN_IR: true

interface Service

@Inject
class Host {
  @ContributesBinding(AppScope::class)
  companion object : Service {
    @Provides fun text(): String = "OK"
  }
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val service: Service
  val text: String
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(Host, graph.service)
  return graph.text
}
