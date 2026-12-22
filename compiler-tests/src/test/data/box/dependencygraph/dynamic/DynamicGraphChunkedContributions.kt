// MERGED_SUPERTYPE_CHUNK_SIZE: 2

@ContributesTo(AppScope::class)
interface A {
  val a: String
}

@ContributesTo(AppScope::class)
interface B {
  val b: String
}

@ContributesTo(AppScope::class)
interface C {
  val c: String
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Provides fun message(): String = "original"
}

@BindingContainer
object Override {
  @Provides fun message(): String = "replacement"
}

fun box(): String {
  val graph = createDynamicGraph<AppGraph>(Override)
  assertEquals("replacement", (graph as A).a)
  assertEquals("replacement", (graph as B).b)
  assertEquals("replacement", (graph as C).c)
  return "OK"
}
