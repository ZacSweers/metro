var calls = 0

data class Request(val id: Int, val label: String)

@BindingContainer
object RequestBindings {
  @Provides fun nextId(): Int = ++calls

  @Provides fun create(id: Int, label: String = "request-$id"): Request = Request(id, label)
}

@DependencyGraph(bindingContainers = [RequestBindings::class])
interface AppGraph {
  val requests: Provider<Request>
}

@DependencyGraph(bindingContainers = [RequestBindings::class])
interface NamedGraph {
  val requests: Provider<Request>

  @Provides fun label(): String = "manual"
}

fun box(): String {
  calls = 0
  val requests = createGraph<AppGraph>().requests
  assertEquals(0, calls)

  // The default must use the ID passed to this call, even when the provider is unscoped.
  assertEquals(Request(1, "request-1"), requests())
  assertEquals(Request(2, "request-2"), requests())
  assertEquals(Request(3, "manual"), createGraph<NamedGraph>().requests())
  assertEquals(3, calls)
  return "OK"
}
