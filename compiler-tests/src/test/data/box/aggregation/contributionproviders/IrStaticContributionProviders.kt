// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// METRO_JVM_ONLY
// GENERATE_CLASSES_IN_IR: true
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

import java.lang.reflect.Modifier

interface Reader
interface Writer

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<Reader>())
@ContributesBinding(AppScope::class, binding = binding<Writer>())
internal class Store : Reader, Writer

fun box(): String {
  val store = Store::class.java
  val container = Class.forName(store.name + "Contributions\$ToAppScope", false, store.classLoader)
  val providers = container.declaredMethods.filter { it.name.startsWith("provide") }
  // Both aliases and the synthetic scoped provider keep their static JVM entry points.
  assertEquals(3, providers.size)
  for (provider in providers) {
    assertTrue(Modifier.isStatic(provider.modifiers), provider.toString())
  }
  return "OK"
}
