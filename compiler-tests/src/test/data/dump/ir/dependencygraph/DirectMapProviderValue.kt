// MIN_COMPILER_VERSION: 2.4.20
// COMPANION_MODE: NONE
// DUMP_IR

// Provider.invoke() must preserve Lazy inside the map's value type.
@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides @SingleIn(AppScope::class)
  fun provideAccounts(): Map<String, Lazy<Int>> = emptyMap()

  val provider: Provider<Map<String, Lazy<Int>>>
  val accounts: Map<String, Lazy<Int>>
}
