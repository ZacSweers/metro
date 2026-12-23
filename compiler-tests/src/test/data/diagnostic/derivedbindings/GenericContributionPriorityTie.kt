// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// ENABLE_DERIVED_BINDINGS
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// MIN_COMPILER_VERSION: 2.3.20

interface Cache<T>

@ContributesBinding(AppScope::class, priority = 1)
@Inject
class First<T> : Cache<T>

@ContributesBinding(AppScope::class, priority = 1)
@Inject
class Second<U> : Cache<U>

@DependencyGraph(AppScope::class)
interface <!AMBIGUOUS_DERIVED_BINDING!>AppGraph<!> {
  val cache: Cache<String>
}
