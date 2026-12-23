// ENABLE_KCLASS_TO_CLASS_INTEROP

import kotlin.reflect.KClass

@Inject class Labels : Map<KClass<*>, String> by mapOf(String::class to "text")

@DependencyGraph
interface AppGraph {
  @Binds val Labels.bindLabels: Map<KClass<*>, String>

  val labels: Map<Class<*>, String>
}

fun box(): String {
  val labels = createGraph<AppGraph>().labels
  assertEquals("text", labels.getValue(String::class.java))
  return "OK"
}
