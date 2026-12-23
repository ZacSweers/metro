// RUN_PIPELINE_TILL: BACKEND

const val CODE: UInt = 7u

@BindingContainer
object Bindings {
  @Provides @SingleIn(AppScope::class)
  fun code(): UInt = 7u

  @Provides @SingleIn(AppScope::class)
  fun boxedCode(): Any = CODE
}
