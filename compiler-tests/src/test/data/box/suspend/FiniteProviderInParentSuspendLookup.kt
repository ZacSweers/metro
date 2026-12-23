// ENABLE_SUSPEND_PROVIDERS
// ENABLE_DERIVED_BINDINGS

class Encoder<T>(val depth: Int)

@SingleIn(AppScope::class)
@Inject
class Cache(val encoder: Encoder<String>)

@GraphExtension
interface ChildGraph {
  suspend fun cache(): Cache
}

@DependencyGraph(AppScope::class)
interface ParentGraph {
  val child: ChildGraph

  @Provides fun <T> wrapped(inner: Encoder<List<T>>): Encoder<T> = Encoder(inner.depth + 1)

  // The exact binding ends the chain after two calls to wrapped.
  @Provides suspend fun terminal(): Encoder<List<List<String>>> = Encoder(0)
}

fun box(): String = runBlocking {
  assertEquals(2, createGraph<ParentGraph>().child.cache().encoder.depth)
  "OK"
}
