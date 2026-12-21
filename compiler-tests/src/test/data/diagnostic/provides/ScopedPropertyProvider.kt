// RUN_PIPELINE_TILL: BACKEND
// METRO_JVM_ONLY

@BindingContainer
object Bindings {
  @Provides @SingleIn(AppScope::class)
  val port: Int = 8080

  @Provides <!INLINABLE_PROVIDES_WARNING!>@SingleIn(AppScope::class)<!>
  val host: String get() = "localhost"

  @Provides <!INLINABLE_PROVIDES_WARNING!>@SingleIn(AppScope::class)<!>
  const val secure: Boolean = true

  @Provides @JvmField <!INLINABLE_PROVIDES_WARNING!>@SingleIn(AppScope::class)<!>
  val timeout: Long = 30L
}
