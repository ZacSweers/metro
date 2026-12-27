// ENABLE_SWITCHING_PROVIDERS: true

// FILE: Bindings.kt
// EXTERNAL_FILE
class Foo
@Inject @SingleIn(AppScope::class) class Seed
@Inject @SingleIn(AppScope::class) class Reader(val seed: Seed)

@BindingContainer
object Bindings {
  @Provides
  fun provideMap(): Map<String, Provider<Foo>> = mapOf("foo" to providerOf(Foo()))
}

// FILE: Graph.kt
// The unscoped map is the dispatcher for the two scoped providers.
@DependencyGraph(AppScope::class, bindingContainers = [Bindings::class])
interface Graph {
  val seed: Provider<Seed>
  val reader: Lazy<Reader>
  val lazyMap: Lazy<Map<String, Provider<Foo>>>
  val providerMap: Provider<Map<String, Provider<Foo>>>
}
