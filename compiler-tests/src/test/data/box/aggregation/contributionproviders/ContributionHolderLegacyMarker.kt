// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: lib
package lib

import dev.zacsweers.metro.internal.MetroContribution

interface Service

class Outer {
  object Inner : Service
}

// Previous releases flattened nested names when generating a provider holder.
abstract class OuterInnerContributions {
  @MetroContribution(AppScope::class)
  @Origin(Outer.Inner::class, context = "contribution_provider")
  @BindingContainer
  @ContributesTo(AppScope::class)
  object ToAppScope {
    @Provides fun provideService(): Service = Outer.Inner
  }
}

// MODULE: main(lib)
import lib.Outer
import lib.Service

@DependencyGraph(AppScope::class)
interface Graph {
  val service: Service
}

fun box(): String {
  assertSame<Service>(Outer.Inner, createGraph<Graph>().service)
  return "OK"
}
