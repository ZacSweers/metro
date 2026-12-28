// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

// TEST_SWITCHING_PROVIDER_MODES
// EXPECT_MIXED_INDEXED_SLOTS
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// MODULE: library
// FILE: Screen.kt

@Inject @SingleIn(AppScope::class) class Client

@AssistedInject
class Screen(@Assisted val id: String, val client: Client) {
  @AssistedFactory
  fun interface Factory {
    fun create(id: String): Screen
  }
}

// MODULE: main(library)
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Theme
@Inject @SingleIn(AppScope::class) class Profile(val client: Client)
@Inject @SingleIn(AppScope::class) class State(val profile: Profile, val theme: Theme)

class View {
  @Inject lateinit var theme: Theme
}

class Presenter {
  @Inject lateinit var state: State
}

// The factory and members injector both need provider slots to reach the threshold.
@DependencyGraph(AppScope::class)
interface AppGraph {
  val state: State
  val factory: Screen.Factory
  val provider: Provider<Screen.Factory>
  val injector: MembersInjector<View>
  fun inject(presenter: Presenter)
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val view = View()
  graph.injector.injectMembers(view)
  val presenter = Presenter()
  graph.inject(presenter)

  assertSame(graph.factory, graph.provider())
  assertSame(graph.state, presenter.state)
  assertSame(graph.state.theme, view.theme)
  assertSame(graph.state.profile.client, graph.factory.create("home").client)
  return "OK"
}
