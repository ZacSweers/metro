// RENDER_DIAGNOSTICS_FULL_TEXT
// WITH_DAGGER
// LANGUAGE: +ContextParameters
// ENABLE_SUSPEND_PROVIDERS

// Invalid implicit assisted factory members. Each case uses its own graph.

@AssistedInject
class LoginScreen(@Assisted val token: String, val api: Long)

@AssistedInject
class Clock(val api: Long)

// Duplicate assisted keys
@AssistedInject
class KeyedLoginScreen(@dagger.assisted.Assisted("id") val token: String, val api: Long)

@DependencyGraph
interface DuplicateKeysGraph {
  fun createLoginScreen(
    @dagger.assisted.Assisted("id") <!ASSISTED_INJECTION_ERROR!>first<!>: String,
    @dagger.assisted.Assisted("id") <!ASSISTED_INJECTION_ERROR!>second<!>: String,
  ): KeyedLoginScreen
}

// Extra parameter
@DependencyGraph
interface ExtraParameterGraph {
  fun createLoginScreen(token: String, <!ASSISTED_INJECTION_ERROR!>extra<!>: Int): LoginScreen
}

// Missing parameter
@AssistedInject
class CountedLoginScreen(@Assisted val token: String, @Assisted val count: Int, val api: Long)

@DependencyGraph
interface MissingParameterGraph {
  fun <!ASSISTED_INJECTION_ERROR!>createLoginScreen<!>(token: String): CountedLoginScreen
}

// Parameter name mismatch
@DependencyGraph
interface NameMismatchGraph {
  fun <!ASSISTED_INJECTION_ERROR!>createLoginScreen<!>(id: String): LoginScreen

  // Valid. FIR reports nothing here.
  fun createLoginScreenWithToken(token: String): LoginScreen
}

// No-arg function for a target with @Assisted parameters
@DependencyGraph
interface NoArgFunctionGraph {
  fun <!ASSISTED_INJECTION_ERROR!>loginScreen<!>(): LoginScreen

  // Valid. FIR reports nothing here.
  fun newClock(): Clock
}

// Property for a target with @Assisted parameters
@DependencyGraph
interface PropertyGraph {
  val <!ASSISTED_INJECTION_ERROR!>loginScreen<!>: LoginScreen

  // Valid. FIR reports nothing here.
  val clock: Clock
}

// @OptionalBinding
@DependencyGraph
interface OptionalBindingGraph {
  @OptionalBinding
  fun <!DEPENDENCY_GRAPH_ERROR!>createLoginScreen<!>(token: String): LoginScreen
}

// Qualifier
@DependencyGraph
interface QualifierGraph {
  <!DEPENDENCY_GRAPH_ERROR!>@Named("login")<!>
  fun createLoginScreen(token: String): LoginScreen

  // A qualified accessor requests a separately provided binding, so it stays an accessor.
  @Named("clock") val clock: Clock

  @Provides @Named("clock") fun provideClock(): Clock = Clock(0L)
}

// Receiver and context parameters
@DependencyGraph
interface ReceiverAndContextGraph {
  fun <!DEPENDENCY_GRAPH_ERROR!>Int<!>.createLoginScreen(token: String): LoginScreen

  context(<!DEPENDENCY_GRAPH_ERROR!>scope<!>: Long)
  fun createLoginScreenInContext(token: String): LoginScreen
}

// Scoped
@DependencyGraph(AppScope::class)
interface ScopedGraph {
  <!SCOPED_GRAPH_ACCESSOR!>@SingleIn(AppScope::class)<!>
  fun createLoginScreen(token: String): LoginScreen

  <!SCOPED_GRAPH_ACCESSOR!>@SingleIn(AppScope::class)<!>
  val clock: Clock
}

// Suspend
@DependencyGraph
interface SuspendGraph {
  suspend fun <!DEPENDENCY_GRAPH_ERROR!>createLoginScreen<!>(token: String): LoginScreen

  suspend fun <!DEPENDENCY_GRAPH_ERROR!>newClock<!>(): Clock
}

// Type parameters
@AssistedInject
class Box<T>(@Assisted val value: T)

@DependencyGraph
interface TypeParametersGraph {
  fun <T> <!DEPENDENCY_GRAPH_ERROR!>createBox<!>(value: T): Box<T>

  // Valid. FIR reports nothing here.
  fun createStringBox(value: String): Box<String>
}
