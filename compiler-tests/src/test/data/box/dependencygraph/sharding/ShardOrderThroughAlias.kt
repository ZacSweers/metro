// METRO_JVM_ONLY
// ENABLE_DAGGER_INTEROP
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2

interface Service

@SingleIn(AppScope::class) @Inject class First
@SingleIn(AppScope::class) @Inject class Second(val first: First) : Service
@SingleIn(AppScope::class) @Inject class Third(val service: Service)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val second: javax.inject.Provider<Second>
  val third: Third

  @Binds val Second.service: Service
}

fun box(): String {
  val graph = createGraph<AppGraph>()

  // Third needs Second's provider even though the alias has no field of its own.
  assertSame(graph.second.get(), graph.third.service)
  return "OK"
}
