// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: lib
// FILE: left.kt
package left
class Scope

// FILE: right.kt
package right
class Scope

// FILE: service.kt
interface Left
interface Right

@ContributesBinding(left.Scope::class, binding = binding<Left>())
@ContributesBinding(right.Scope::class, binding = binding<Right>())
object Service : Left, Right

// MODULE: main(lib)
object Fallback : Left, Right

@Inject
class Consumer(val left: Left = Fallback, val right: Right = Fallback)

@DependencyGraph(left.Scope::class)
interface LeftGraph {
  val consumer: Consumer
}

@DependencyGraph(right.Scope::class)
interface RightGraph {
  val consumer: Consumer
}

fun box(): String {
  val first = createGraph<LeftGraph>().consumer
  assertSame<Left>(Service, first.left)
  assertSame<Right>(Fallback, first.right)

  val second = createGraph<RightGraph>().consumer
  assertSame<Left>(Fallback, second.left)
  assertSame<Right>(Service, second.right)
  return "OK"
}
