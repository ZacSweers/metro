// METRO_JVM_ONLY
// CACHE_JVM_SCOPED_VALUES
// ENABLE_SWITCHING_PROVIDERS: false

@Inject @SingleIn(AppScope::class) class State

@Inject @SingleIn(AppScope::class) class Account

@Inject @SingleIn(AppScope::class) class Session

@Inject @SingleIn(AppScope::class) class Detail

@Inject class Screen(val detail: Detail)

@Inject class Page(val screen: Screen)

@GraphExtension
interface First {
  val account: Account
  val session: Provider<Session>
  val state: State
  val page: Page
  val screen: Screen
}

@GraphExtension
interface Second {
  val account: Provider<Account>
  val session: Session
  val state: State
}

@DependencyGraph(AppScope::class)
interface Parent {
  val first: First
  val second: Second
}

/** Both siblings reserve the same keys. Each needs a different provider, in either merge order. */
fun box(): String {
  val parent = createGraph<Parent>()
  val fields = parent.javaClass.declaredFields
  assertTrue(fields.any { it.type == State::class.java })
  assertFalse(fields.any { it.type == Account::class.java || it.type == Session::class.java })
  // Screen is also an input to Page. The direct-root proof stops at this edge.
  assertFalse(fields.any { it.type == Detail::class.java })

  val first = parent.first
  val second = parent.second
  assertSame(first.account, second.account())
  assertSame(first.session(), second.session)
  assertSame(first.state, second.state)
  assertSame(first.screen.detail, first.page.screen.detail)
  return "OK"
}
