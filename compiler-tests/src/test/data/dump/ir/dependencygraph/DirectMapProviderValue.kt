// MIN_COMPILER_VERSION: 2.4.20
// COMPANION_MODE: NONE
// DUMP_IR

// FILE: Bindings.kt
// EXTERNAL_FILE
@BindingContainer
object Bindings {
  @Provides @SingleIn(AppScope::class)
  fun provideAccounts(): Map<String, Lazy<Int>> = emptyMap()
}

// FILE: Graph.kt
// Provider.invoke() must preserve Lazy inside the map's value type.
@DependencyGraph(AppScope::class, bindingContainers = [Bindings::class])
interface AppGraph {
  val provider: Provider<Map<String, Lazy<Int>>>
  val accounts: Map<String, Lazy<Int>>
}
