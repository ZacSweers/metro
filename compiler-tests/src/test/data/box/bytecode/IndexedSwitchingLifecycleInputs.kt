// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject class Startup(val service: Service)

interface Services : CloseableGraph {
  val service: Provider<Service>
  val client: Provider<Client>
}

@DependencyGraph(AppScope::class)
interface StartupGraph : Services {
  @OnGraphInit fun start(value: Startup) {
    check(value.service === service())
  }
}

@DependencyGraph(AppScope::class)
interface DeferredGraph : Services {
  @OnGraphInit fun start(handle: Provider<Service>) {
    check(handle === service)
  }

  @OnGraphClose fun stop(value: Service) {
    check(value.client === client())
  }
}

// FILE: Test.kt

fun box(): String {
  createGraph<StartupGraph>().close()
  createGraph<DeferredGraph>().close()
  return "OK"
}

// Creating Service needs Client immediately. Taking its provider leaves Client for later.
// @StartupGraph$Impl.class:
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// @DeferredGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
