// MULTIBINDING_CHUNK_SIZE: 2

val reads = mutableListOf<String>()

class Batch<T>(vararg values: T) : List<T> by values.toList()

@DependencyGraph
interface AppGraph {
  val mixed: Set<Int>
  val collections: Set<String>
  val smallGroup: Set<Long>

  @Provides @IntoSet fun itemA(): Int = 1.also { reads += "a" }
  @Provides @IntoSet fun itemB(): Int = 2.also { reads += "b" }
  @Provides @IntoSet fun itemC(): Int = 3.also { reads += "c" }
  @Provides @ElementsIntoSet fun batchA(): Batch<Int> = Batch(3, 4).also { reads += "A" }
  @Provides @ElementsIntoSet fun batchB(): List<Int> = listOf(5, 4).also { reads += "B" }
  @Provides @ElementsIntoSet fun batchC(): Set<Int> = setOf(6).also { reads += "C" }

  @Provides @ElementsIntoSet fun namesA(): List<String> = listOf("a", "b").also { reads += "A" }
  @Provides @ElementsIntoSet fun namesB(): Set<String> = emptySet<String>().also { reads += "B" }
  @Provides @ElementsIntoSet fun namesC(): Batch<String> = Batch("c").also { reads += "C" }

  @Provides @IntoSet fun longA(): Long = 1L.also { reads += "a" }
  @Provides @IntoSet fun longB(): Long = 2L.also { reads += "b" }
  @Provides @ElementsIntoSet fun longs(): List<Long> = listOf(2L, 3L).also { reads += "A" }
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  reads.clear()
  val mixed = graph.mixed
  assertEquals(6, reads.size)
  assertEquals(setOf("A", "B", "C"), reads.take(3).toSet())
  assertEquals(setOf("a", "b", "c"), reads.drop(3).toSet())
  val elements = mapOf("a" to 1, "b" to 2, "c" to 3)
  val batches = mapOf("A" to listOf(3, 4), "B" to listOf(5, 4), "C" to listOf(6))
  val individual = reads.drop(3).map { elements.getValue(it) }
  val collections = reads.take(3).flatMap { batches.getValue(it) }
  assertEquals((individual + collections).distinct(), mixed.toList())

  reads.clear()
  val names = graph.collections
  assertEquals(3, reads.size)
  assertEquals(setOf("A", "B", "C"), reads.toSet())
  val groups = mapOf("A" to listOf("a", "b"), "B" to emptyList(), "C" to listOf("c"))
  assertEquals(reads.flatMap { groups.getValue(it) }, names.toList())

  reads.clear()
  val small = graph.smallGroup
  assertEquals(3, reads.size)
  assertEquals("A", reads.first())
  assertEquals(setOf("a", "b"), reads.drop(1).toSet())
  assertEquals(reads.drop(1).map { elements.getValue(it).toLong() } + 3L, small.toList())
  return "OK"
}
