// METRO_JVM_ONLY
// CACHE_JVM_SCOPED_VALUES
// ENABLE_SWITCHING_PROVIDERS: false

import java.lang.reflect.Modifier

class Input(val generation: Int)

interface Inputs {
  val input: Provider<Input>
}

/** The service keeps only the generation number. */
@Inject @SingleIn(AppScope::class) class Service(input: Input) {
  val generation = input.generation
}

@DependencyGraph(AppScope::class)
interface Graph {
  val service: Service

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes inputs: Inputs): Graph
  }
}

/** A failed invocation must retry the provider captured during graph creation. */
fun box(): String {
  lateinit var monitor: Any
  var captures = 0
  var calls = 0
  val retry = IllegalStateException("retry")
  val inputs = object : Inputs {
    override val input: Provider<Input>
      get() {
        val generation = ++captures
        return Provider {
          check(Thread.holdsLock(monitor))
          calls++
          if (calls == 1) {
            throw retry
          }
          Input(generation)
        }
      }
  }

  val graph = createGraphFactory<Graph.Factory>().create(inputs)
  val field = graph.javaClass.declaredFields.single { it.type.name.endsWith("Service\$MetroFactory") }
  check(Modifier.isPrivate(field.modifiers) && Modifier.isVolatile(field.modifiers))
  field.isAccessible = true
  monitor = checkNotNull(field.get(graph))
  check(captures == 1 && calls == 0)
  check(runCatching { graph.service }.exceptionOrNull() === retry)
  check(captures == 1 && calls == 1)
  check(field.get(graph) === monitor)
  val service = graph.service
  check(field.get(graph) == null)
  check(service.generation == 1)
  check(service === graph.service)
  check(captures == 1 && calls == 2)
  return "OK"
}
