// RENDER_DIAGNOSTICS_FULL_TEXT
// GENERATE_ASSISTED_FACTORIES

class Token
class Copy(val source: Token)

@AssistedInject
class Product(val token: Token, @Assisted val <!ASSISTED_INJECTION_ERROR!>copy<!>: Copy = Copy(token))
