@ContributesBinding(AppScope::class)
@Inject
class ServiceImpl : Feature.Service, Other

interface Other

enum class Feature {
  SEARCH;

  @DefaultBinding<Feature.Service>
  interface Service
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val service: Feature.Service
}

fun box(): String {
  assertIs<ServiceImpl>(createGraph<AppGraph>().service)
  return "OK"
}
