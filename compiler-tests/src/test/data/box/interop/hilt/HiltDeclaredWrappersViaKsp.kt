// MODULE: lib
// ENABLE_HILT_KSP
// WITH_DAGGER
// DISABLE_METRO
// FILE: Hidden.kt
package test

import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal object HiddenModule {
  @Provides fun number(): Int = 42
}

interface NumberSource {
  fun number(): Int
}

class Outer {
  @EntryPoint
  @InstallIn(SingletonComponent::class)
  internal interface HiddenEntry : NumberSource
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface UnlistedEntry

fun read(graph: Any): Int = (graph as Outer.HiddenEntry).number()

// MODULE: main(lib)
// ENABLE_HILT_INTEROP
// HILT_DECLARATION: test.HiddenModule
// HILT_DECLARATION: test.Outer.HiddenEntry

import javax.inject.Singleton
import test.UnlistedEntry
import test.read

@DependencyGraph(Singleton::class)
interface AppGraph

@MergeContributionsInIr
@DependencyGraph(Singleton::class)
interface IrGraph

fun box(): String {
  for (graph in listOf<Any>(createGraph<AppGraph>(), createGraph<IrGraph>())) {
    assertEquals(42, read(graph))
    assertFalse(graph is UnlistedEntry)
  }
  return "OK"
}
