@DependencyGraph
interface Source {
  val text: String
  @Provides fun text(): String = "OK"
}

@Inject
class Client(val message: String = createGraph<Source>().text)

@DependencyGraph
interface AppGraph {
  val client: Client
}

fun box(): String {
  assertEquals("OK", createGraph<AppGraph>().client.message)
  return "OK"
}
