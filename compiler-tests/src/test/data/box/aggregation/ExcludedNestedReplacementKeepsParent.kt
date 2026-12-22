@ContributesTo(AppScope::class)
@BindingContainer
object Original {
  @Provides fun provideMessage(): String = "OK"
}

@ContributesTo(AppScope::class)
interface Feature {
  val message: String

  @ContributesTo(AppScope::class, replaces = [Original::class])
  @BindingContainer
  object Bindings {
    @Provides fun provideMessage(): String = "replacement"
  }
}

@DependencyGraph(AppScope::class, excludes = [Feature.Bindings::class])
interface AppGraph

fun box(): String = createGraph<AppGraph>().message
