// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: VALUE_ONLY
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Dependency
@Inject class Member

@Inject class Target(val dependency: Dependency) {
  @Inject lateinit var member: Member
}

@Inject @SingleIn(AppScope::class) class Clock
@Inject @SingleIn(AppScope::class) class Logger(val clock: Clock)
@Inject @SingleIn(AppScope::class) class Config
@Inject @SingleIn(AppScope::class) class Transport(val config: Config, val logger: Logger)
@Inject @SingleIn(AppScope::class) class Client(val dependency: Dependency, val transport: Transport)
@Inject @SingleIn(AppScope::class) class Repository(val client: Client)
@Inject @SingleIn(AppScope::class) class Service(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Session(val service: Service)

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
  assertSame(target.dependency, graph.session.service.repository.client.dependency)
  return "OK"
}

// Target's factory takes a provider even though its constructor takes a value.
// @AppGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 INVOKE(STATIC|VIRTUAL) dev/zacsweers/metro/internal/DoubleCheck(\$Companion)?\.switchingProvider
