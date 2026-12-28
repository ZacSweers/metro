// ENABLE_SWITCHING_PROVIDERS: true

// FILE: Bindings.kt
// EXTERNAL_FILE
class Foo
@Inject @SingleIn(AppScope::class) class Seed
@Inject @SingleIn(AppScope::class) class Reader(val seed: Seed)

@Inject
class Request(
  val reader: Reader,
  val lazyMap: Lazy<Map<String, Provider<Foo>>>,
  val providerMap: Provider<Map<String, Provider<Foo>>>,
)

@BindingContainer
object Bindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideMap(): Map<String, Provider<Foo>> = mapOf("foo" to providerOf(Foo()))
}

// FILE: Graph.kt
// The unscoped request and the scoped map share a dispatcher.
@DependencyGraph(AppScope::class, bindingContainers = [Bindings::class])
interface Graph {
  val seed: Provider<Seed>
  val reader: Lazy<Reader>
  val request: Provider<Request>
  val lazyMap: Lazy<Map<String, Provider<Foo>>>
  val providerMap: Provider<Map<String, Provider<Foo>>>
}
