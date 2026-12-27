// RENDER_DIAGNOSTICS_FULL_TEXT
// METRO_JVM_ONLY
// WITH_DAGGER

// MODULE: lib
// DISABLE_METRO
// FILE: External.kt

@javax.inject.Qualifier
@Retention(AnnotationRetention.SOURCE)
annotation class ExternalQualifier

@javax.inject.Scope
@Retention(AnnotationRetention.BINARY)
annotation class ExternalScope

// FILE: JavaScope.java
@javax.inject.Scope
@java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.SOURCE)
public @interface JavaScope {}

// FILE: JavaQualifier.java
@javax.inject.Qualifier
public @interface JavaQualifier {}

// MODULE: main(lib)
// FILE: Consumer.kt

typealias Alias = ExternalQualifier

<!INVALID_ANNOTATION_RETENTION!>@JavaScope<!>
@Inject
class Consumer(<!INVALID_ANNOTATION_RETENTION!>@Alias<!> value: String)

@ExternalScope
@Inject
class Other(@JavaQualifier value: String)
