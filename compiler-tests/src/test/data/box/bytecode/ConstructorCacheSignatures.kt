// METRO_JVM_ONLY
// ENABLE_SWITCHING_PROVIDERS: false

import java.lang.reflect.ParameterizedType
import java.lang.reflect.WildcardType

@Inject @SingleIn(AppScope::class) class Seed
@Inject @SingleIn(AppScope::class) class Box<T>(val value: T)

@DependencyGraph(AppScope::class)
interface Graph {
  val seed: Seed
  val box: Box<Seed>
  val provider: Provider<Box<Seed>>
  val lazy: Lazy<Box<Seed>>
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertSame(graph.seed, graph.box.value)
  assertSame(graph.box, graph.provider())
  assertSame(graph.box, graph.lazy.value)
  assertNotSame(graph.box, createGraph<Graph>().box)

  // The fields share a signature while reads keep the concrete cache receiver.
  val caches =
    graph.javaClass.declaredFields.filter {
      it.type.name == "dev.zacsweers.metro.internal.DoubleCheck"
    }
  assertEquals(2, caches.size)
  val signature = caches.map { it.genericType }.distinct().single() as ParameterizedType
  assertTrue(signature.actualTypeArguments.single() is WildcardType)
  return "OK"
}
