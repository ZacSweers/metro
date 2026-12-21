// MODULE: lib
interface First
interface Second

const val HIGH_PRIORITY = 10

@Inject
@ContributesBinding(AppScope::class, binding = binding<First>())
@ContributesBinding(AppScope::class, binding = binding<Second>(), priority = HIGH_PRIORITY)
class SharedService : First, Second

// MODULE: main(lib)
@Inject
@ContributesBinding(AppScope::class, priority = 1)
class FirstService : First

@Inject
@ContributesBinding(AppScope::class, priority = 1)
class SecondService : Second

@DependencyGraph(AppScope::class)
interface AppGraph {
  val first: First
  val second: Second
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertIs<FirstService>(graph.first)
  assertIs<SharedService>(graph.second)
  return "OK"
}
