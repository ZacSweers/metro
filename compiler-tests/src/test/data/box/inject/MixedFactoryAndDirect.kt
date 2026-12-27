// METRO_JVM_ONLY
// MAX_INLINE_BINDING_SIZE: 2

@Inject class Seed
@Inject class Branch(val seed: Seed)
interface Api { val branch: Branch }
@Inject class Shared(override val branch: Branch) : Api

// A member injection forces this consumer to request a provider from the graph.
@Inject class FactoryRead(val shared: Api) {
  var calls = 0
  @Inject fun recordInjection() { calls++ }
}

// Metro sorts dependency keys. The direct reader sorts on either side of FactoryRead.
@Inject class DirectRead(val shared: Shared)
@Inject class ValueRead(val shared: Shared)
@Inject class FactoryFirst(val factory: FactoryRead, val direct: DirectRead)
@Inject class DirectFirst(val direct: ValueRead, val factory: FactoryRead)

interface Bindings { @Binds val Shared.api: Api }
@DependencyGraph interface First : Bindings { val root: FactoryFirst }
@DependencyGraph interface Last : Bindings { val root: DirectFirst }

// The shared getter still emits its argument directly and must split it in either visit order.
fun box(): String {
  val first = createGraph<First>()
  val last = createGraph<Last>()
  for (graph in listOf<Any>(first, last)) {
    assertTrue(graph.javaClass.declaredMethods.any { it.returnType == Branch::class.java })
  }
  val a = first.root
  val b = last.root
  assertEquals(1, a.factory.calls)
  assertEquals(1, b.factory.calls)
  assertNotSame(a.direct.shared.branch, a.factory.shared.branch)
  assertNotSame(b.direct.shared.branch, b.factory.shared.branch)
  assertNotSame(a.direct.shared, first.root.direct.shared)
  assertNotSame(b.direct.shared, last.root.direct.shared)
  return "OK"
}
