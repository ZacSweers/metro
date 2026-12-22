object ChildScope

@GraphExtension(ChildScope::class)
interface ChildGraph {
  val missing: Int

  @ContributesTo(AppScope::class)
  @GraphExtension.Factory
  interface Factory {
    fun createChildGraph(): ChildGraph
  }

  @ContributesTo(AppScope::class)
  interface Messages {
    val message: String
  }
}

@DependencyGraph(AppScope::class, excludes = [ChildGraph::class])
interface AppGraph {
  @Provides fun provideMessage(): String = "OK"
}

fun box(): String = createGraph<AppGraph>().message
