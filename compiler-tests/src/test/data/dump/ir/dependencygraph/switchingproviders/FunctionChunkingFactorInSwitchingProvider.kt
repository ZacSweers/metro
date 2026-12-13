// ENABLE_SWITCHING_PROVIDERS: true
// STATEMENTS_PER_INIT_FUN: 5
// FUNCTION_CHUNKING_FACTOR: 0.5

// FILE: Bindings.kt
// EXTERNAL_FILE
@Inject @SingleIn(AppScope::class) class A
@Inject @SingleIn(AppScope::class) class B
@Inject @SingleIn(AppScope::class) class C

// FILE: Graph.kt
// The scaled limit rounds down to two for both dispatch and initialization.
@DependencyGraph(AppScope::class)
interface AppGraph {
  val a: A
  val b: B
  val c: C
}
