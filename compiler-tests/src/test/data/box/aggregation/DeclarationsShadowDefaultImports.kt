// The scope and the replaced class share their names with kotlin.Result and kotlin.Pair, which
// Kotlin imports by default. Metro must resolve both names to the declarations in this file.
abstract class Result private constructor()

interface Base

@ContributesBinding(Result::class)
@Inject
class Pair : Base

@ContributesBinding(Result::class, replaces = [Pair::class])
@Inject
class Replacement : Base

@DependencyGraph(Result::class)
interface AppGraph {
  val base: Base
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertIs<Replacement>(graph.base)
  return "OK"
}
