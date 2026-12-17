@SingleIn(AppScope::class)
@Inject
class Client(val default: Provider<Lazy<String>> = Provider { lazy { "OK" } })

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Client
}

fun box(): String = createGraph<AppGraph>().client.default().value
