// MODULE: lib
class Created(val label: String)
class Fetched(val label: String)
class Instance(val label: String)

@BindingContainer
object Helpers {
  // The factory holds two providers, but the value helper takes three arguments.
  @Provides
  fun create(id: Int, label: String = id.toString(), next: Int): Created = Created("$label/$next")

  @Provides fun get(id: Int, label: String = id.toString()): Fetched = Fetched(label)
  @Provides fun newInstance(id: Int, label: String = id.toString()): Instance = Instance(label)
}

// MODULE: main(lib)
// ENABLE_KLIB_PARAMS_CHECK
// PATCH_KLIB_PARAMS: false
@DependencyGraph(bindingContainers = [Helpers::class])
interface Graph {
  val created: Provider<Created>
  val fetched: Provider<Fetched>
  val instance: Provider<Instance>

  @Provides fun next(): Int = ++calls
}

var calls = 0

fun box(): String {
  calls = 0
  val graph = createGraph<Graph>()
  assertEquals("1/2", graph.created().label)
  assertEquals("3", graph.fetched().label)
  assertEquals("4", graph.instance().label)
  return "OK"
}
