// ENABLE_SUSPEND_PROVIDERS
// ENABLE_SWITCHING_PROVIDERS: true

// FILE: Bindings.kt
// EXTERNAL_FILE
class Foo

@BindingContainer
object Bindings {
  @Provides @SingleIn(AppScope::class)
  suspend fun provideMap(): Map<String, Provider<Foo>> = mapOf("foo" to providerOf(Foo()))

  @Provides @SingleIn(AppScope::class) suspend fun seed(): Int = 0
}

// FILE: Graph.kt
@DependencyGraph(AppScope::class, bindingContainers = [Bindings::class])
interface Graph {
  val seed: SuspendProvider<Int>
  val lazyMap: SuspendLazy<Map<String, Provider<Foo>>>
  val providerMap: SuspendProvider<Map<String, Provider<Foo>>>
}
