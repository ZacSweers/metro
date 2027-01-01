// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// Enabling providers in the app leaves the library's Message wrapper injectable.
// MODULE: lib
// GENERATE_CONTRIBUTION_PROVIDERS: false
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// FILE: Message.kt
@ContributesIntoSet(AppScope::class)
fun message(): String = "OK"

// MODULE: main(lib)
// GENERATE_CONTRIBUTION_PROVIDERS: true
// FILE: Main.kt
@Inject class Consumer(val message: Message)
