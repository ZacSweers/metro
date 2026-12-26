// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Store
@Inject @SingleIn(AppScope::class) class Logger
@Inject @SingleIn(AppScope::class) class Clock
@Inject @SingleIn(AppScope::class) class Config
@Inject @SingleIn(AppScope::class) class Database
@Inject @SingleIn(AppScope::class) class Session
@Inject @SingleIn(AppScope::class) class Router

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Client
  val store: Store
  val logger: Logger
  val clock: Clock
  val config: Config
  val database: Database
  val session: Session
  val router: Router
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.client, graph.client)
  assertSame(graph.store, graph.store)
  assertSame(graph.logger, graph.logger)
  assertSame(graph.clock, graph.clock)
  assertSame(graph.config, graph.config)
  assertSame(graph.database, graph.database)
  assertSame(graph.session, graph.session)
  assertSame(graph.router, graph.router)
  assertNotSame(graph.client, createGraph<AppGraph>().client)
  return "OK"
}

// @AppGraph$Impl.class:
// 1 NEW AppGraph\$Impl\$SwitchingProvider
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 8 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get
// 0 INVOKE.*\.switchingProvider
// 0 final Ldev/zacsweers/metro/Provider;
