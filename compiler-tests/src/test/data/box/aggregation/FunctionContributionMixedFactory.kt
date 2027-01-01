// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// An app using IR class generation can use the library's FIR-generated factory.

// MODULE: lib
// GENERATE_CLASSES_IN_IR: false
// GENERATE_CONTRIBUTION_PROVIDERS: false
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// FILE: Message.kt
@ContributesIntoSet(AppScope::class)
fun message(label: String): String = label

// MODULE: main(lib)
// GENERATE_CLASSES_IN_IR: true
// FILE: Main.kt
@DependencyGraph(AppScope::class)
interface Graph {
  @Provides val label: String get() = "OK"
  val messages: Set<String>
}

fun box(): String = createGraph<Graph>().messages.single()
