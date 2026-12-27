// METRO_JVM_ONLY
// CACHE_JVM_SCOPED_VALUES
// ENABLE_SWITCHING_PROVIDERS: false

class Input {
  var onRead: () -> Unit = {}
}

/** Reenter the same owner once during construction. */
@Inject @SingleIn(AppScope::class)
class Service(val input: Input) {
  init {
    val hook = input.onRead
    input.onRead = {}
    hook()
  }
}

@DependencyGraph(AppScope::class)
interface Graph {
  val service: Service

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides input: Input): Graph
  }
}

/** Graphs with identical inputs need distinct monitors. A nested success releases only its own. */
fun box(): String {
  val factory = createGraphFactory<Graph.Factory>()
  val input = Input()
  val first = factory.create(input)
  val second = factory.create(input)
  val field = first.javaClass.declaredFields.single { it.type.name.endsWith("Service\$MetroFactory") }
  field.isAccessible = true
  val lock = checkNotNull(field.get(first))
  val otherLock = checkNotNull(field.get(second))
  assertNotSame(lock, otherLock)

  lateinit var nested: Service
  input.onRead = {
    check(Thread.holdsLock(lock))
    nested = first.service
    assertNull(field.get(first))
  }
  val conflict = runCatching { first.service }.exceptionOrNull()
  check(conflict is IllegalStateException)
  assertSame(nested, first.service)
  assertNull(field.get(first))
  assertSame(otherLock, field.get(second))

  val failure = IllegalArgumentException()
  input.onRead = {
    nested = second.service
    throw failure
  }
  assertSame(failure, runCatching { second.service }.exceptionOrNull())
  assertSame(nested, second.service)
  assertNotSame(first.service, second.service)
  assertNull(field.get(second))
  return "OK"
}
