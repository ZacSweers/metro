// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// The app passes a named value to a library function used in a set and an enum-keyed map.

// MODULE: lib
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// FILE: Senders.kt
package senders

enum class Channel { NOTES }

@MapKey
@Target(AnnotationTarget.FUNCTION)
annotation class ChannelKey(val value: Channel)

interface Sender<T> {
  val label: String
}

class NoteSender(override val label: String) : Sender<String>

@ChannelKey(Channel.NOTES)
@ContributesIntoSet(AppScope::class, binding = binding<Sender<*>>())
@ContributesIntoMap(AppScope::class, binding = binding<Sender<String>>())
fun notesSender(@Named("notes") label: String): NoteSender = NoteSender(label)

// MODULE: main(lib)
// FILE: Main.kt
import senders.Channel
import senders.Sender

@DependencyGraph(AppScope::class)
interface Graph {
  val senders: Map<Channel, Sender<String>>
  val entries: Set<Sender<*>>

  @Provides @Named("notes") val label: String get() = "OK"
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals("OK", graph.senders.getValue(Channel.NOTES).label)
  return graph.entries.single().label
}
