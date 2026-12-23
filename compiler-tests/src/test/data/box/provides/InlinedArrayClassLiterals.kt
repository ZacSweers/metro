// METRO_JVM_ONLY
// MODULE: lib
// FILE: Bindings.kt
import kotlin.reflect.KClass

@BindingContainer
object Bindings {
  @Provides @Named("strings") fun strings(): KClass<*> = Array<String>::class
  @Provides @Named("nested") fun nested(): KClass<*> = Array<Array<String>>::class
  @Provides @Named("ints") fun ints(): KClass<*> = IntArray::class
  @Provides @Named("string") fun string(): KClass<*> = String::class
}

interface Literals {
  @get:Named("strings") val strings: KClass<*>
  @get:Named("nested") val nested: KClass<*>
  @get:Named("ints") val ints: KClass<*>
  @get:Named("string") val string: KClass<*>
}

// Keep providers in a separate graph so the scalar getters can't reuse them.
interface LiteralProviders {
  @get:Named("strings") val strings: Provider<KClass<*>>
  @get:Named("nested") val nested: Provider<KClass<*>>
  @get:Named("ints") val ints: Provider<KClass<*>>
  @get:Named("string") val string: Provider<KClass<*>>
}

// MODULE: control(lib)
// ENABLE_PROVIDER_INLINING: false
// FILE: Control.kt
@DependencyGraph(bindingContainers = [Bindings::class])
interface Control : Literals

@DependencyGraph(bindingContainers = [Bindings::class])
interface ControlProviders : LiteralProviders

// MODULE: main(lib, control)
// ENABLE_PROVIDER_INLINING: true
// FILE: Test.kt
@DependencyGraph(bindingContainers = [Bindings::class])
interface Graph : Literals

@DependencyGraph(bindingContainers = [Bindings::class])
interface Providers : LiteralProviders

fun box(): String {
  checkLiterals(createGraph<Control>(), createGraph<ControlProviders>())
  checkLiterals(createGraph<Graph>(), createGraph<Providers>())
  return "OK"
}

private fun checkLiterals(values: Literals, providers: LiteralProviders) {
  for (strings in listOf(values.strings, providers.strings())) {
    assertEquals(Array<String>::class, strings)
    assertEquals(String::class.java, strings.java.componentType)
  }

  for (nested in listOf(values.nested, providers.nested())) {
    assertEquals(Array<Array<String>>::class, nested)
    assertEquals(Array<String>::class.java, nested.java.componentType)
    assertEquals(String::class.java, nested.java.componentType.componentType)
  }

  for (ints in listOf(values.ints, providers.ints())) {
    assertEquals(IntArray::class, ints)
    assertEquals(Int::class.javaPrimitiveType, ints.java.componentType)
  }

  assertEquals(String::class, values.string)
  assertEquals(String::class, providers.string())
}
