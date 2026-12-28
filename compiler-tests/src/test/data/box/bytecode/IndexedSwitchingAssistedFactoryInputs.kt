// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Clock
@Inject class Service(val client: Client, val clock: Clock)

@AssistedInject class Screen(@Assisted val id: Int, val service: Service)

@AssistedFactory
fun interface ScreenFactory {
  fun create(id: Int): Screen
}

@DependencyGraph(AppScope::class)
interface InlineGraph : CloseableGraph {
  val factory: Provider<ScreenFactory>

  @OnGraphInit fun start(value: ScreenFactory) {
    check(value === factory())
  }
}

@Inject @SingleIn(AppScope::class) class Session(val client: Client)
@AssistedInject class Panel(@Assisted val id: Int, val client: Client)

@AssistedFactory
fun interface PanelFactory {
  fun create(id: Int): Panel
}

@AssistedFactory
fun interface OtherPanelFactory {
  fun create(id: Int): Panel
}

@DependencyGraph(AppScope::class)
interface SharedGraph {
  val factory: Provider<PanelFactory>
  val other: OtherPanelFactory
  val session: Provider<Session>
}

// FILE: Test.kt

fun box(): String {
  val inlineGraph = createGraph<InlineGraph>()
  val factory = inlineGraph.factory()
  assertSame(factory.create(1).service.client, factory.create(2).service.client)
  inlineGraph.close()

  val shared = createGraph<SharedGraph>()
  val client = shared.session().client
  assertSame(client, shared.factory().create(1).client)
  assertSame(client, shared.other.create(2).client)
  return "OK"
}

// The callback requests ScreenFactory at startup. Service's inline factory captures both providers.
// @InlineGraph$Impl.class:
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 2 INVOKE.*\.switchingProvider

// The shared target captures Client at startup. Session can wait.
// @SharedGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 2 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
// @SharedGraph$Impl$SwitchingProvider.class:
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.provider
