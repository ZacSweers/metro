// ENABLE_KCLASS_TO_CLASS_INTEROP
// MULTIBINDING_CHUNK_SIZE: 2

class Box(val items: Set<Int>)

@SingleIn(AppScope::class) @Inject class Registry(val boxes: Map<Class<*>, Box>)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val registry: Registry

  @Provides @IntoMap @ClassKey(Box::class) fun box(items: Set<Int>): Box = Box(items)

  @Provides @IntoSet fun first(): Int = 1
  @Provides @IntoSet fun second(): Int = 2
  @Provides @ElementsIntoSet fun batch(): List<Int> = listOf(3)
}

fun box(): String {
  val boxes = createGraph<AppGraph>().registry.boxes
  assertEquals(setOf(1, 2, 3), boxes.getValue(Box::class.java).items)
  return "OK"
}
