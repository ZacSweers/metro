// METRO_JVM_ONLY
// CACHE_JVM_SCOPED_VALUES
// ENABLE_SWITCHING_PROVIDERS: false
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

var calls = 0

@Inject @SingleIn(AppScope::class) class State {
  init {
    calls++
  }
}

@Inject class Screen(val state: State)

@GraphExtension
interface Child {
  val screen: Screen
}

@DependencyGraph(AppScope::class)
interface Parent {
  val child: Child
}

// FILE: Test.kt

/** A reservation from a child that only reads the value needs no provider object. */
fun box(): String {
  val parent = createGraph<Parent>()
  val first = parent.child
  val second = parent.child
  assertEquals(0, calls)
  assertSame(first.screen.state, second.screen.state)
  assertEquals(1, calls)
  assertNotSame(first.screen.state, createGraph<Parent>().child.screen.state)
  return "OK"
}

// @Parent$Impl.class:
// 0 dev/zacsweers/metro/internal/DoubleCheck
// 0 State\$MetroFactory
// 1 private final synthetic Ljava/lang/Object;
// 1 private volatile synthetic LState;
// 1 MONITORENTER
// 2 MONITOREXIT
// 1 NEW State
// 0 java/lang/invoke/LambdaMetafactory
// 0 kotlin/jvm/functions/Function[01]
// 0 INVOKESTATIC dev/zacsweers/metro/internal/ScopedConstructorKt
// 1 INVOKESTATIC dev/zacsweers/metro/internal/BaseDoubleCheckKt\.reentrantCheck
// 0 INVOKESTATIC dev/zacsweers/metro/internal/BaseDoubleCheckKt\.access
// 0 Scoped provider was invoked recursively
// 0 INVOKESTATIC kotlin/StandardKt.synchronized
