// RUN_PIPELINE_TILL: BACKEND
// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// CHECK_REPORTS: keys-providerProperties/AppGraph/Impl
// CHECK_REPORTS: keys-scopedProviderProperties/AppGraph/Impl

@Inject @SingleIn(AppScope::class) class Endpoint
@Inject @SingleIn(AppScope::class) class User(val endpoint: Endpoint)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val user: User
  val endpoint: Lazy<Endpoint>
}
