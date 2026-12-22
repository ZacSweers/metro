interface Handler

@Inject class Dependency

@Inject class RealHandler(val dependency: Dependency) : Handler

@Inject class Consumer(val handler: RealHandler)

@DependencyGraph
interface Parent {
  val handler: RealHandler
  val consumer: Consumer
  val child: Child
}

@GraphExtension
interface Child {
  val handlers: Map<String, Provider<Handler>>

  @Binds @IntoMap @StringKey("handler") val RealHandler.handler: Handler
}

fun box(): String {
  val child = createGraph<Parent>().child
  val first = child.handlers
  val second = child.handlers
  assertNotSame(first, second)
  val provider = first.getValue("handler")
  assertSame(provider, second.getValue("handler"))
  assertNotSame(provider(), provider())
  return "OK"
}
