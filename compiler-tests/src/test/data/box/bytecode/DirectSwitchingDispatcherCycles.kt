// METRO_JVM_ONLY
// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// STATEMENTS_PER_INIT_FUN: 1
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class First(val self: Provider<First>)
@Inject @SingleIn(AppScope::class) class Second(val self: Provider<Second>)
class Third(val self: SuspendProvider<Third>)
class Fourth(val self: SuspendProvider<Fourth>)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val first: First
  val second: Second
  val third: SuspendProvider<Third>
  val fourth: SuspendProvider<Fourth>

  @Provides @SingleIn(AppScope::class)
  suspend fun third(self: SuspendProvider<Third>): Third = Third(self)

  @Provides @SingleIn(AppScope::class)
  suspend fun fourth(self: SuspendProvider<Fourth>): Fourth = Fourth(self)
}

// FILE: Test.kt

/** Each cycle's placeholder delegates to its own scoped cache. */
fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  assertSame(graph.first, graph.first.self())
  assertSame(graph.second, graph.second.self())
  assertSame(graph.third(), graph.third().self())
  assertSame(graph.fourth(), graph.fourth().self())
  assertNotSame(graph.first, createGraph<AppGraph>().first)
  "OK"
}

// Both dispatchers stay in fields. Six assignments and four delegates use no-argument helpers.
// @AppGraph$Impl.class:
// 1 NEW AppGraph\$Impl\$SwitchingProvider
// 1 NEW AppGraph\$Impl\$SwitchingSuspendProvider
// 10 INVOKE.*AppGraph\$Impl\.init[0-9]* \(\)V
// 2 PUTFIELD .* Ldev/zacsweers/metro/internal/(Suspend)?SwitchingProvider;
