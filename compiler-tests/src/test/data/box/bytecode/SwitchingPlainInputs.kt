// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Input
class Left(val input: Input)
class Right(val input: Input)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides @SingleIn(AppScope::class)
  fun left(input: Input): Left = Left(input)

  @Provides @SingleIn(AppScope::class)
  fun right(input: Input): Right = Right(input)

  val left: Left
  val right: Right
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.left, graph.left)
  assertSame(graph.right, graph.right)
  assertNotSame(graph.left.input, graph.right.input)
  return "OK"
}

// @AppGraph$Impl.class:
// 2 final Ldev/zacsweers/metro/Provider;
// @AppGraph$Impl$SwitchingProvider.class:
// 2 NEW Input
// 0 INVOKEINTERFACE dev/zacsweers/metro/Provider\.invoke
