// RUN_PIPELINE_TILL: BACKEND
// PARENT_BINDING_OVERRIDE_SEVERITY: ERROR

package parity.extension.overrideexclusions

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.GraphPrivate
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

// Each pair of graphs declares one key at both levels in a way that isn't an override. Any override
// report here would be an error.

// Both graphs inherit the provider from one supertype.
interface SharedProviders {
  @Provides fun provideInt(): Int = 1
}

@GraphExtension
interface SharedSupertypeChildGraph : SharedProviders {
  val int: Int
}

@DependencyGraph
interface SharedSupertypeGraph : SharedProviders {
  val int: Int
  val childGraph: SharedSupertypeChildGraph
}

// The parent's private input wins over Baz's scoped @Inject constructor there. The child inherits
// neither one.
abstract class PrivateInputScope private constructor()

@SingleIn(PrivateInputScope::class) @Inject open class Baz

@Inject class ChildBaz : Baz()

@Inject class BazConsumer(val baz: Baz)

@GraphExtension
interface PrivateInputChildGraph {
  val baz: Baz

  @Binds val ChildBaz.bind: Baz
}

@DependencyGraph(PrivateInputScope::class)
interface PrivateInputGraph {
  val consumer: BazConsumer
  val childGraph: PrivateInputChildGraph

  @DependencyGraph.Factory
  interface Factory {
    fun create(@GraphPrivate @Provides baz: Baz): PrivateInputGraph
  }
}

// METRO_JVM_ONLY
