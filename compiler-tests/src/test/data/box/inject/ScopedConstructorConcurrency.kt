// METRO_JVM_ONLY
// CACHE_JVM_SCOPED_VALUES
// ENABLE_SWITCHING_PROVIDERS: false

import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

private val calls = AtomicInteger()
private lateinit var owner: Graph

@Inject @SingleIn(AppScope::class)
class State {
  val marker = calls.incrementAndGet()

  init {
    check(!Thread.holdsLock(owner))
  }
}

@Inject @SingleIn(AppScope::class) class Peer

@DependencyGraph(AppScope::class)
interface Graph {
  val state: State
  val peer: Peer
}

/** Two unrelated bindings must have distinct monitors, including while the first is cold. */
fun box(): String {
  owner = createGraph<Graph>()
  val locks = owner.javaClass.declaredFields.filter { it.type == Any::class.java }
  assertEquals(2, locks.size)
  locks.forEach { it.isAccessible = true }
  assertNotSame(locks[0].get(owner), locks[1].get(owner))

  val pool = Executors.newFixedThreadPool(4)
  val start = CyclicBarrier(4)
  try {
    val readers = List(4) {
      pool.submit<State> {
        start.await()
        owner.state
      }
    }
    for (reader in readers) {
      val winner = reader.get()
      assertEquals(1, winner.marker)
      assertSame(winner, owner.state)
    }
    assertEquals(1, calls.get())
  } finally {
    pool.shutdownNow()
  }
  return "OK"
}
