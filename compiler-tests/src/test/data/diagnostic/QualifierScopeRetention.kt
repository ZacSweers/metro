// RENDER_DIAGNOSTICS_FULL_TEXT

@Qualifier
@Retention(AnnotationRetention.SOURCE)
annotation class <!INVALID_ANNOTATION_RETENTION!>SourceQualifier<!>

@Retention(value = AnnotationRetention.SOURCE)
@Scope
annotation class <!INVALID_ANNOTATION_RETENTION!>UnusedSourceScope<!>

// The declaration owns the diagnostic, even when a qualifier is used more than once.
@Inject
class Consumer(@SourceQualifier first: String, @SourceQualifier second: String)

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BinaryQualifier

@Scope
@Retention(AnnotationRetention.BINARY)
annotation class BinaryScope

@Qualifier
annotation class DefaultQualifier

@Scope
@Retention(AnnotationRetention.RUNTIME)
annotation class RuntimeScope

@Retention(AnnotationRetention.SOURCE)
annotation class Unrelated

@MapKey
@Retention(AnnotationRetention.SOURCE)
annotation class SourceMapKey(val value: String)
