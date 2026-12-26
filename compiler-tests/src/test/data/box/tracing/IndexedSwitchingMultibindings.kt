// ENABLE_RUNTIME_TRACING
// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// IGNORE_BACKEND: JS_IR
// CHECK_BYTECODE_TEXT

import androidx.tracing.Tracer
import dev.zacsweers.metro.trace.internal.testMetroTrace

interface Plugin
@Inject @SingleIn(AppScope::class) class Primary : Plugin
@Inject @SingleIn(AppScope::class) class Config
class Secondary(val config: Config) : Plugin

// Keep eight other bindings eligible for indexing even when both contributions need providers.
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
  val plugins: Set<Plugin>
  val byName: Map<String, Plugin>

  @Binds @IntoSet val Primary.bind: Plugin

  @Provides @IntoMap @StringKey("secondary")
  fun secondary(config: Config): Plugin = Secondary(config)

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Provides tracer: Tracer): AppGraph
  }
}

fun box(): String {
  testMetroTrace {
    val graph = createGraphFactory<AppGraph.Factory>().create(tracer)

    fun assertCollection(callable: String, type: String) {
      assertInstant(
        name = "AppGraph.$callable",
        graph = "AppGraph",
        path = "AppGraph",
        callable = callable,
        type = type,
        kind = "Accessor",
      )
      assertTrace(name = type, graph = "AppGraph", path = "AppGraph", type = type, kind = "Multibinding")
    }

    fun primary(): Plugin {
      val plugin = graph.plugins.single()
      assertCollection("plugins", "Set<Plugin>")
      return plugin
    }

    fun secondary(): Secondary {
      val plugin = graph.byName.getValue("secondary") as Secondary
      assertCollection("byName", "Map<String, Plugin>")
      assertTrace(name = "Plugin", graph = "AppGraph", path = "AppGraph", type = "Plugin", kind = "Provided")
      return plugin
    }

    val first = primary()
    assertTrace(name = "Primary", graph = "AppGraph", path = "AppGraph", type = "Primary", kind = "ConstructorInjected")
    val second = secondary()
    assertTrace(name = "Config", graph = "AppGraph", path = "AppGraph", type = "Config", kind = "ConstructorInjected")

    assertSame(first, primary())
    assertSame(second.config, secondary().config)
  }
  return "OK"
}

// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
