// ENABLE_RUNTIME_TRACING
// ENABLE_SWITCHING_PROVIDERS: true
// IGNORE_BACKEND: JS_IR

import androidx.tracing.Tracer
import dev.zacsweers.metro.trace.internal.testMetroTrace

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Service(val client: Client)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val service: Provider<Service>
  val client: Provider<Client>

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Provides tracer: Tracer): AppGraph
  }
}

fun box(): String {
  testMetroTrace {
    fun assertAccessor(name: String, type: String) {
      assertInstant(
        name = "AppGraph.$name",
        graph = "AppGraph",
        path = "AppGraph",
        callable = name,
        type = type,
        contextualType = "Provider<$type>",
        kind = "Accessor",
      )
    }

    val graph = createGraphFactory<AppGraph.Factory>().create(tracer)
    val service = graph.service()
    assertAccessor("service", "Service")
    assertTrace(name = "Service", graph = "AppGraph", path = "AppGraph", type = "Service", kind = "ConstructorInjected")
    assertTrace(name = "Client", graph = "AppGraph", path = "AppGraph", type = "Client", kind = "ConstructorInjected")

    // Cached reads still trace their accessors without opening new constructor spans.
    assertSame(service, graph.service())
    assertAccessor("service", "Service")
    assertSame(service.client, graph.client())
    assertAccessor("client", "Client")
  }
  return "OK"
}
