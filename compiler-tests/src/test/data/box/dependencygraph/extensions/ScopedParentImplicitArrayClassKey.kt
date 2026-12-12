import kotlin.reflect.KClass

@DependencyGraph(AppScope::class)
interface Parent {
  val child: Child

  @Provides fun strings(): Array<String> = arrayOf("OK")

  @SingleIn(AppScope::class)
  @Provides
  @IntoMap
  @ClassKey
  fun entry(strings: Array<String>): String = strings.single()
}

@GraphExtension
interface Child {
  val map: Map<KClass<*>, String>
}

fun box(): String = createGraph<Parent>().child.map.getValue(arrayOf<String>()::class)
