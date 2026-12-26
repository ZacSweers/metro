// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

interface Plugin
@Inject @SingleIn(AppScope::class) class First : Plugin
@Inject @SingleIn(AppScope::class) class Second : Plugin

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Binds @IntoMap @IntKey(1) val First.first: Plugin
  @Binds @IntoMap @IntKey(2) val Second.second: Plugin

  val plugins: Map<Int, Provider<Plugin>>
  val first: First
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val plugins = graph.plugins
  assertSame(plugins.getValue(1), graph.plugins.getValue(1))
  assertSame(graph.first, plugins.getValue(1)())
  assertSame(plugins.getValue(2)(), graph.plugins.getValue(2)())
  return "OK"
}

// The graph stores a provider for each map entry during construction.
// @AppGraph$Impl.class:
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 2 INVOKE.*\.switchingProvider
