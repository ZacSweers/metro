// MODULE: lib
// ENABLE_HILT_KSP
// DISABLE_METRO
// FILE: MessageModule.kt
package test

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object MessageModule {
  @Provides fun message(): String = "OK"
}

// MODULE: main(lib)
// ENABLE_HILT_INTEROP

import javax.inject.Singleton

// No graph requests this scope in FIR.
@MergeContributionsInIr
@DependencyGraph(Singleton::class)
interface AppGraph {
  val message: String
}

fun box(): String = createGraph<AppGraph>().message
