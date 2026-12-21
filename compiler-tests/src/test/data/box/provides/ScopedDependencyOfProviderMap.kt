// https://github.com/ZacSweers/metro/issues/3308
@SingleIn(AppScope::class) @Inject class Counter

@Inject class ConsumerA(val counter: Counter)

@Inject class ConsumerB(val counter: Counter)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val consumers: Map<String, () -> Any>

  @Provides
  fun provideConsumers(a: () -> ConsumerA, b: () -> ConsumerB): Map<String, () -> Any> =
    mapOf("a" to a, "b" to b)
}

fun box(): String {
  val consumers = createGraph<AppGraph>().consumers
  val a = consumers.getValue("a")() as ConsumerA
  val b = consumers.getValue("b")() as ConsumerB
  assertSame(a.counter, b.counter)
  return "OK"
}
