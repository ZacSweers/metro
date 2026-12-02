// MODULE: lib
@AssistedInject class Clock

interface Accessor {
  val clock: Clock
}

@DependencyGraph
interface LibGraph : Accessor {
  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides clock: Clock): LibGraph
  }
}

// MODULE: main(lib)
@DependencyGraph
interface AppGraph : Accessor {
  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes lib: LibGraph): AppGraph
  }
}

fun box(): String {
  val clock = Clock()
  val lib = createGraphFactory<LibGraph.Factory>().create(clock)
  assertSame(clock, lib.clock)
  val app = createGraphFactory<AppGraph.Factory>().create(lib)
  assertSame(clock, app.clock)
  return "OK"
}
