class Feature {
  @ContributesTo(AppScope::class)
  @BindingContainer
  object Bindings {
    @Provides fun provideFeatureMessage(): String = "excluded"
  }
}

@DependencyGraph(AppScope::class, excludes = [Feature.Bindings::class])
interface AppGraph {
  val message: String

  @Provides fun provideMessage(): String = "OK"
}

fun box(): String = createGraph<AppGraph>().message
