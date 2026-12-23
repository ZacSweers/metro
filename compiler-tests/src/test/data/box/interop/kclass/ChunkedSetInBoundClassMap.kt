// ENABLE_KCLASS_TO_CLASS_INTEROP
// MULTIBINDING_CHUNK_SIZE: 2

import kotlin.reflect.KClass

@SingleIn(AppScope::class)
@Inject
class Registry(@Named("alias") val entries: Provider<Map<Class<*>, Set<Int>>>)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val registry: Registry

  @Binds @Named("alias") val Map<Class<*>, Set<Int>>.alias: Map<Class<*>, Set<Int>>

  @Provides fun entries(items: Set<Int>): Map<KClass<*>, Set<Int>> = mapOf(String::class to items)

  @Provides @IntoSet fun first(): Int = 1
  @Provides @IntoSet fun second(): Int = 2
  @Provides @ElementsIntoSet fun batch(): List<Int> = listOf(3)
}

fun box(): String {
  val entries = createGraph<AppGraph>().registry.entries()
  assertEquals(setOf(1, 2, 3), entries.getValue(String::class.java))
  return "OK"
}
