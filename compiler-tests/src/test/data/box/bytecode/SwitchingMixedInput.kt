// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Input
class Left(val input: Input)
class Right(val input: Provider<Input>)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides @SingleIn(AppScope::class)
  fun left(input: Input): Left = Left(input)

  @Provides @SingleIn(AppScope::class)
  fun right(input: Provider<Input>): Right = Right(input)

  val left: Left
  val right: Right
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.left, graph.left)
  assertSame(graph.right, graph.right)
  val provider = graph.right.input
  assertNotSame(graph.left.input, provider())
  assertNotSame(provider(), provider())
  return "OK"
}

// @AppGraph$Impl.class:
// 3 final Ldev/zacsweers/metro/Provider;
// @AppGraph$Impl$SwitchingProvider.class:
// 1 INVOKEINTERFACE dev/zacsweers/metro/Provider\.invoke
