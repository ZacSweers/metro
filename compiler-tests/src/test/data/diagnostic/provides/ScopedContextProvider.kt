// RUN_PIPELINE_TILL: BACKEND
// LANGUAGE: +ContextParameters

@BindingContainer
object Bindings {
  @Provides @SingleIn(AppScope::class)
  context(_: String)
  fun provideInt(): Int = 3
}
