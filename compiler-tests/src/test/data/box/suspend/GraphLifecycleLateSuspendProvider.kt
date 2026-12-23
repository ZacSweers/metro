// ENABLE_SUSPEND_PROVIDERS

private val events = mutableListOf<String>()

interface Api

@GraphExtension
interface Child : SuspendCloseableGraph, Api {
  @OnGraphInit fun start(parent: Parent) {
    events += "started"
    runBlocking { parent.close() }
  }

  @OnGraphClose suspend fun stop() {
    events += "closed"
    error("closing")
  }
}

@Inject class Consumer(val child: SuspendProvider<Child>)

@GraphExtension
interface Reader {
  val sibling: suspend () -> Child
  suspend fun alias(): Api
}

@DependencyGraph
interface Parent : SuspendCloseableGraph {
  val child: Child
  val async: SuspendProvider<Child>
  val sync: Provider<Child>
  val consumer: Consumer
  val reader: Reader

  @Binds val Child.asApi: Api
  val direct: Api
  suspend fun alias(): Api
}

fun box(): String = runBlocking {
  val provider = createGraph<Parent>().async
  checkCleanup { provider() }

  val consumer = createGraph<Parent>().consumer
  checkCleanup { consumer.child() }

  val sibling = createGraph<Parent>().reader.sibling
  checkCleanup { sibling() }
  checkCleanup { createGraph<Parent>().reader.alias() }
  checkCleanup { createGraph<Parent>().alias() }

  // A synchronous creator of the same child has nowhere to await cleanup.
  assertFailsWith<IllegalStateException> { createGraph<Parent>().sync() }
  assertFailsWith<IllegalStateException> { createGraph<Parent>().direct }
  assertEquals(listOf("started", "started"), events)
  "OK"
}

/** Getting a suspend provider leaves the child uninitialized until the first invocation. */
private suspend fun checkCleanup(create: suspend () -> Api) {
  assertEquals(emptyList(), events)
  val rejected = assertFailsWith<IllegalStateException> { create() }
  assertEquals(listOf("started", "closed"), events)
  assertEquals("closing", rejected.suppressedExceptions.single().message)
  events.clear()
}
