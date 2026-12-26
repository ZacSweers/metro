// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Logger
@Inject @SingleIn(AppScope::class) class Client

@DependencyGraph(AppScope::class)
interface StartupGraph : CloseableGraph {
  @OnGraphInit fun start(logger: () -> Logger, client: Lazy<Client>) {
    check(!client.isInitialized())
    check(logger() === logger())
  }
}

@DependencyGraph(AppScope::class)
interface CleanupGraph : CloseableGraph {
  @OnGraphClose fun stop(logger: () -> Logger, client: Lazy<Client>) {
    check(!client.isInitialized())
    check(logger() === logger())
  }
}

// FILE: Test.kt

fun box(): String {
  createGraph<StartupGraph>().close()
  createGraph<CleanupGraph>().close()
  return "OK"
}

// Startup requests both providers before the graph reaches its caller.
// @StartupGraph$Impl.class:
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 2 INVOKE.*\.switchingProvider

// Cleanup can wait until close() to request either provider.
// @CleanupGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
