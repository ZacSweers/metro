// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// Even with the same scope name, First gets only senders and Second gets only receivers.

// MODULE: lib
object First { class Scope }
object Second { class Scope }

interface Sender
interface Receiver
class Both : Sender, Receiver

@ContributesIntoSet(First.Scope::class, binding<Sender>())
@ContributesIntoSet(Second.Scope::class, binding<Receiver>())
fun createBoth(): Both = Both()

// MODULE: main(lib)
@DependencyGraph(First.Scope::class)
interface FirstGraph {
  val senders: Set<Sender>
  @Multibinds(allowEmpty = true) val receivers: Set<Receiver>
}

@DependencyGraph(Second.Scope::class)
interface SecondGraph {
  @Multibinds(allowEmpty = true) val senders: Set<Sender>
  val receivers: Set<Receiver>
}

fun box(): String {
  val first = createGraph<FirstGraph>()
  assertEquals(1, first.senders.size)
  assertTrue(first.receivers.isEmpty())

  val second = createGraph<SecondGraph>()
  assertTrue(second.senders.isEmpty())
  assertEquals(1, second.receivers.size)
  return "OK"
}
