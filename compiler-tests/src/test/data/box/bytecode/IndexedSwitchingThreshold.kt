// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Endpoint
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Account(val session: Session)
@Inject @SingleIn(AppScope::class) class Profile(val account: Account)

@DependencyGraph(AppScope::class)
interface ValueGraph {
  val profile: Profile
}

@DependencyGraph(AppScope::class)
interface MixedGraph {
  val profile: Profile
  val account: Lazy<Account>
}

// FILE: Test.kt

fun box(): String {
  val values = createGraph<ValueGraph>()
  assertSame(values.profile, values.profile)
  val mixed = createGraph<MixedGraph>()
  assertSame(mixed.profile.account, mixed.account.value)
  return "OK"
}

// @ValueGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 0 final Ldev/zacsweers/metro/Provider;

// The lazy accessor puts Account in the provider group. Neither group reaches eight bindings.
// @MixedGraph$Impl.class:
// 0 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 8 INVOKE.*\.switchingProvider
