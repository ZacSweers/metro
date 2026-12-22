interface Handler

class RealHandler : Handler

@DependencyGraph
interface Parent {
  val child: Child

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Provides handler: RealHandler): Parent
  }
}

@GraphExtension
interface Child {
  val handlers: Map<String, Provider<Handler>>

  @Binds @IntoMap @StringKey("handler") val RealHandler.handler: Handler
}

fun box(): String {
  val handler = RealHandler()
  val child = createGraphFactory<Parent.Factory>().create(handler).child
  val provider = child.handlers.getValue("handler")
  assertSame(provider, child.handlers.getValue("handler"))
  assertSame(handler, provider())
  return "OK"
}
