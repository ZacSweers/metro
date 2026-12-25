// ENABLE_RUNTIME_TRACING
// TEST_SWITCHING_PROVIDER_MODES
// IGNORE_BACKEND: JS_IR

import androidx.tracing.Tracer
import dev.zacsweers.metro.trace.internal.testMetroTrace

@Inject @SingleIn(AppScope::class) class Host
@Inject @SingleIn(AppScope::class) class Endpoint(val host: Host)
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Screen(val session: Session)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val screen: Screen

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Provides tracer: Tracer): AppGraph
  }
}

fun box(): String {
  testMetroTrace {
    fun assertAccessor() {
      assertInstant(
        name = "AppGraph.screen",
        graph = "AppGraph",
        path = "AppGraph",
        callable = "screen",
        type = "Screen",
        kind = "Accessor",
      )
    }

    val graph = createGraphFactory<AppGraph.Factory>().create(tracer)
    val screen = graph.screen
    assertAccessor()
    for (type in listOf("Screen", "Session", "Store", "Repository", "Service", "Client", "Endpoint", "Host")) {
      assertTrace(name = type, graph = "AppGraph", path = "AppGraph", type = type, kind = "ConstructorInjected")
    }

    // A cache hit should trace only the accessor.
    assertSame(screen, graph.screen)
    assertAccessor()
  }
  return "OK"
}
