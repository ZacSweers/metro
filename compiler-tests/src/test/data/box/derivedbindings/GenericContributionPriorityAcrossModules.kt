// MODULE: lib
interface Formatter<T> {
  val label: String
}

@ContributesBinding(AppScope::class)
@Inject
class Fallback<T : Number> : Formatter<T> {
  override val label = "fallback"
}

@ContributesBinding(AppScope::class, priority = 1)
@Inject
class Preferred<N : Number> : Formatter<N> {
  override val label = "preferred"
}

// This binding has a higher priority but accepts different types.
@ContributesBinding(AppScope::class, priority = 2)
@Inject
class Text<S : CharSequence> : Formatter<S> {
  override val label = "text"
}

@Named("other")
@ContributesBinding(AppScope::class)
@Inject
class Other<T : Number> : Formatter<T> {
  override val label = "other"
}

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface AppGraph {
  val numbers: Formatter<Int>
  val strings: Formatter<String>
  @Named("other") val other: Formatter<Int>
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertEquals("preferred", graph.numbers.label)
  assertEquals("text", graph.strings.label)
  assertEquals("other", graph.other.label)
  return "OK"
}
