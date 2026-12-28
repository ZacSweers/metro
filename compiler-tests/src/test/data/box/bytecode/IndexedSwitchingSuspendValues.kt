// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// INDEXED_BINDING_CACHE_THRESHOLD: 5
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

class Token
@Inject @SingleIn(AppScope::class) class Service(val token: Token)
@Inject @SingleIn(AppScope::class) class Profile(val service: Service)
@Inject @SingleIn(AppScope::class) class Settings(val service: Service)
@Inject @SingleIn(AppScope::class) class Account(val profile: Profile, val settings: Settings)

@DependencyGraph(AppScope::class)
interface AppGraph {
  suspend fun account(): Account
  suspend fun token(): Token

  @Provides @SingleIn(AppScope::class)
  suspend fun provideToken(): Token = Token()
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val account = graph.account()
  assertSame(account, graph.account())
  assertSame(account.profile.service, account.settings.service)
  assertSame(graph.token(), account.profile.service.token)
  "OK"
}

// @AppGraph$Impl.class:
// 1 NEW AppGraph\$Impl\$SwitchingSuspendProvider
// 1 NEW dev/zacsweers/metro/internal/SuspendIndexedBindingCache
// 0 INVOKE.*\.switchingProvider
