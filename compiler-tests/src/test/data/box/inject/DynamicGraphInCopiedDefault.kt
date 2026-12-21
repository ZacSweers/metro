@DependencyGraph
interface Source {
  val text: String
  @Provides fun text(): String = "original"
}

@BindingContainer
class OverrideText(private val value: String) {
  @Provides fun text(): String = value
}

@Inject
class Client(val read: () -> String = { createDynamicGraph<Source>(OverrideText("OK")).text })

@DependencyGraph
interface AppGraph {
  val client: Client
}

fun box(): String = createGraph<AppGraph>().client.read()
