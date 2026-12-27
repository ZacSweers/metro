// METRO_JVM_ONLY
// CACHE_JVM_SCOPED_VALUES
// ENABLE_SWITCHING_PROVIDERS: false

import java.lang.reflect.Modifier

private var creations = 0
private var comparisons = 0
private var onCreate: () -> Unit = {}

/** Only the outer call consumes the hook. A nested call can publish a distinct, equal object. */
@Inject
@SingleIn(AppScope::class)
class State {
  private val number = ++creations

  init {
    val hook = onCreate
    onCreate = {}
    hook()
  }

  override fun equals(other: Any?): Boolean {
    comparisons++
    return other is State
  }

  override fun hashCode(): Int = 0

  override fun toString(): String = "state$number"
}

@DependencyGraph(AppScope::class)
interface Graph {
  val state: State
}

/** Fail if the compiler silently fell back to the existing provider. */
private fun graph(): Graph {
  val graph = createGraph<Graph>()
  val fields = graph.javaClass.declaredFields
  val slot = fields.single { it.type == State::class.java }
  val lock = fields.single { it.type == Any::class.java }
  check(Modifier.isPrivate(slot.modifiers) && Modifier.isVolatile(slot.modifiers))
  check(Modifier.isPrivate(lock.modifiers) && Modifier.isFinal(lock.modifiers))
  return graph
}

/** A recursive winner survives a failed outer call, even when all instances compare equal. */
fun box(): String {
  val recursive = graph()
  lateinit var winner: State
  onCreate = { winner = recursive.state }
  val conflict = runCatching { recursive.state }.exceptionOrNull()
  check(conflict is IllegalStateException) { "Expected an identity conflict, got $conflict" }
  check(
    conflict.message ==
      "Scoped provider was invoked recursively returning different results: state2 & state1. This is likely due to a circular dependency."
  )
  check(comparisons == 0 && creations == 2)
  check(recursive.state === winner)

  val retry = graph()
  val failure = IllegalArgumentException("retry")
  onCreate = { throw failure }
  check(runCatching { retry.state }.exceptionOrNull() === failure)
  check(retry.state === retry.state)
  check(creations == 4)

  val throwing = graph()
  onCreate = {
    winner = throwing.state
    throw failure
  }
  check(runCatching { throwing.state }.exceptionOrNull() === failure)
  check(throwing.state === winner)
  check(comparisons == 0 && creations == 6)
  return "OK"
}
