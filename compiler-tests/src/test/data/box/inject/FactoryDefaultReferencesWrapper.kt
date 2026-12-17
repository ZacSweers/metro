@Inject
@SingleIn(AppScope::class)
class Client(
  val text: Provider<String>,
  val length: Lazy<Int>,
  val result: CharSequence = text() + length.value,
)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Client

  @Provides fun provideText(): String = "value"
  @Provides fun provideLength(): Int = 42
}

fun box(): String {
  assertEquals("value42", createGraph<AppGraph>().client.result)
  return "OK"
}
