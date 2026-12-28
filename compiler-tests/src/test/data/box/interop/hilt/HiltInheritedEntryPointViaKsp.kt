// MODULE: lib
// ENABLE_HILT_KSP
// WITH_DAGGER
// DISABLE_METRO
// FILE: Hidden.kt
package test

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

internal interface Base {
  fun message(): CharSequence
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface First : Base

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface Second {
  fun message(): String
}

fun read(graph: Any): String = (graph as First).message().toString() + (graph as Second).message()

// MODULE: main(lib)
// ENABLE_HILT_INTEROP

import javax.inject.Singleton
import test.read

@DependencyGraph(Singleton::class)
interface AppGraph {
  @Provides fun text(): String = "A"
}

@DependencyGraph(Singleton::class)
interface WithOverride {
  override fun message(): String
  @Provides fun text(): String = "B"
}

fun box(): String {
  assertEquals("AA", read(createGraph<AppGraph>()))
  assertEquals("BB", read(createGraph<WithOverride>()))
  return "OK"
}
