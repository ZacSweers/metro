// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// A class key needs a specific class, even when the annotation defaults to Nothing::class.
import kotlin.reflect.KClass

@Target(AnnotationTarget.FUNCTION, AnnotationTarget.TYPE)
@MapKey(implicitClassKey = true)
annotation class CustomKey(val type: KClass<*> = Nothing::class)

<!MAP_KEY_IMPLICIT_CLASS_KEY_ERROR!>@ClassKey<!>
@ContributesIntoMap(AppScope::class)
fun implicit(): String = "implicit"

@ContributesIntoMap(AppScope::class, binding<<!MAP_KEY_IMPLICIT_CLASS_KEY_ERROR!>@ClassKey<!> String>())
fun implicitBinding(): String = "implicit"

<!MAP_KEY_IMPLICIT_CLASS_KEY_ERROR!>@CustomKey<!>
@ContributesIntoMap(AppScope::class)
fun customImplicit(): String = "implicit"

@ContributesIntoMap(AppScope::class, binding<<!MAP_KEY_IMPLICIT_CLASS_KEY_ERROR!>@CustomKey<!> CharSequence>())
fun customImplicitBinding(): String = "implicit"

@ClassKey(<!MAP_KEY_IMPLICIT_CLASS_KEY_ERROR!>Nothing::class<!>)
@ContributesIntoMap(AppScope::class)
fun sentinel(): String = "sentinel"

@ContributesIntoMap(AppScope::class, binding<@CustomKey(type = <!MAP_KEY_IMPLICIT_CLASS_KEY_ERROR!>Nothing::class<!>) String>())
fun customSentinel(): String = "sentinel"

@CustomKey(type = String::class)
@ContributesIntoMap(AppScope::class)
fun explicitKey(): String = "ok"

@ContributesIntoMap(AppScope::class, binding<@ClassKey(value = String::class) String>())
fun explicitBindingKey(): String = "ok"
