// ENABLE_SWITCHING_PROVIDERS: true
// STATEMENTS_PER_INIT_FUN: 4
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

var attempts = 0

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Repository(val client: Client)
class Service(val repository: Repository)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Client
  val repository: Repository
  val service: Provider<Service>
  val child: ChildGraph

  @Provides @SingleIn(AppScope::class)
  fun provideService(repository: Repository): Service {
    check(++attempts > 1)
    return Service(repository)
  }
}

@GraphExtension
interface ChildGraph {
  val lazyService: Lazy<Service>
}

// FILE: Test.kt

fun box(): String {
  attempts = 0
  val graph = createGraph<AppGraph>()
  val service = graph.child.lazyService
  assertSame<Any>(graph.service, service)
  assertSame(graph.client, graph.repository.client)

  // The last cache still needs its dispatcher after a failed first read.
  assertFailsWith<IllegalStateException> { service.value }
  assertFalse(service.isInitialized())
  assertSame(graph.repository, graph.service().repository)
  assertSame(graph.service(), service.value)
  return "OK"
}

// Three caches and their dispatcher fit in the root constructor.
// @AppGraph$Impl.class:
// 1 NEW AppGraph\$Impl\$SwitchingProvider
// 0 INVOKE.*AppGraph\$Impl\.init[0-9]* \(
// 0 PUTFIELD .* Ldev/zacsweers/metro/internal/SwitchingProvider;
