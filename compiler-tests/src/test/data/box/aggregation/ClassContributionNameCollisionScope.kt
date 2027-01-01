// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: lib
object First { class Scope }
object Second { class Scope }

interface Sender
interface Receiver

@ContributesIntoSet(First.Scope::class, binding<Sender>())
@ContributesIntoSet(Second.Scope::class, binding<Receiver>())
@Inject class Both : Sender, Receiver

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
