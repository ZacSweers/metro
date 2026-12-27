// METRO_JVM_ONLY
// WITH_STDLIB
// MODULE: lib
// FILE: Library.kt

class Foo

@BindingContainer
object Sources {
  @Provides fun items(): Map<String, Provider<Foo>> = mapOf("x" to providerOf(Foo()))
}

// MODULE: main(lib)
// FILE: Caller.kt

// A caller must invoke the provider before treating the entry as Foo.
@Suppress("DEPRECATION_ERROR")
fun read(): Foo {
  val entry = Sources.ItemsMetroFactory.create().invoke().getValue("x")
  val item: Foo = <!INITIALIZER_TYPE_MISMATCH!>entry<!>
  return item
}
