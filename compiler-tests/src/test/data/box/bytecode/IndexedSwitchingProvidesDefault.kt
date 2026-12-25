// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Input
class Output(val input: Input)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides @SingleIn(AppScope::class)
  fun provideOutput(input: Input): Output = Output(input)

  val output: Output
  val input: Input
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.output, graph.output)
  assertNotSame(graph.output.input, graph.input)
  return "OK"
}

// The unscoped input keeps its provider field even though the switch passes it by value.
// @AppGraph$Impl.class:
// 2 final Ldev/zacsweers/metro/Provider;
