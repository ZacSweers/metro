@ContributesTo(AppScope::class)
@BindingContainer
object Original {
  @Provides fun provideMessage(): String = "original"
}

@ContributesTo(AppScope::class)
interface Feature {
  val missing: Int

  @ContributesTo(AppScope::class, replaces = [Original::class])
  @BindingContainer
  object Bindings {
    @Provides fun provideMessage(): String = "OK"
  }
}

@DependencyGraph(AppScope::class, excludes = [Feature::class])
interface AppGraph {
  val message: String
}

fun box(): String = createGraph<AppGraph>().message
