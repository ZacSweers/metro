// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// ENABLE_SUSPEND_PROVIDERS

// The app calls a lazy local entry and supplies a named argument to a library entry.

// MODULE: lib
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// FILE: Senders.kt
@ContributesIntoMap(AppScope::class, binding = binding<@StringKey("notes") CharSequence>())
suspend fun notesSender(@Named("notes") name: String): String = name

// MODULE: main(lib)
// FILE: Main.kt
private var calls = 0

@ContributesIntoMap(AppScope::class)
@StringKey("notes")
suspend fun localSender(api: String): String {
  calls++
  return api
}

@DependencyGraph(AppScope::class)
interface Graph {
  val local: Map<String, suspend () -> String>
  val senders: Map<String, suspend () -> CharSequence>

  @Provides suspend fun api(): String = "local"
  @Provides @Named("notes") val name: String get() = "OK"
}

fun box(): String = runBlocking {
  val graph = createGraph<Graph>()
  val sender = graph.local.getValue("notes")
  assertEquals(0, calls)
  assertEquals("local", sender())
  assertEquals(1, calls)
  graph.senders.getValue("notes").invoke().toString()
}
