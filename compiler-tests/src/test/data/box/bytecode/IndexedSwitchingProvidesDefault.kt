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

// Only Output needs a provider field. The switch passes Input by value.
// @AppGraph$Impl.class:
// 1 final Ldev/zacsweers/metro/Provider;
