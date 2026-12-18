// WITH_SAMPLE_EXTENSIONS
// GENERATE_CLASSES_IN_IR: false

package test

@Target(AnnotationTarget.CLASS)
annotation class GenerateGraphFactory

@ContributesTo(AppScope::class)
interface TextComponent {
  val text: String
}

@GenerateGraphFactory
class First

@GenerateGraphFactory
class Second

fun box(): String {
  val first = createGraphFactory<First.AppGraph.Factory>().create("first")
  val second = createGraphFactory<Second.AppGraph.Factory>().create("second")
  assertEquals("first", first.text)
  assertEquals("second", second.text)
  return "OK"
}
