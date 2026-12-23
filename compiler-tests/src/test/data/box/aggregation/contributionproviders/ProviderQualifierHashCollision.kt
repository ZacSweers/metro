// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: lib
interface Plugin

// The two qualifiers have the same hash in the generated provider name.
@Inject
@ContributesIntoSet(AppScope::class, binding<@Named("Aa") Plugin>())
@ContributesIntoSet(AppScope::class, binding<@Named("BB") Plugin>())
class SharedPlugin : Plugin

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface AppGraph {
  @Named("Aa") val first: Set<Plugin>
  @Named("BB") val second: Set<Plugin>
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertIs<SharedPlugin>(graph.first.single())
  assertIs<SharedPlugin>(graph.second.single())
  return "OK"
}
