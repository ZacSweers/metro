// FUNCTION_CHUNKING_FACTOR: 0.5
// MULTIBINDING_CHUNK_SIZE: 4
// MULTIBINDING_GETTER_THRESHOLD: 4
@DependencyGraph
interface AppGraph {
  val consumer: Consumer
  val entries: Map<Int, String>
  val longs: Set<Long>

  // Reserve the base helper name.
  fun addMultibindingChunk() = Unit

  @Provides @IntoSet fun one(): Int = 1
  @Provides @IntoSet fun two(): Int = 2
  @Provides @IntoSet fun three(): Int = 3

  @Provides @IntoMap @IntKey(1) fun first(): String = "a"
  @Provides @IntoMap @IntKey(2) fun second(): String = "b"
  @Provides @IntoMap @IntKey(3) fun third(): String = "c"

  @Provides @IntoSet fun firstLong(): Long = 1L
  @Provides @IntoSet fun secondLong(): Long = 2L
}

@Inject class Consumer(val values: Set<Int>)
