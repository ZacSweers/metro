// RUN_PIPELINE_TILL: FIR2IR

@DependencyGraph
interface <!INCOMPATIBLE_SCOPE!>AppGraph<!> {
  val text: String

  @Provides @get:SingleIn(AppScope::class)
  val greeting: String get() = "hello"
}
