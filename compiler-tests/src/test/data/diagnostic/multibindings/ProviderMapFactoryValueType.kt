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

fun consume(foo: Foo) {}

// A caller must invoke the provider before passing the entry as Foo.
@Suppress("DEPRECATION_ERROR")
fun read() {
  val entry = Sources.ItemsMetroFactory.create().invoke().getValue("x")
  consume(<!ARGUMENT_TYPE_MISMATCH!>entry<!>)
}
