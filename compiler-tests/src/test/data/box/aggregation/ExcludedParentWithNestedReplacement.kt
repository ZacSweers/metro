@ContributesTo(AppScope::class)
interface MessageAccessor {
  val message: String
}

@ContributesTo(AppScope::class)
interface Feature {
  @ContributesTo(AppScope::class, replaces = [MessageAccessor::class])
  @BindingContainer
  object Bindings {
    @Provides fun provideFeatureMessage(): String = "excluded"
  }
}

@DependencyGraph(AppScope::class, excludes = [Feature::class])
interface AppGraph {
  @Provides fun provideMessage(): String = "OK"
}

fun box(): String = createGraph<AppGraph>().message
