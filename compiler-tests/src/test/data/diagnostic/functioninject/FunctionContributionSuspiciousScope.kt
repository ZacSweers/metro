// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT

// Metro warns when a function uses a scope annotation as its aggregation scope.
@Scope
annotation class Singleton

@ContributesIntoSet(<!SUSPICIOUS_AGGREGATION_SCOPE!>Singleton::class<!>)
fun value(): String = "value"
