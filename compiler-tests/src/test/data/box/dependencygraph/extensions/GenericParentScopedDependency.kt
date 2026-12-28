@Inject @SingleIn(AppScope::class) class Session

@DependencyGraph(AppScope::class)
interface Parent<T> {
  val child: Child
}

@GraphExtension
interface Child {
  val session: Session
}

fun box(): String {
  // The first request comes from a child. The parent still owns the session.
  val parent = createGraph<Parent<String>>()
  val first = parent.child
  val second = parent.child
  assertNotSame(first, second)
  assertSame(first.session, second.session)
  assertNotSame(first.session, createGraph<Parent<String>>().child.session)
  return "OK"
}
