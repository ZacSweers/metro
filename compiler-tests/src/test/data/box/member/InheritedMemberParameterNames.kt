// GENERATE_CLASSES_IN_IR: false

@HasMemberInjections
open class Parent {
  val values = mutableListOf<Any>()

  @Inject fun add(value: Int) {
    values += value
  }
}

@Inject
class Child(val value: String) : Parent() {
  @Inject fun add(value: Boolean) {
    values += value
  }
}

@DependencyGraph
interface AppGraph {
  val child: Child
  val injector: MembersInjector<Child>

  @Provides fun text(): String = "constructor"
  @Provides fun number(): Int = 1
  @Provides fun flag(): Boolean = true
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val child = graph.child
  assertEquals("constructor", child.value)
  assertEquals(listOf<Any>(1, true), child.values)

  val supplied = Child("caller")
  graph.injector.injectMembers(supplied)
  assertEquals(listOf<Any>(1, true), supplied.values)
  return "OK"
}
