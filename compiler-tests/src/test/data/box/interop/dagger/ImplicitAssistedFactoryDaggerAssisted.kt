// WITH_DAGGER
// Dagger's @Assisted("id") identifiers match member parameters with the same identifier.
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

class ApiService @javax.inject.Inject constructor()

class Greeting
@AssistedInject
constructor(
  val api: ApiService,
  @Assisted("first") val first: String,
  @Assisted("second") val second: String,
)

@DependencyGraph
interface AppGraph {
  fun create(@Assisted("second") b: String, @Assisted("first") a: String): Greeting
}

fun box(): String {
  val greeting = createGraph<AppGraph>().create(b = "two", a = "one")
  assertEquals("one", greeting.first)
  assertEquals("two", greeting.second)
  return "OK"
}
