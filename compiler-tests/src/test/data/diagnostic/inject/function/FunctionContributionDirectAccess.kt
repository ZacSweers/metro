// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// GENERATE_CONTRIBUTION_PROVIDERS: true
// RENDER_DIAGNOSTICS_FULL_TEXT

// Generated contribution providers hide Message from both injection and parameterless @Binds.
@Inject
@ContributesIntoSet(AppScope::class)
fun message(): String = "OK"

@Inject
class Consumer(message: <!NON_EXPOSED_IMPL_TYPE!>Message<!>)

interface MessageBindings {
  @Binds fun message(): <!BINDS_ERROR!>Message<!>
}
