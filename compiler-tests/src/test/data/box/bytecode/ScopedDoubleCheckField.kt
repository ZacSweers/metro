// METRO_JVM_ONLY
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

var created = 0

@Inject @SingleIn(AppScope::class)
class Client {
  init {
    created++
  }
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Client
  val provider: Provider<Client>
  val lazyClient: Lazy<Client>
}

// FILE: Test.kt

fun box(): String {
  created = 0
  val graph = createGraph<AppGraph>()
  val provider = graph.provider
  val lazyClient = graph.lazyClient
  assertSame<Any>(provider, lazyClient)
  assertEquals(0, created)

  val client = graph.client
  assertSame(client, graph.client)
  assertSame(client, provider())
  assertSame(client, lazyClient.value)
  assertEquals(1, created)
  return "OK"
}

// @AppGraph$Impl.class:
// 1 final Ldev/zacsweers/metro/internal/DoubleCheck;
// 1 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.provider
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/DoubleCheck\.invoke
// 0 INVOKEINTERFACE dev/zacsweers/metro/Provider\.invoke
