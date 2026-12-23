class Reader<T>(val read: () -> List<T>)

@DependencyGraph
interface AppGraph {
  val reader: Reader<String>

  @Provides fun values(): List<String> = listOf("OK")
  @Provides fun <T> reader(read: () -> List<T>): Reader<T> = Reader(read)
}

fun box(): String = createGraph<AppGraph>().reader.read().single()
