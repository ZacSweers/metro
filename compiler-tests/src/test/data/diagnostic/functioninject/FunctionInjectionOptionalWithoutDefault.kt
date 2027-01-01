// ENABLE_TOP_LEVEL_FUNCTION_INJECTION

@Inject
fun welcome(@OptionalBinding message: <!OPTIONAL_BINDING_ERROR!>String<!>): String = message
