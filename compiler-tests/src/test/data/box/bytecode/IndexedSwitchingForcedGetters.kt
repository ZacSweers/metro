// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// FORCE_PROVIDER_GETTERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Host
@Inject @SingleIn(AppScope::class) class Endpoint(val host: Host)
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Account(val session: Session)
@Inject @SingleIn(AppScope::class) class Profile(val account: Account)
@Inject class Request(val profile: Profile)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val request: Request
  val newRequest: () -> Request
  val profile: Profile
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val request = graph.request
  val other = graph.newRequest()
  assertNotSame(request, other)
  assertSame(request.profile, other.profile)
  assertSame(graph.profile, other.profile)
  return "OK"
}

// The request factory still needs a provider for Profile.
// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 INVOKE.*\.switchingProvider
