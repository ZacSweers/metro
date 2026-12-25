// METRO_JVM_ONLY
// ENABLE_DAGGER_INTEROP
// ENABLE_SWITCHING_PROVIDERS: true
// STATEMENTS_PER_INIT_FUN: 3
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Service(val client: Client)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Provider<Client>
  val service: Provider<Service>
  val converted: javax.inject.Provider<Service>
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val converted = graph.converted
  assertSame(converted, graph.converted)
  assertSame(converted.get(), graph.service())
  assertSame(converted.get().client, graph.client())
  return "OK"
}

// The adapter needs a fourth field and a second init chunk. It reuses the service's cache.
// @AppGraph$Impl.class:
// 1 NEW AppGraph\$Impl\$SwitchingProvider
// 2 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
// 1 INVOKE.*AppGraph\$Impl\.init2 \(\)V
