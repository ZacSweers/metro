// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// INDEXED_BINDING_CACHE_THRESHOLD: 2
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Dependency
@Inject class Member

@Inject class Target(val dependency: Dependency) {
  @Inject lateinit var member: Member
}

@Inject @SingleIn(AppScope::class) class Client(val dependency: Dependency)
@Inject @SingleIn(AppScope::class) class Session(val client: Client)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val target: Target
  val session: Session
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val target = graph.target
  assertNotSame(target.member, graph.target.member)
  assertSame(target.dependency, graph.session.client.dependency)
  return "OK"
}

// Target's factory takes a provider even though its constructor takes a value.
// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
