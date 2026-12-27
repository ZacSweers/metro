// METRO_JVM_ONLY
// CACHE_JVM_SCOPED_VALUES
// ENABLE_SWITCHING_PROVIDERS: false
// STATEMENTS_PER_INIT_FUN: 1

@Inject @SingleIn(AppScope::class) class Input
@Inject @SingleIn(AppScope::class) class Service(val input: Input)

@DependencyGraph(AppScope::class)
interface Graph {
  val input: Input
  val service: Service
}

/** A field initializer would capture a null provider before the generated init methods run. */
fun box(): String {
  val graph = createGraph<Graph>()
  check(graph.javaClass.declaredFields.none { it.type == Service::class.java })
  assertSame(graph.service.input, graph.input)
  assertSame(graph.service, graph.service)
  return "OK"
}
