// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

var factoriesCreated = 0

@Inject class Client

@AssistedInject class Screen(@Assisted val id: Int, val client: Client)

@AssistedFactory
abstract class ScreenFactory {
  init {
    factoriesCreated++
  }

  abstract fun create(id: Int): Screen
}

@DependencyGraph
interface Graph {
  val factory: ScreenFactory
  val provider: Provider<ScreenFactory>
}

// FILE: Test.kt

fun box(): String {
  factoriesCreated = 0
  val graph = createGraph<Graph>()
  val provider = graph.provider
  assertEquals(0, factoriesCreated)

  val factory = graph.factory
  assertSame(factory, provider())
  assertEquals(1, factoriesCreated)
  assertNotSame(factory.create(1).client, factory.create(2).client)
  return "OK"
}

// Only the memoizer needs the dispatcher. The delegate captures Client's factory directly.
// @Graph$Impl.class:
// 1 PUTFIELD .* : Ldev/zacsweers/metro/Provider;
// 1 NEW Graph\$Impl\$SwitchingProvider
// 1 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/SingleCheckSwitchingProvider(\$Companion)?\.provider
// 0 INVOKE.*DoubleCheck
// 0 INVOKE.*ScreenFactory\$Impl.*\.create
// @Graph$Impl$SwitchingProvider.class:
// 1 INVOKE.*ScreenFactory\$Impl.*\.create
// 1 INVOKE.*Screen\$MetroFactory.*\.create
// 0 GETFIELD .*\.graph
