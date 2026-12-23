// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// STATEMENTS_PER_INIT_FUN: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

class Immediate<T>(val owner: Graph<T>)
class Deferred<T>(val owner: Graph<T>)

@DependencyGraph
interface Graph<T> {
  val immediate: Provider<Immediate<T>>
  val deferred: SuspendProvider<Deferred<T>>

  @Provides fun provideImmediate(): Immediate<T> = Immediate(this)
  @Provides suspend fun provideDeferred(): Deferred<T> = Deferred(this)
}

// FILE: Test.kt

fun box(): String {
  val immediate = createGraph<Graph<String>>().immediate
  val deferred = createGraph<Graph<Int>>().deferred
  val first = immediate()
  assertNotSame(first, immediate())
  assertSame(immediate, first.owner.immediate)

  return runBlocking {
    val second = deferred()
    assertNotSame(second, deferred())
    assertSame(deferred, second.owner.deferred)
    "OK"
  }
}

// Each provider kind has only one binding in this graph.
// @Graph$Impl$SwitchingProvider.class:
// 1 GETFIELD .*\.graph
// 0 I id
// 0 Unexpected SwitchingProvider id
// @Graph$Impl$SwitchingSuspendProvider.class:
// 1 GETFIELD .*\.graph
// 0 I id
// 0 Unexpected SwitchingSuspendProvider id
