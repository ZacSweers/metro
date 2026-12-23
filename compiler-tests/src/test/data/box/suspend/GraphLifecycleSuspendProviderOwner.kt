// ENABLE_SUSPEND_PROVIDERS

private val closed = mutableListOf<Child>()

@GraphExtension
interface Child : SuspendCloseableGraph {
  @OnGraphClose suspend fun stop() { closed += this }
}

@GraphExtension
interface Reader : SuspendCloseableGraph {
  val sibling: SuspendProvider<Child>
  val nested: Nested
}

@GraphExtension
interface Nested : SuspendCloseableGraph {
  val sibling: suspend () -> Child
}

@DependencyGraph
interface Parent : SuspendCloseableGraph {
  val child: Child
  val reader: Reader
}

fun box(): String = runBlocking {
  val parent = createGraph<Parent>()
  val reader = parent.reader
  val provider = reader.sibling
  val function = reader.nested.sibling
  val first = provider()
  val second = function()
  assertNotSame(first, second)

  // Both creators belong to the parent. Closing the reader leaves its siblings open.
  reader.close()
  assertTrue(closed.isEmpty())
  val third = provider()
  assertNotSame(first, third)

  parent.close()
  assertEquals(3, closed.size)
  assertEquals(setOf(first, second, third), closed.toSet())
  assertFailsWith<IllegalStateException> { function() }
  "OK"
}
