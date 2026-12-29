// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// Binding errors for implicit assisted factory members. Each case uses its own graph.

// A target's missing dependency is reported at the member.
interface ApiService

@AssistedInject
class LoginScreen(val api: ApiService, @Assisted val token: String)

@DependencyGraph
interface MissingBindingGraph {
  fun <!MISSING_BINDING!>createLoginScreen<!>(token: String): LoginScreen
}

// Wrapped return types don't create the class, so they keep the invalid binding error.
@AssistedInject
class Clock(@Assisted val zone: String, val offset: Long)

@DependencyGraph
interface WrappedReturnTypeGraph {
  val <!INVALID_ASSISTED_BINDING!>clock<!>: () -> Clock

  @Provides fun provideLong(): Long = 0L
}
