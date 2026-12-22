// ENABLE_DAGGER_INTEROP

import javax.inject.Provider

@Inject class Dependency

@DependencyGraph
interface Graph {
  val items: Map<String, Provider<Dependency>>

  @Provides @IntoMap @StringKey("item") fun item(dep: Dependency): Dependency = dep
}

fun box(): String {
  val graph = createGraph<Graph>()
  val first = graph.items
  val second = graph.items
  assertNotSame(first, second)
  val provider = first.getValue("item")
  assertSame(provider, second.getValue("item"))
  assertNotSame(provider.get(), provider.get())
  return "OK"
}
