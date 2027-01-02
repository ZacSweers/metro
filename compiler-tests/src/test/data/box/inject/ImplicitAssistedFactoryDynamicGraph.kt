// A dynamic graph replaces a target's dependency.
interface Greeter {
  val greeting: String
}

class RealGreeter : Greeter {
  override val greeting: String = "real"
}

class FakeGreeter : Greeter {
  override val greeting: String = "fake"
}

@AssistedInject
class GreetingScreen(val greeter: Greeter, @Assisted val name: String)

@DependencyGraph
interface AppGraph {
  fun createScreen(name: String): GreetingScreen

  @Provides fun provideGreeter(): Greeter = RealGreeter()
}

@BindingContainer
object FakeBindings {
  @Provides fun provideGreeter(): Greeter = FakeGreeter()
}

fun box(): String {
  assertEquals("real", createGraph<AppGraph>().createScreen("a").greeter.greeting)
  val dynamic = createDynamicGraph<AppGraph>(FakeBindings)
  val screen = dynamic.createScreen("b")
  assertEquals("fake", screen.greeter.greeting)
  assertEquals("b", screen.name)
  return "OK"
}
