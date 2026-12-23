// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Dependency
@Inject class Member

@Inject class Target(val dependency: Dependency) {
  @Inject lateinit var member: Member
}

@Inject class Root(val target: Target)

@DependencyGraph
interface AppGraph {
  val root: Provider<Root>
  val dependency: Dependency
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val first = graph.root().target
  val second = graph.root().target
  assertNotSame(first.member, second.member)
  assertNotSame(first.dependency, second.dependency)
  assertNotSame(first.dependency, graph.dependency)

  return "OK"
}

// Target's factory takes providers for the constructor and member arguments.
// @AppGraph$Impl.class:
// 1 final Ldev/zacsweers/metro/Provider; dependencyProvider
// 0 final Ldev/zacsweers/metro/Provider; targetMembersInjectorProvider
