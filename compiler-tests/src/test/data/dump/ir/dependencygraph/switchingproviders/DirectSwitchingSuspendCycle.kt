// ENABLE_SWITCHING_PROVIDERS: true
// ENABLE_SUSPEND_PROVIDERS
// STATEMENTS_PER_INIT_FUN: 2
// DONT_SORT_DECLARATIONS

// FILE: Bindings.kt
// EXTERNAL_FILE
class Source
class Session(val source: Source, val service: SuspendProvider<Service>)
@Inject @SingleIn(AppScope::class) class Service(val session: Session)

@BindingContainer
object Bindings {
  @Provides @SingleIn(AppScope::class)
  suspend fun source(): Source = Source()

  @Provides @SingleIn(AppScope::class)
  suspend fun session(source: Source, service: SuspendProvider<Service>): Session =
    Session(source, service)
}

// FILE: Graph.kt
// The deferred binding shares the dispatcher with both other IDs. The last chunk has one case.
@DependencyGraph(AppScope::class, bindingContainers = [Bindings::class])
interface AppGraph {
  val service: SuspendProvider<Service>
}
