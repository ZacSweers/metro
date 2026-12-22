// WITH_SAMPLE_EXTENSIONS
// RENDER_DIAGNOSTICS_FULL_TEXT

package test

abstract class TypedScope

interface EntryPoint<T>

interface Intermediate<T> : EntryPoint<T>

@DependencyGraph(TypedScope::class)
interface Graph : <!INCONSISTENT_TYPE_PARAMETER_VALUES!>Intermediate<Int><!>
