// ENABLE_DAGGER_INTEROP

interface Tracker
object NoOpTracker : Tracker

@Inject
class Client(
  val tracker: javax.inject.Provider<Tracker> = javax.inject.Provider { NoOpTracker },
  val lazyTracker: dagger.Lazy<Tracker> = dagger.Lazy { NoOpTracker },
)

@DependencyGraph
interface AppGraph {
  val client: Provider<Client>
}

fun box(): String {
  val client = createGraph<AppGraph>().client()
  assertSame(NoOpTracker, client.tracker.get())
  assertSame(NoOpTracker, client.lazyTracker.get())
  return "OK"
}
