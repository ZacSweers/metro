// ENABLE_DAGGER_KSP

// Regression test for the scope on a `@Provides` function being dropped when a Dagger module is read from external class metadata.

// MODULE: lib
// DISABLE_METRO
// FILE: ExternalModule.kt
import dagger.Module
import dagger.Provides
import javax.inject.Singleton

class Counter

@Module
class CounterModule {
  @Provides @Singleton fun provideCounter(): Counter = Counter()
}

// MODULE: main(lib)
// ENABLE_DAGGER_INTEROP
// FILE: AppGraph.kt
import javax.inject.Singleton

@Singleton
@DependencyGraph(bindingContainers = [CounterModule::class])
interface AppGraph {
  val counter: Counter
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertSame(graph.counter, graph.counter)
  return "OK"
}
