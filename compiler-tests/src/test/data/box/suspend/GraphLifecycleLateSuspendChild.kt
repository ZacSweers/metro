// ENABLE_SUSPEND_PROVIDERS

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine

private val events = mutableListOf<String>()
private var pending: Continuation<Unit>? = null

interface Hooks : SuspendCloseableGraph {
  @OnGraphInit fun start(parent: Parent) {
    events += "start"
    runBlocking { parent.close() }
  }

  @OnGraphClose suspend fun stop() {
    events += "closing"
    suspendCoroutine<Unit> { pending = it }
    events += "closed"
    error("cleanup failed")
  }
}

@GraphExtension interface DirectChild : Hooks

@GraphExtension interface Child : Hooks {
  @GraphExtension.Factory fun interface Factory { suspend fun create(): Child }
}

@DependencyGraph
interface Parent : SuspendCloseableGraph, Child.Factory {
  val factory: Child.Factory
  val child: DirectChild
  suspend fun direct(): DirectChild
}

fun box(): String {
  checkCleanup { createGraph<Parent>().factory.create() }
  checkCleanup { createGraph<Parent>().create() }

  checkCleanup { createGraph<Parent>().direct() }

  // A synchronous creator can't await cleanup.
  events.clear()
  assertFailsWith<IllegalStateException> { createGraph<Parent>().child }
  assertEquals(listOf("start"), events)
  return "OK"
}

/** The creator reports rejection only after the child has finished closing. */
private fun checkCleanup(create: suspend () -> Hooks) {
  events.clear()
  var result: Result<Hooks>? = null
  create.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })

  assertNull(result)
  assertEquals(listOf("start", "closing"), events)
  assertNotNull(pending).resume(Unit)
  pending = null

  val failure = assertIs<IllegalStateException>(assertNotNull(result).exceptionOrNull())
  assertEquals("cleanup failed", failure.suppressedExceptions.single().message)
  assertEquals(listOf("start", "closing", "closed"), events)
}
