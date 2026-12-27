// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

// ENABLE_RUNTIME_TRACING
// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// IGNORE_BACKEND: JS_IR
// CHECK_BYTECODE_TEXT

import androidx.tracing.Tracer
import dev.zacsweers.metro.trace.internal.testMetroTrace

@Inject @SingleIn(AppScope::class) class Config
class Plugin(val config: Config)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val plugins: Map<String, Plugin>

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

    fun readPlugin(): Plugin {
      val plugin = graph.plugins.getValue("main")
      val type = "Map<String, Plugin>"
      assertInstant(
        name = "AppGraph.plugins",
        graph = "AppGraph",
        path = "AppGraph",
        callable = "plugins",
        type = type,
        kind = "Accessor",
      )
      assertTrace(name = type, graph = "AppGraph", path = "AppGraph", type = type, kind = "Multibinding")
      assertTrace(name = "Plugin", graph = "AppGraph", path = "AppGraph", type = "Plugin", kind = "Provided")
      return plugin
    }

    val first = readPlugin()
    assertTrace(name = "Config", graph = "AppGraph", path = "AppGraph", type = "Config", kind = "ConstructorInjected")
    val second = readPlugin()
    assertNotSame(first, second)
    assertSame(first.config, second.config)
  }
  return "OK"
}

// Tracing wraps the entry on demand. The graph only needs a field for Config.
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 0 PUTFIELD AppGraph\$Impl\.pluginProvider
// 1 PUTFIELD AppGraph\$Impl\.configProvider
