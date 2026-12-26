// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Config
@Inject class Client(val config: Config)
@Inject class Service(val client: Client)
@Inject class Input(val service: Service) : Api
interface Api
class Left(val input: Input)
class Right(val input: Api)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Binds val Input.bindApi: Api

  @Provides @SingleIn(AppScope::class)
  fun left(input: Input): Left = Left(input)

  @Provides @SingleIn(AppScope::class)
  fun right(input: Api): Right = Right(input)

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

// The concrete type and its alias share one getter.
// @AppGraph$Impl.class:
// 1 NEW Input
// 1 NEW Config
// 2 final Ldev/zacsweers/metro/Provider;
// @AppGraph$Impl$SwitchingProvider.class:
// 2 INVOKESTATIC AppGraph\$Impl\.access\$getInput
// 0 NEW Input
