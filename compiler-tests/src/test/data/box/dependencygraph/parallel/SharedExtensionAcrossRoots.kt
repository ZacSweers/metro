// PARALLEL_THREADS: 4

@Inject class Message(val text: String)

@GraphExtension
interface Leaf {
  val message: Message
}

@GraphExtension
interface Child {
  val leaf: Leaf
}

@DependencyGraph
interface Left {
  val child: Child

  @Provides fun text(): String = "left"
}

@DependencyGraph
interface Right {
  val child: Child

  @Provides fun text(): String = "right"
}

@DependencyGraph
interface Shorter {
  val leaf: Leaf

  @Provides fun text(): String = "short"
}

fun box(): String {
  assertEquals("left", createGraph<Left>().child.leaf.message.text)
  assertEquals("right", createGraph<Right>().child.leaf.message.text)
  assertEquals("short", createGraph<Shorter>().leaf.message.text)
  return "OK"
}
