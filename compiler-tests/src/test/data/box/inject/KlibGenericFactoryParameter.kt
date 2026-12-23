// MODULE: lib
@Inject class Box<T>(val value: T)

// MODULE: main(lib)
// ENABLE_KLIB_PARAMS_CHECK
// PATCH_KLIB_PARAMS: false
@DependencyGraph
interface Graph {
  val box: Box<String>

  @Provides fun value(): String = "OK"
}

fun box(): String = createGraph<Graph>().box.value
