// METRO_JVM_ONLY
// CACHE_JVM_SCOPED_VALUES
// ENABLE_SWITCHING_PROVIDERS: false

@Inject @SingleIn(AppScope::class) class State

@Inject @SingleIn(AppScope::class) class Session

@Inject @SingleIn(AppScope::class) class Account

@Inject class Screen(val state: State, val session: Provider<Session>)

@Inject class Detail(val account: Account)

@GraphExtension
interface Child {
  val screen: Screen
  val session: Session
  val lazySession: Lazy<Session>
  val detail: Detail
  val detailProvider: Provider<Detail>
}

@DependencyGraph(AppScope::class)
interface Parent {
  val child: Child
}

/** Only State can use a value getter. A factory captures Account through a plain parameter. */
fun box(): String {
  val parent = createGraph<Parent>()
  val fields = parent.javaClass.declaredFields
  assertTrue(fields.any { it.type == State::class.java })
  assertFalse(fields.any { it.type == Session::class.java || it.type == Account::class.java })

  val child = parent.child
  val screen = child.screen
  assertSame(screen.state, parent.child.screen.state)
  assertFalse(child.lazySession.isInitialized())
  assertSame<Any>(screen.session, child.lazySession)
  assertSame(child.session, screen.session())
  assertSame(child.detail.account, child.detailProvider().account)
  return "OK"
}
