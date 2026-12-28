// MODULE: lib
// ENABLE_HILT_KSP
// WITH_DAGGER
// DISABLE_METRO
// FILE: Hidden.kt
package test

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface Hidden {
  fun message(): CharSequence
}

fun read(graph: Any): CharSequence = (graph as Hidden).message()

// MODULE: main(lib)
// ENABLE_HILT_INTEROP

import javax.inject.Singleton
import test.read

interface PublicApi {
  fun message(): String
}

@DependencyGraph(Singleton::class)
interface AppGraph : PublicApi {
  @Provides fun text(): String = "OK"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertEquals("OK", read(graph))
  return graph.message()
}
