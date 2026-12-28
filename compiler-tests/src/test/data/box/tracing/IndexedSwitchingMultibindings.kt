// ENABLE_RUNTIME_TRACING
// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// IGNORE_BACKEND: JS_IR
// CHECK_BYTECODE_TEXT

import androidx.tracing.Tracer
import dev.zacsweers.metro.trace.internal.testMetroTrace

@Inject @SingleIn(AppScope::class) class Config
@Inject @SingleIn(AppScope::class) class Screen
class Plugin(val config: Config)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val screen: Screen
  val byName: Map<String, Plugin>

  @Provides @IntoMap @StringKey("main")
  fun plugin(config: Config): Plugin = Plugin(config)

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Provides tracer: Tracer): AppGraph
  }
}

fun box(): String {
  testMetroTrace {
    val graph = createGraphFactory<AppGraph.Factory>().create(tracer)

    fun assertAccessor(callable: String, type: String) {
      assertInstant(
        name = "AppGraph.$callable",
        graph = "AppGraph",
        path = "AppGraph",
        callable = callable,
        type = type,
        kind = "Accessor",
      )
    }

    fun assertBinding(type: String, kind: String) {
      assertTrace(name = type, graph = "AppGraph", path = "AppGraph", type = type, kind = kind)
    }

    val screen = graph.screen
    assertAccessor("screen", "Screen")
    assertBinding("Screen", "ConstructorInjected")

    // A cached read only traces the accessor.
    assertSame(screen, graph.screen)
    assertAccessor("screen", "Screen")

    fun readPlugin(): Plugin {
      val plugin = graph.byName.getValue("main")
      val type = "Map<String, Plugin>"
      assertAccessor("byName", type)
      assertBinding(type, "Multibinding")
      assertBinding("Plugin", "Provided")
      return plugin
    }

    val first = readPlugin()
    assertBinding("Config", "ConstructorInjected")

    val second = readPlugin()
    assertNotSame(first, second)
    assertSame(first.config, second.config)
  }
  return "OK"
}

// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 0 PUTFIELD AppGraph\$Impl\.pluginProvider
// 1 PUTFIELD AppGraph\$Impl\.configProvider
