// METRO_JVM_ONLY
// CACHE_JVM_SCOPED_VALUES
// ENABLE_SWITCHING_PROVIDERS: false

// Leave too little JVM name space for a nested extension.
class Outer長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前名Aa {
  @DependencyGraph(AppScope::class)
  interface Root : RootAccessors
}

typealias FirstRoot = Outer長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前長い名前名Aa.Root

@Inject @SingleIn(AppScope::class) class State

interface RootAccessors {
  val state: State
  val child: Child
}

@GraphExtension
interface Child {
  val state: Provider<State>
}

fun box(): String {
  val root = createGraph<FirstRoot>()
  val child = root.child
  assertNull(child.javaClass.enclosingClass)
  assertSame(root.state, child.state())
  return "OK"
}
