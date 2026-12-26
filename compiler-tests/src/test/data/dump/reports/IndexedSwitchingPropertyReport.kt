// RUN_PIPELINE_TILL: BACKEND
// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// CHECK_REPORTS: keys-providerProperties/AppGraph/Impl
// CHECK_REPORTS: keys-scopedProviderProperties/AppGraph/Impl

@Inject @SingleIn(AppScope::class) class Endpoint
@Inject @SingleIn(AppScope::class) class Client(val endpoint: Endpoint)
@Inject @SingleIn(AppScope::class) class Service(val client: Client)
@Inject @SingleIn(AppScope::class) class Repository(val service: Service)
@Inject @SingleIn(AppScope::class) class Store(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val store: Store)
@Inject @SingleIn(AppScope::class) class Account(val session: Session)
@Inject @SingleIn(AppScope::class) class Profile(val account: Account)
@Inject @SingleIn(AppScope::class) class User(val profile: Profile)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val user: User
  val endpoint: Lazy<Endpoint>
}
