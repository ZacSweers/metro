// MODULE: lib
// ENABLE_HILT_KSP
// WITH_DAGGER
// DISABLE_METRO
// FILE: TestInstallIn.kt
// Hilt ships this annotation in its Android testing AAR.
package dagger.hilt.testing

import kotlin.reflect.KClass

annotation class TestInstallIn(val components: Array<KClass<*>>, val replaces: Array<KClass<*>>)

// FILE: Replaced.kt
package test

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn

@Module
@InstallIn(SingletonComponent::class)
internal object HiddenModule {
  @Provides fun message(): String = "original"
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [HiddenModule::class])
object ReplacementModule {
  @Provides fun message(): String = "replacement"
}

// MODULE: main(lib)
// ENABLE_HILT_INTEROP

import javax.inject.Singleton

@DependencyGraph(Singleton::class)
interface AppGraph {
  val message: String
}

fun box(): String {
  assertEquals("replacement", createGraph<AppGraph>().message)
  return "OK"
}
