// ENABLE_SWITCHING_PROVIDERS: true
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject class Dependency
@Inject class Member

@Inject class Target(val dependency: Dependency) {
  @Inject lateinit var member: Member
}

@Inject class Child(val target: Target)
@Inject class Root(val child: Child)

@DependencyGraph
interface ValueGraph {
  val target: Target
  val root: Root
}

@DependencyGraph
interface ProviderGraph {
  val target: Target
  val root: Provider<Root>
}

// FILE: Test.kt

fun box(): String {
  val values = createGraph<ValueGraph>()
  checkFresh(values.target, values.root.child.target)

  val providers = createGraph<ProviderGraph>()
  val root = providers.root
  checkFresh(providers.target, root().child.target)
  checkFresh(root().child.target, root().child.target)
  return "OK"
}

private fun checkFresh(first: Target, second: Target) {
  assertNotSame(first.dependency, second.dependency)
  assertNotSame(first.member, second.member)
}

// Both graphs expose Target directly. Only ProviderGraph also reaches its factory from a switch.
// @ValueGraph$Impl.class:
// 0 final Ldev/zacsweers/metro/Provider; dependencyProvider
// @ProviderGraph$Impl.class:
// 1 final Ldev/zacsweers/metro/Provider; dependencyProvider
