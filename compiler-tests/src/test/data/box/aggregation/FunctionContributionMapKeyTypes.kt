// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// The maps use the explicit class in @ClassKey and the full @Route annotation as keys.

import kotlin.reflect.KClass

@MapKey(unwrapValue = false)
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.TYPE)
annotation class Route(val name: String, val id: Int)

@ContributesIntoMap(AppScope::class)
@Route("notes", 1)
fun firstRoute(): String = "one"

@ContributesIntoMap(AppScope::class, binding = binding<@Route("notes", 2) String>())
fun secondRoute(): String = "two"

class Note

@ClassKey(value = Note::class)
@ContributesIntoMap(AppScope::class)
fun notesSender(label: String): CharSequence = label

@DependencyGraph(AppScope::class)
interface Graph {
  val senders: Map<KClass<*>, CharSequence>
  val routes: Map<Route, String>

  @Provides val label: String get() = "OK"
}

fun box(): String {
  val graph = createGraph<Graph>()
  val expected = mapOf(Route("notes", 1) to "one", Route("notes", 2) to "two")
  assertEquals(expected, graph.routes)
  return graph.senders.getValue(Note::class).toString()
}
