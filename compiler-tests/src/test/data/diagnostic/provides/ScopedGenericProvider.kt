// RUN_PIPELINE_TILL: BACKEND
// ENABLE_DERIVED_BINDINGS

interface Codec<T>

@BindingContainer
object Bindings {
  @Provides @SingleIn(AppScope::class)
  fun <T> provideCodec(): Codec<T>? = null
}
