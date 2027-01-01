interface Sender<T>

@ContributesIntoSet(AppScope::class, binding<Sender<String>>())
@ContributesIntoSet(AppScope::class, binding<Sender<*>>())
@Inject class TextSender : Sender<String>

@DependencyGraph(AppScope::class)
interface Graph {
  val exact: Set<Sender<String>>
  val projected: Set<Sender<*>>
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals(1, graph.exact.size)
  assertEquals(1, graph.projected.size)
  return "OK"
}
