// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: lib
// GENERATE_CLASSES_IN_IR: false
// GENERATE_CONTRIBUTION_PROVIDERS: true
// FILE: Message.kt
interface Message {
  val label: String
}

@ContributesBinding(AppScope::class)
@Inject internal class MessageImpl(override val label: String) : Message

// MODULE: main(lib)
// GENERATE_CLASSES_IN_IR: true
// FILE: Main.kt
@DependencyGraph(AppScope::class)
interface Graph {
  @Provides val label: String get() = "OK"
  val message: Message
}

fun box(): String = createGraph<Graph>().message.label
