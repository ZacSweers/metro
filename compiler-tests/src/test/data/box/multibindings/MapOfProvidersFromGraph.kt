interface Handler

@DependencyGraph
interface Graph : Handler {
  val handlers: Map<String, Provider<Handler>>

  @Binds @IntoMap @StringKey("handler") val Graph.handler: Handler
}

fun box(): String {
  val graph = createGraph<Graph>()
  val provider = graph.handlers.getValue("handler")
  assertSame(provider, graph.handlers.getValue("handler"))
  assertSame(graph, provider())
  return "OK"
}
