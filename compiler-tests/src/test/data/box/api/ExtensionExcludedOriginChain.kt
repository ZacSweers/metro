// WITH_SAMPLE_EXTENSIONS

package test

abstract class TypedScope

class Trigger

@dev.zacsweers.metro.Origin(Trigger::class)
class Intermediate

@dev.zacsweers.metro.Origin(Intermediate::class)
class Origin

interface EntryPoint<T>

@DependencyGraph(TypedScope::class, excludes = [Trigger::class])
interface Graph

@MergeContributionsInIr
@DependencyGraph(TypedScope::class, excludes = [Trigger::class])
interface IrGraph

fun box(): String {
  assertFalse(createGraph<Graph>() is EntryPoint<*>)
  assertFalse(createGraph<IrGraph>() is EntryPoint<*>)
  return "OK"
}
