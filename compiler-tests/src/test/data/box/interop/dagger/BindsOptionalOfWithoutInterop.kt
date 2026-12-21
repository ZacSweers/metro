// FILE: BindsOptionalOf.kt
package dagger

// Declaring the annotation here keeps Dagger interop disabled for this compilation.
@Target(AnnotationTarget.FUNCTION)
annotation class BindsOptionalOf

// FILE: AppGraph.kt
@DependencyGraph
interface AppGraph {
  @dagger.BindsOptionalOf fun value(): String

  @Provides fun provideString(): String = "OK"
}

fun box(): String = createGraph<AppGraph>().value()
