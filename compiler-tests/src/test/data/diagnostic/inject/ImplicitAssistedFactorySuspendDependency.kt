// ENABLE_SUSPEND_PROVIDERS
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// The member calls the target's synchronous factory, which can't await suspend dependencies.

@AssistedInject
class AccountCreator(@Assisted val region: String, val database: Int)

@AssistedInject
class LazyAccountCreator(@Assisted val region: String, val database: Lazy<Int>)

@AssistedInject
class MemberInjectedAccountCreator(@Assisted val region: String) {
  @Inject var <!MEMBERS_INJECT_WARNING, MEMBER_INJECTION_OVER_SUSPEND_BINDING!>database<!>: Int = 0
}

// Deferred suspend forms are fine.
@AssistedInject
class DeferredAccountCreator(@Assisted val region: String, val database: suspend () -> Int)

@DependencyGraph
interface ExampleGraph {
  fun <!ASSISTED_FACTORY_SUSPEND_REQUIRED!>createAccountCreator<!>(region: String): AccountCreator

  fun <!ASSISTED_FACTORY_SUSPEND_REQUIRED!>createLazyAccountCreator<!>(region: String): LazyAccountCreator

  fun <!ASSISTED_FACTORY_SUSPEND_REQUIRED!>createMemberInjectedAccountCreator<!>(region: String): MemberInjectedAccountCreator

  fun createDeferredAccountCreator(region: String): DeferredAccountCreator

  @Provides suspend fun provideDatabase(): Int = 7
}

// A suspend binding from the parent graph is rejected in a graph extension too.
@GraphExtension
interface ChildGraph {
  fun <!ASSISTED_FACTORY_SUSPEND_REQUIRED!>createAccountCreator<!>(region: String): AccountCreator

  @GraphExtension.Factory
  fun interface Factory {
    fun create(): ChildGraph
  }
}

@DependencyGraph
interface ParentGraph {
  val childFactory: ChildGraph.Factory

  @Provides suspend fun provideDatabase(): Int = 7
}
