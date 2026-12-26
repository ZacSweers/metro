// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// ENABLE_SUSPEND_PROVIDERS
// WITH_COROUTINES
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

class Token
@Inject @SingleIn(AppScope::class) class Client(val token: Token)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Account(val session: Session)
@Inject @SingleIn(AppScope::class) class Profile(val account: Account)

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides @SingleIn(AppScope::class) suspend fun provideToken(): Token = Token()

  val token: SuspendLazy<Token>
  val client: suspend () -> Client
  val service: suspend () -> Service
  val repository: suspend () -> Repository
  val store: suspend () -> Store
  val session: suspend () -> Session
  val account: suspend () -> Account
  val profile: suspend () -> Profile
  suspend fun clientValue(): Client
}

// FILE: Test.kt

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val fromService = graph.service().client
  assertSame(fromService, graph.clientValue())
  assertSame(fromService, graph.client())
  assertSame(fromService.token, graph.token.await())
  "OK"
}

// The graph and Service both read Client through its suspend provider.
// @AppGraph$Impl.class:
// 1 BIPUSH 8
// 9 INVOKEVIRTUAL dev/zacsweers/metro/internal/SuspendIndexedBindingCache\.provider
// 1 INVOKEINTERFACE dev/zacsweers/metro/SuspendProvider\.invoke
// @AppGraph$Impl$SwitchingSuspendProvider.class:
// 7 INVOKEVIRTUAL dev/zacsweers/metro/internal/SuspendIndexedBindingCache\.provider
// 7 INVOKEINTERFACE dev/zacsweers/metro/SuspendProvider\.invoke
