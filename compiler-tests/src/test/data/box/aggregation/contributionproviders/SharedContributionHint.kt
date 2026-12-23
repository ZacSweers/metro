// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: lib
// FILE: left.kt
package org.left
class Scope

// FILE: right.kt
package org_left
class Scope

// FILE: service.kt
// All three scopes use org_left_Scope as their hint name. Only two have a binding.
class org_left_Scope

interface Left
interface Right

@ContributesBinding(org.left.Scope::class, binding = binding<Left>())
@ContributesBinding(org_left.Scope::class, binding = binding<Right>())
object Service : Left, Right

// MODULE: main(lib)
object Fallback : Left, Right

@Inject
class Consumer(val left: Left = Fallback, val right: Right = Fallback)

@DependencyGraph(org.left.Scope::class)
interface LeftGraph {
  val consumer: Consumer
}

@DependencyGraph(org_left.Scope::class)
interface RightGraph {
  val consumer: Consumer
}

@DependencyGraph(org_left_Scope::class)
interface OtherGraph {
  val consumer: Consumer
}

fun box(): String {
  val first = createGraph<LeftGraph>().consumer
  assertSame<Left>(Service, first.left)
  assertSame<Right>(Fallback, first.right)

  val second = createGraph<RightGraph>().consumer
  assertSame<Left>(Fallback, second.left)
  assertSame<Right>(Service, second.right)
  val other = createGraph<OtherGraph>().consumer
  assertSame<Left>(Fallback, other.left)
  assertSame<Right>(Fallback, other.right)
  return "OK"
}
