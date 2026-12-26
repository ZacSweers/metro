// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

interface Plugin
@Inject @SingleIn(AppScope::class) class First : Plugin
@Inject @SingleIn(AppScope::class) class Second : Plugin
@Inject @SingleIn(AppScope::class) class Logger

interface Plugins {
  @Binds @IntoSet val First.first: Plugin
  @Binds @IntoSet val Second.second: Plugin

  val plugins: () -> Set<Plugin>
}

@DependencyGraph(AppScope::class)
interface AppGraph : Plugins

@DependencyGraph(AppScope::class)
interface PartialGraph : Plugins {
  val logger: () -> Logger
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val plugins = graph.plugins()
  assertEquals(2, plugins.size)
  assertEquals(plugins, graph.plugins())

  val partial = createGraph<PartialGraph>()
  assertEquals(2, partial.plugins().size)
  assertSame(partial.logger(), partial.logger())
  return "OK"
}

// The set factory needs both entry providers at startup.
// @AppGraph$Impl.class:
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 2 INVOKE.*\.switchingProvider

// The graph can still defer the logger provider.
// @PartialGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 3 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
