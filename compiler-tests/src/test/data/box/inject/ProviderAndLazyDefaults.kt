// https://github.com/ZacSweers/metro/issues/3265
interface Tracker
object NoOpTracker : Tracker

@Inject
class Client(
  val tracker: Provider<Tracker> = { NoOpTracker },
  val nullableTracker: Provider<Tracker?> = { null },
  val lazyTracker: Lazy<Tracker> = lazy { NoOpTracker },
)

@DependencyGraph
interface AppGraph {
  val client: Provider<Client>
}

fun box(): String {
  val client = createGraph<AppGraph>().client()
  val tracker: Tracker = client.tracker()
  assertSame(NoOpTracker, tracker)
  assertNull(client.nullableTracker())
  assertFalse(client.lazyTracker.isInitialized())
  val lazyTracker: Tracker = client.lazyTracker.value
  assertSame(NoOpTracker, lazyTracker)
  return "OK"
}
