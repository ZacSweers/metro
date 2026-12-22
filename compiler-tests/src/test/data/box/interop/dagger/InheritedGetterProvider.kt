// ENABLE_DAGGER_INTEROP

interface ParentBindings {
  @get:dagger.Provides val greeting: String get() = "OK"
}

@DependencyGraph
interface AppGraph : ParentBindings {
  val message: String
}

fun box(): String = createGraph<AppGraph>().message
