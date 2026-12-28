// MODULE: lib
// ENABLE_HILT_KSP
// WITH_DAGGER
// DISABLE_METRO
// FILE: Hidden.kt
package test

import javax.inject.Named
import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal object HiddenModule {
  @Provides fun number(): Int = 42
  @Provides @Named("other") fun other(): Int = 7
}

class Outer {
  @EntryPoint
  @InstallIn(SingletonComponent::class)
  internal interface HiddenEntry {
    fun number(): Int
    @get:Named("other") val other: Int
  }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface UnlistedEntry

fun read(graph: Any): Int = (graph as Outer.HiddenEntry).run { number() + other }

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
  val app = createGraph<AppGraph>()
  assertEquals(42, app.number())
  assertEquals(7, app.other)
  for (graph in listOf<Any>(app, createGraph<IrGraph>())) {
    assertEquals(49, read(graph))
    assertFalse(graph is UnlistedEntry)
  }
  return "OK"
}
