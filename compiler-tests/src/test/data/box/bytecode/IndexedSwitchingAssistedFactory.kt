// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

var clients = 0

@Inject @SingleIn(AppScope::class) class Client {
  init {
    clients++
  }
}

@Inject @SingleIn(AppScope::class) class Clock
@Inject @SingleIn(AppScope::class) class Cache<T>

@AssistedInject class Screen(@Assisted val id: Int, val client: Client, val clock: Clock)

@AssistedFactory
fun interface ScreenFactory {
  fun create(id: Int): Screen
}

@AssistedFactory
fun interface OtherScreenFactory {
  fun create(id: Int): Screen
}

@DependencyGraph(AppScope::class)
interface ProviderGraph {
  val factory: Provider<ScreenFactory>
  val client: Provider<Client>
}

@DependencyGraph(AppScope::class)
interface PartialGraph {
  val factory: Provider<ScreenFactory>
  val cache: Provider<Cache<Client>>
}

@DependencyGraph(AppScope::class)
interface MixedGraph {
  val factory: Provider<ScreenFactory>
  val clients: Cache<Client>
  val clocks: Cache<Clock>
}

@DependencyGraph(AppScope::class)
interface LazyGraph {
  val factory: ScreenFactory
}

@DependencyGraph(AppScope::class)
interface SharedGraph {
  val factory: ScreenFactory
  val other: OtherScreenFactory
}

// FILE: Test.kt

fun box(): String {
  clients = 0
  val graph = createGraph<ProviderGraph>()
  val factory = graph.factory()
  assertSame(factory, graph.factory())
  assertEquals(0, clients)
  assertSame(factory.create(1).client, graph.client())
  assertEquals(1, clients)

  val partial = createGraph<PartialGraph>()
  assertSame(partial.cache, partial.cache)
  assertSame(partial.cache(), partial.cache())
  assertSame(partial.factory().create(1).client, partial.factory().create(2).client)

  val mixed = createGraph<MixedGraph>()
  assertSame(mixed.clients, mixed.clients)

  val lazy = createGraph<LazyGraph>()
  assertSame(lazy.factory.create(1).client, lazy.factory.create(2).client)

  val shared = createGraph<SharedGraph>()
  assertSame(shared.factory.create(1).client, shared.other.create(2).client)

  return "OK"
}

// Requesting the factory provider leaves both inputs for the switch to capture on first use.
// @ProviderGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
// @ProviderGraph$Impl$SwitchingProvider.class:
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider

// The third provider belongs to the independent cache accessor.
// @PartialGraph$Impl.class:
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
// @PartialGraph$Impl$SwitchingProvider.class:
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider

// Direct values already need an array in this switch.
// @MixedGraph$Impl.class:
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get
// @MixedGraph$Impl$SwitchingProvider.class:
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider

// A plain accessor builds the factory on demand.
// @LazyGraph$Impl$SwitchingProvider.class:
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider

// Two scalar accessors share a target factory stored in a field.
// @SharedGraph$Impl.class:
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 2 INVOKE.*\.switchingProvider
