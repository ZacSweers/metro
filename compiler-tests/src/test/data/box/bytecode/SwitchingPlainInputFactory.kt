// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Config
@Inject class Member
@Inject class Input(val config: Config) {
  @Inject lateinit var member: Member
}
class Left(val input: Input)
class Right(val input: Input)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides @SingleIn(AppScope::class)
  fun left(input: Input): Left = Left(input)

  @Provides @SingleIn(AppScope::class)
  fun right(input: Input): Right = Right(input)

  val config: Config
  val left: Left
  val right: Right
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.left, graph.left)
  assertSame(graph.right, graph.right)
  assertNotSame(graph.left.input, graph.right.input)
  assertNotSame(graph.left.input.member, graph.right.input.member)
  assertNotSame(graph.config, graph.left.input.config)
  return "OK"
}

// Input's factory takes a provider for Config even though its constructor takes a value.
// @AppGraph$Impl.class:
// 1 final Ldev/zacsweers/metro/Provider; configProvider
// 0 final Ldev/zacsweers/metro/Provider; inputProvider
// 1 INVOKE.*Input\$MetroFactory.*\.create
