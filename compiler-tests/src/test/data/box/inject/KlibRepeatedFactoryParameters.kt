// MODULE: lib
@Inject class Part

@Inject class PairOfParts(val first: Part, val second: Part)

// MODULE: main(lib)
// ENABLE_KLIB_PARAMS_CHECK
// PATCH_KLIB_PARAMS: false
@DependencyGraph
interface Graph {
  val parts: PairOfParts
}

fun box(): String {
  val parts = createGraph<Graph>().parts
  assertNotSame(parts.first, parts.second)
  return "OK"
}
