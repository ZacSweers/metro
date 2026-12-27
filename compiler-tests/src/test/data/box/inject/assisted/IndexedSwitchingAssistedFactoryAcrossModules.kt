// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

// TEST_SWITCHING_PROVIDER_MODES
// EXPECT_MIXED_INDEXED_SLOTS
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// MODULE: library
// FILE: Screen.kt

var clients = 0

@Inject @SingleIn(AppScope::class)
class Client {
  init {
    clients++
  }
}

@AssistedInject
class Screen(@Assisted val id: String, val client: Client) {
  @AssistedFactory
  fun interface Factory {
    fun create(id: String): Screen
  }
}

// MODULE: main(library)
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class)
class State(val client: Client)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val state: State
  val factory: Screen.Factory
  val provider: Provider<Screen.Factory>
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val direct = graph.factory
  val provided = graph.provider()
  assertSame(direct, provided)
  assertEquals(0, clients)

  val first = direct.create("home")
  val second = provided.create("profile")
  assertNotSame(first, provided.create("home"))
  assertEquals("home", first.id)
  assertEquals("profile", second.id)
  assertSame(first.client, second.client)
  assertSame(first.client, graph.state.client)
  assertEquals(1, clients)

  val other = createGraph<AppGraph>()
  assertNotSame(first.client, other.factory.create("home").client)
  assertEquals(2, clients)
  return "OK"
}
