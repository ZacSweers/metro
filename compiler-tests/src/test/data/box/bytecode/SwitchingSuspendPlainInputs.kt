// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Input
class Left(val input: Input)
class Right(val input: Input)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides @SingleIn(AppScope::class)
  suspend fun left(input: Input): Left {
    kotlinx.coroutines.yield()
    return Left(input)
  }

  @Provides @SingleIn(AppScope::class)
  suspend fun right(input: Input): Right {
    kotlinx.coroutines.yield()
    return Right(input)
  }

  suspend fun left(): Left
  suspend fun right(): Right
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  assertSame(graph.left(), graph.left())
  assertSame(graph.right(), graph.right())
  assertNotSame(graph.left().input, graph.right().input)
  "OK"
}

// @AppGraph$Impl.class:
// 0 final Ldev/zacsweers/metro/Provider;
// @AppGraph$Impl$SwitchingSuspendProvider.class:
// 2 NEW Input
// 0 INVOKEINTERFACE dev/zacsweers/metro/Provider\.invoke
