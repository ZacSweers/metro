// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// GENERATE_CLASSES_IN_IR: true
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

@DependencyGraph
interface Source {
  val text: String
  @Provides fun text(): String = "original"
}

@BindingContainer
class OverrideText(private val value: String) {
  @Provides fun text(): String = value
}

interface Api {
  val read: () -> String
}

@ContributesBinding(AppScope::class)
@Inject
class Client(
  override val read: () -> String = { createDynamicGraph<Source>(OverrideText("OK")).text }
) : Api

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Api
}

fun box(): String = createGraph<AppGraph>().client.read()
