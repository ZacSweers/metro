// MODULE: common
interface Service

interface UnrelatedService

// MODULE: default(common)
@Inject
@ContributesBinding(AppScope::class)
class DefaultService : Service

// MODULE: preferred(common)
@Inject
@ContributesBinding(AppScope::class, binding = binding<Service>(), priority = 1)
@ContributesBinding(AppScope::class, binding = binding<UnrelatedService>())
class PreferredService : Service, UnrelatedService

// MODULE: main(common, default, preferred)
@DependencyGraph(AppScope::class)
interface AppGraph {
  val service: Service
  val unrelatedService: UnrelatedService
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertIs<PreferredService>(graph.service)
  assertIs<PreferredService>(graph.unrelatedService)
  return "OK"
}
