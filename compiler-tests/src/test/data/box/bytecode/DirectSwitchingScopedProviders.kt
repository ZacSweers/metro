// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Repository(val client: Client)
@Inject @SingleIn(AppScope::class) class Service(val repository: Repository)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Provider<Client>
  val repository: Provider<Repository>
  val service: Provider<Service>
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val service = graph.service()

  assertSame(service, graph.service())
  assertSame(service.repository, graph.repository())
  assertSame(service.repository.client, graph.client())
  return "OK"
}

// The three caches share a dispatcher. Only the caches need to remember their IDs.
// @AppGraph$Impl.class:
// 1 NEW AppGraph\$Impl\$SwitchingProvider
// 3 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
// @AppGraph$Impl$SwitchingProvider.class:
// 0 I id
// 1 invoke\(I\)Ljava/lang/Object;
