// ENABLE_SUSPEND_PROVIDERS

class Config(val name: String)

@AssistedInject
class Service(val left: Int, val label: String = left.toString(), @Assisted val right: Long) {
  @Inject lateinit var config: Config

  @AssistedFactory
  interface Factory {
    suspend fun create(right: Long): Service
  }
}

@DependencyGraph
interface Graph {
  val factory: Service.Factory

  @Provides suspend fun left(): Int = 3

  @Provides fun config(): Config = Config("test")
}

fun box(): String = runBlocking {
  val service = createGraph<Graph>().factory.create(12L)
  assertEquals("3", service.label)
  assertEquals(12L, service.right)
  assertEquals("test", service.config.name)
  "OK"
}
