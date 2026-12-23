@Inject class Dependency

class Handler(val dependency: Dependency)

@BindingContainer
object Bindings {
  @Provides @IntoMap @StringKey("parent") fun parent(dep: Dependency): Handler = Handler(dep)
}

@DependencyGraph(bindingContainers = [Bindings::class])
interface Parent {
  val handlers: Map<String, Handler>
  val child: Child
}

@GraphExtension
interface Child {
  val handlers: Map<String, Provider<Handler>>

  @Provides @IntoMap @StringKey("child") fun child(dep: Dependency): Handler = Handler(dep)
}

fun box(): String {
  val child = createGraph<Parent>().child
  val first = child.handlers
  val second = child.handlers
  assertNotSame(first, second)
  for (key in listOf("parent", "child")) {
    val provider = first.getValue(key)
    assertSame(provider, second.getValue(key))
    assertNotSame(provider(), provider())
  }
  return "OK"
}
