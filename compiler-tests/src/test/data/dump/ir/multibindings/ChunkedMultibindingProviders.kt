// FUNCTION_CHUNKING_FACTOR: 0.5
// MULTIBINDING_CHUNK_SIZE: 2
// MULTIBINDING_GETTER_THRESHOLD: 4
@DependencyGraph
interface AppGraph {
  val values: Provider<Set<Int>>
  val entries: Provider<Map<Int, String>>

  @Provides @IntoSet fun one(): Int = 1
  @Provides @IntoSet fun two(): Int = 2
  @Provides @ElementsIntoSet fun more(): List<Int> = listOf(3, 4)

  @Provides @IntoMap @IntKey(1) fun first(): String = "a"
  @Provides @IntoMap @IntKey(2) fun second(): String = "b"
  @Provides @IntoMap @IntKey(3) fun third(): String = "c"
}
