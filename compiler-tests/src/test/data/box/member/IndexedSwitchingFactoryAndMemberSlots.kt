// TEST_SWITCHING_PROVIDER_MODES
// EXPECT_MIXED_INDEXED_SLOTS
// INDEXED_BINDING_CACHE_THRESHOLD: 2

@Inject @SingleIn(AppScope::class) class Account
@Inject @SingleIn(AppScope::class) class Theme
@Inject @SingleIn(AppScope::class) class Profile(val account: Account)
@Inject @SingleIn(AppScope::class) class State(val profile: Profile, val theme: Theme)

@AssistedInject class Screen(@Assisted val id: Int, val account: Account)

@AssistedFactory
fun interface ScreenFactory {
  fun create(id: Int): Screen
}

class View {
  @Inject lateinit var theme: Theme
}

// The provider group reaches the threshold only if it includes both Account and Theme.
@DependencyGraph(AppScope::class)
interface AppGraph {
  val factory: ScreenFactory
  val injector: MembersInjector<View>
  val state: State
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val screen = graph.factory.create(42)
  val view = View()
  graph.injector.injectMembers(view)

  val state = graph.state
  assertEquals(42, screen.id)
  assertSame(screen.account, state.profile.account)
  assertSame(view.theme, state.theme)
  return "OK"
}
