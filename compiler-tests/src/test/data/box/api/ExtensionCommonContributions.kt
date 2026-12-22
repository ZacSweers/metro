// WITH_SAMPLE_EXTENSIONS
// LANGUAGE: +MultiPlatformProjects
// MODULE: common
// FILE: Common.kt
package test

abstract class CommonScope

@Target(AnnotationTarget.CLASS)
annotation class CommonEntryPoint

@CommonEntryPoint
interface Greeting {
  val message: String
}

// MODULE: platform()()(common)
// FILE: Platform.kt
package test

@MergeContributionsInIr
@DependencyGraph(CommonScope::class)
interface Graph {
  @Provides fun greeting(): String = "OK"
}

fun box(): String = (createGraph<Graph>() as Greeting).message
