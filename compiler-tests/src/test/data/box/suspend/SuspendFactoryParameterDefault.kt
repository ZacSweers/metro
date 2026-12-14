// METRO_JVM_ONLY
// ENABLE_SUSPEND_PROVIDERS
// COMPANION_MODE: COMPANION_OBJECT

@DependencyGraph(AppScope::class)
interface AppGraph {
  suspend fun result(): CharSequence

  @Provides
  @SingleIn(AppScope::class)
  suspend fun provideResult(text: String = "OK"): CharSequence = text
}

fun box(): String = runBlocking {
  val graph = createGraph<AppGraph>()
  val factoryClass = AppGraph::class.java.declaredClasses.single {
    it.simpleName == "ProvideResultMetroFactory"
  }
  val companion = factoryClass.getField("Companion").get(null)
  val createDefault = companion.javaClass.declaredMethods.single {
    it.name == "create\$default"
  }
  val factory = createDefault.invoke(null, companion, graph, null, 2, null) as SuspendProvider<*>
  assertEquals("OK", factory())
  "OK"
}
