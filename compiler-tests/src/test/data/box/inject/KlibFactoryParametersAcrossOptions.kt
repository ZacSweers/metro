// MODULE: lib
@Inject
class Sample(val first: Int, val second: Int = 0, val label: String)

// MODULE: main(lib)
// ENABLE_KLIB_PARAMS_CHECK
// PATCH_KLIB_PARAMS: false
// OPTIONAL_DEPENDENCY_BEHAVIOR: DISABLED
@DependencyGraph
interface Graph {
  val sample: Sample

  @Provides fun value(): Int = 2
  @Provides fun label(): String = "OK"
}

fun box(): String {
  val sample = createGraph<Graph>().sample
  assertEquals(2, sample.second)
  return sample.label
}
