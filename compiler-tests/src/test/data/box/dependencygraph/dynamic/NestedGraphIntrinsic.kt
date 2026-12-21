@DependencyGraph
interface Source {
  val text: String
  @Provides fun text(): String = "OK"
}

@BindingContainer
class Message(private val source: Source) {
  @Provides fun text(): String = source.text
}

@DependencyGraph
interface Destination {
  val text: String
  @Provides fun text(): String = "original"
}

fun box(): String {
  val graph = createDynamicGraph<Destination>(Message(createGraph<Source>()))
  assertEquals("OK", graph.text)
  return "OK"
}
