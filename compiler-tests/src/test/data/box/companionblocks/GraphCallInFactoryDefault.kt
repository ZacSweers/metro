// MIN_COMPILER_VERSION: 2.5.0-dev-7307
// METRO_JVM_ONLY
// GENERATE_CLASSES_IN_IR: true
// MODULE: lib
// COMPANION_MODE: COMPATIBILITY
// FILE: Library.kt

@DependencyGraph
interface Source {
  val message: String
  @Provides fun message(): String = "OK"
}

@Inject
class Client private constructor(val message: String = createGraph<Source>().message)

// MODULE: main(lib)
// COMPANION_MODE: COMPANION_BLOCK
// FILE: Main.kt

@DependencyGraph
interface AppGraph {
  val client: Client
}

fun box(): String = createGraph<AppGraph>().client.message
