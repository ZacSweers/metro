@Inject class ApiService

@AssistedInject
class LoginScreen(val api: ApiService, @Assisted val token: String)

@DependencyGraph
interface AppGraph {
  fun createLoginScreen(token: String): LoginScreen
}
