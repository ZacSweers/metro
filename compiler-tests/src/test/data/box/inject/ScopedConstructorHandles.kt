// METRO_JVM_ONLY
// CACHE_JVM_SCOPED_VALUES
// ENABLE_SWITCHING_PROVIDERS: false

@Inject @SingleIn(AppScope::class) class State

@Inject class Target(val state: State) {
  @Inject lateinit var injected: State
}

@GraphExtension
interface Child {
  val provider: Provider<State>
  val lazy: Lazy<State>
}

@GraphExtension
interface Intermediate {
  val child: Child
}

@DependencyGraph(AppScope::class)
interface Parent {
  val state: State
  val child: Child
}

@DependencyGraph(AppScope::class)
interface Ancestor {
  val state: State
  val intermediate: Intermediate
}

@DependencyGraph(AppScope::class)
interface Local {
  val provider: Provider<State>
  val child: ValueChild
}

@GraphExtension
interface ValueChild {
  val state: State
}

@DependencyGraph(AppScope::class)
interface Indirect {
  val state: State
  val target: Target
}

/** Handle identity must survive both child reservations and indirect factory reads. */
fun box(): String {
  val parent = createGraph<Parent>()
  val child = parent.child
  assertFalse(child.lazy.isInitialized())
  assertSame<Any>(child.provider, child.lazy)
  assertSame(parent.state, child.provider())

  val ancestor = createGraph<Ancestor>()
  val grandchild = ancestor.intermediate.child
  assertSame<Any>(grandchild.provider, grandchild.lazy)
  assertSame(ancestor.state, grandchild.lazy.value)

  val local = createGraph<Local>()
  assertSame(local.provider(), local.child.state)
  assertSame(local.provider, local.provider)

  val indirect = createGraph<Indirect>()
  assertTrue(indirect.javaClass.declaredFields.none { it.type == State::class.java })
  assertSame(indirect.state, indirect.target.state)
  assertSame(indirect.state, indirect.target.injected)
  return "OK"
}
