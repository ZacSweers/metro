// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

abstract class OtherScope

interface Reader
interface Writer

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<Reader>())
@ContributesBinding(OtherScope::class, binding = binding<Writer>())
class <!DUPLICATE_BINDING!>Store<!> : Reader, Writer

@DependencyGraph(AppScope::class, additionalScopes = [OtherScope::class])
interface CombinedGraph {
  val reader: Reader

  // A user provider with the same key must still conflict with the generated one.
  @Provides
  @SingleIn(AppScope::class)
  @Named("metro_scoped_Store")
  fun conflictingProvider(): Any? = null
}
