// ENABLE_DAGGER_INTEROP

import javax.inject.Provider

interface IThing

@ExposeImplBinding
@Inject
@ContributesBinding(AppScope::class, binding = binding<IThing>())
class Thing : IThing, Provider<Thing> {
  override fun get(): Thing = this
}

interface IScopedThing

@SingleIn(AppScope::class)
@ExposeImplBinding
@Inject
@ContributesBinding(AppScope::class, binding = binding<IScopedThing>())
class ScopedThing : IScopedThing, Provider<ScopedThing> {
  override fun get(): ScopedThing = this
}

@Inject
class ThingConsumer(
  val thing: Thing,
  val iThing: IThing,
  val scopedThing: ScopedThing,
  val iScopedThing: IScopedThing,
)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val thing: Thing
  val iThing: IThing
  val scopedThing: ScopedThing
  val iScopedThing: IScopedThing
  val consumer: ThingConsumer
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertIs<Thing>(graph.thing)
  assertIs<Thing>(graph.iThing)
  assertSame(graph.scopedThing, graph.iScopedThing)
  val consumer = graph.consumer
  assertIs<Thing>(consumer.thing)
  assertIs<Thing>(consumer.iThing)
  assertSame(graph.scopedThing, consumer.scopedThing)
  assertSame(graph.scopedThing, consumer.iScopedThing)
  return "OK"
}
