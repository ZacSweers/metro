abstract class ChildScope

@Inject @SingleIn(ChildScope::class) class Seed<U>

@Inject @SingleIn(AppScope::class) class Session

class Service(val seed: Any, val session: Session)

@DependencyGraph(AppScope::class)
interface ParentGraph<T> {
  val session: Session
  val child: ChildGraph<String>
}

@GraphExtension(ChildScope::class)
interface ChildGraph<U> {
  val seed: Seed<U>
  val service: Service

  @Provides @SingleIn(ChildScope::class)
  fun provideService(seed: Seed<U>, session: Session): Service = Service(seed, session)
}

fun box(): String {
  // Each child owns its specialized seed and service. Only the parent session is shared.
  val parent = createGraph<ParentGraph<Int>>()
  val first = parent.child
  val second = parent.child
  assertSame(first.service, first.service)
  assertSame(first.seed, first.service.seed)
  assertSame(second.seed, second.service.seed)
  assertNotSame(first.seed, second.seed)
  assertNotSame(first.service, second.service)
  assertSame(parent.session, first.service.session)
  assertSame(parent.session, second.service.session)
  assertNotSame(parent.session, createGraph<ParentGraph<Int>>().child.service.session)
  return "OK"
}
