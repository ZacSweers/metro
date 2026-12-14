// KEYS_PER_GRAPH_SHARD: 3
// STATEMENTS_PER_INIT_FUN: 4
// FUNCTION_CHUNKING_FACTOR: 0.5

// FILE: Bindings.kt
// EXTERNAL_FILE
@Inject @SingleIn(AppScope::class) class A
@Inject @SingleIn(AppScope::class) class B(val a: A)
@Inject @SingleIn(AppScope::class) class C(val b: B)
@Inject @SingleIn(AppScope::class) class D(val c: C)

// FILE: Graph.kt
// The first shard keeps three bindings and splits their initializers into groups of two and one.
@DependencyGraph(AppScope::class)
interface AppGraph {
  val d: D
}
