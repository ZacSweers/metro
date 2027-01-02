// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// Disabling providers in the app cannot expose the library's hidden Message wrapper.
// MODULE: lib
// GENERATE_CONTRIBUTION_PROVIDERS: true
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// FILE: Message.kt
@ContributesIntoSet(AppScope::class)
fun message(): String = "OK"

// MODULE: main(lib)
// GENERATE_CONTRIBUTION_PROVIDERS: false
// FILE: Main.kt
@Inject class Consumer(val message: <!NON_EXPOSED_IMPL_TYPE!>Message<!>)

interface Bindings {
  @Binds fun message(): <!BINDS_ERROR!>Message<!>
}
