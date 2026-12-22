// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// MODULE: lib
// ENABLE_HILT_INTEROP
// ENABLE_DAGGER_INTEROP
// GENERATE_CLASSES_IN_IR: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// FILE: EntryPoint.kt
package test

import dagger.hilt.DefineComponent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Scope

// These scopes have the same hint function name.
class Feature {
  @Scope @Retention(AnnotationRetention.RUNTIME) annotation class Scoped
}

@Scope @Retention(AnnotationRetention.RUNTIME) annotation class Feature_Scoped

@Feature.Scoped @DefineComponent(parent = SingletonComponent::class) interface FeatureComponent

@EntryPoint
@InstallIn(FeatureComponent::class)
interface FeatureEntryPoint

// MODULE: main(lib)
// ENABLE_HILT_INTEROP
// ENABLE_DAGGER_INTEROP
// GENERATE_CLASSES_IN_IR: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
package test

@DependencyGraph(Feature.Scoped::class)
interface FeatureGraph

@MergeContributionsInIr
@DependencyGraph(Feature.Scoped::class)
interface IrFeatureGraph

@DependencyGraph(Feature_Scoped::class)
interface OtherGraph

@MergeContributionsInIr
@DependencyGraph(Feature_Scoped::class)
interface IrOtherGraph

fun box(): String {
  val entry: FeatureEntryPoint = createGraph<FeatureGraph>()
  assertTrue(entry is FeatureGraph)
  assertTrue(createGraph<IrFeatureGraph>() is FeatureEntryPoint)
  assertFalse(createGraph<OtherGraph>() is FeatureEntryPoint)
  assertFalse(createGraph<IrOtherGraph>() is FeatureEntryPoint)
  return "OK"
}
