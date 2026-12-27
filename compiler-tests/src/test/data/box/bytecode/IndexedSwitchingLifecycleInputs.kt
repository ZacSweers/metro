// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Clock
@Inject class InlineService(val client: Client, val clock: Clock)

var started: InlineService? = null

@DependencyGraph(AppScope::class)
interface InlineGraph : CloseableGraph {
  val client: Provider<Client>
  val clock: Provider<Clock>

  @OnGraphInit fun start(service: InlineService) {
    started = service
  }
}

@Inject @SingleIn(AppScope::class) class Service(val client: Client)

interface Services : CloseableGraph {
  val service: Provider<Service>
  val client: Provider<Client>
}

@DependencyGraph(AppScope::class)
interface StartupGraph : Services {
  @OnGraphInit fun start(value: Service) {
    check(value === service())
  }
}

@DependencyGraph(AppScope::class)
interface DeferredGraph : Services {
  @OnGraphInit fun start(handle: Provider<Service>) {
    check(handle === service)
  }
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<InlineGraph>()
  val service = checkNotNull(started)
  assertSame(graph.client(), service.client)
  assertSame(graph.clock(), service.clock)
  graph.close()

  val startup = createGraph<StartupGraph>()
  assertSame(startup.client(), startup.service().client)
  startup.close()

  val deferred = createGraph<DeferredGraph>()
  assertSame(deferred.client(), deferred.service().client)
  deferred.close()
  return "OK"
}

// Creating InlineService for the callback reads both scoped values before the graph returns.
// @InlineGraph$Impl.class:
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 2 INVOKE.*\.switchingProvider

// Creating Service needs Client immediately. Taking its provider leaves Client for later.
// @StartupGraph$Impl.class:
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// @DeferredGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
