// MULTIBINDING_CHUNK_SIZE: 2
// MULTIBINDING_GETTER_THRESHOLD: 4
// FUNCTION_CHUNKING_FACTOR: 0.5

// FILE: Bindings.kt
// EXTERNAL_FILE
@BindingContainer
object Bindings {
  @Provides @IntoMap @IntKey(1) fun first(): String = "a"
  @Provides @IntoMap @IntKey(2) fun second(): String = "b"
  @Provides @IntoMap @IntKey(3) fun third(): String = "c"
}

// FILE: Graph.kt
// The provider gets an initializer getter. The minimum chunk size keeps its two helpers enabled.
@DependencyGraph(bindingContainers = [Bindings::class])
interface AppGraph {
  val entries: Provider<Map<Int, String>>
}
