// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// METRO_JVM_ONLY
// WITH_ANVIL

// MODULE: lib
abstract class OtherScope

interface Cache<T>

// Both scopes infer Cache<T>. Only the AppScope binding keeps the qualifier.
@Inject
@SingleIn(AppScope::class)
@Named("app")
@ContributesBinding(AppScope::class)
@com.squareup.anvil.annotations.ContributesBinding(OtherScope::class, ignoreQualifier = true)
internal class Store<T> : Cache<T>

// MODULE: main(lib)
@DependencyGraph(AppScope::class, additionalScopes = [OtherScope::class])
interface CombinedGraph {
  @Named("app") val app: Cache<String>
  val other: Cache<String>
  val integers: Cache<Int>
}

fun box(): String {
  val graph = createGraph<CombinedGraph>()
  assertSame(graph.app, graph.other)
  assertNotSame<Any>(graph.other, graph.integers)
  return "OK"
}
