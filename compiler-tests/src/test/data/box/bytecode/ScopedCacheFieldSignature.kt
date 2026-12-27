// METRO_JVM_ONLY
// ENABLE_SWITCHING_PROVIDERS: true

import java.lang.reflect.ParameterizedType
import java.lang.reflect.WildcardType

class Foo
@Inject @SingleIn(AppScope::class) class Seed
@Inject @SingleIn(AppScope::class) class Reader(val seed: Seed)

@Inject
class Request(
  val reader: Reader,
  val lazyMap: Lazy<Map<String, Provider<Foo>>>,
  val providerMap: Provider<Map<String, Provider<Foo>>>,
)

@DependencyGraph(AppScope::class)
interface Graph {
  val seed: Provider<Seed>
  val reader: Lazy<Reader>
  val request: Provider<Request>
  val lazyMap: Lazy<Map<String, Provider<Foo>>>
  val providerMap: Provider<Map<String, Provider<Foo>>>

  @Provides
  @SingleIn(AppScope::class)
  fun provideMap(): Map<String, Provider<Foo>> = mapOf("foo" to providerOf(Foo()))
}

fun box(): String {
  val graph = createGraph<Graph>()
  val reader = graph.reader.value
  assertSame(graph.seed(), reader.seed)
  assertSame(reader, graph.reader.value)

  val first = graph.request()
  val second = graph.request()
  assertNotSame(first, second)
  assertSame(reader, first.reader)
  val map = first.lazyMap.value
  assertSame(map, second.providerMap())
  assertSame(map, graph.lazyMap.value)
  assertSame(map, graph.providerMap())
  assertSame(map.getValue("foo")(), second.lazyMap.value.getValue("foo")())

  // Compare the stored types without depending on the generated cache name or field order.
  val fields = graph.javaClass.declaredFields.filter { it.type == Provider::class.java }
  val arguments = fields.map { (it.genericType as ParameterizedType).actualTypeArguments.single() }
  assertEquals(4, arguments.size)
  assertEquals(3, arguments.count { it is WildcardType })
  assertTrue(Request::class.java in arguments)
  return "OK"
}
