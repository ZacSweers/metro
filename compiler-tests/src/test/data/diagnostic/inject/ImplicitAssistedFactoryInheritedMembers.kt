// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// FIR only checks members declared in the graph. IR checks inherited members. Each case uses its
// own graph.

@AssistedInject
class LoginScreen(@Assisted val token: String, val api: Int)

// Parameter mismatch
interface MismatchLoginScreenProvider {
  fun createLoginScreen(token: Lazy<String>): LoginScreen
}

@DependencyGraph
interface <!ASSISTED_INJECTION_ERROR!>MismatchGraph<!> : MismatchLoginScreenProvider {
  @Provides fun provideInt(): Int = 0
}

// Property for a target with @Assisted parameters, contributed from another interface
@ContributesTo(AppScope::class)
interface PropertyLoginScreenProvider {
  val loginScreen: LoginScreen
}

@DependencyGraph(AppScope::class)
interface <!ASSISTED_INJECTION_ERROR!>PropertyGraph<!> {
  @Provides fun provideInt(): Int = 0
}

// Suspend member
interface SuspendLoginScreenProvider {
  suspend fun createLoginScreen(token: String): LoginScreen
}

@DependencyGraph
interface <!DEPENDENCY_GRAPH_ERROR!>SuspendGraph<!> : SuspendLoginScreenProvider {
  @Provides fun provideInt(): Int = 0
}
