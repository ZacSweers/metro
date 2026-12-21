// MODULE: lib
// FILE: AGraph.kt
@DependencyGraph(bindingContainers = [Messages::class])
interface LibraryGraph {
  val text: String
  @Provides fun count(): Int = 1
}

@BindingContainer
object OverrideCount {
  @Provides fun count(): Int = 2
}

fun dynamicText(): String = createDynamicGraph<LibraryGraph>(OverrideCount).text

// FILE: ZBindings.kt
@BindingContainer
@Inject
class Messages {
  @Inject lateinit var label: String
  @Provides fun text(count: Int): String = "count = $count"
}

// MODULE: main(lib)
@DependencyGraph
interface AppGraph {
  val messages: Messages
  @Provides fun label(): String = "OK"
}

fun box(): String {
  assertEquals("count = 2", dynamicText())
  return createGraph<AppGraph>().messages.label
}
