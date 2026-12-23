@SingleIn(AppScope::class)
@Inject
class Labels : Map<String, String> by mapOf("name" to "text")

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Binds val Labels.bindLabels: Map<String, String>

  val labels: Map<String, String>
  val provider: Provider<Map<String, String>>
  val source: Labels
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.source, graph.labels)
  assertSame(graph.source, graph.provider())
  return "OK"
}
