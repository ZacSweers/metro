// ENABLE_DERIVED_BINDINGS

class Holder<T>(val name: String)

// The graph supplies A. The request for list supplies B.
interface BaseBindings<A> {
  @Provides fun <B> list(b: Holder<B>): List<Holder<B>> = listOf(b)

  @Provides fun plain(a: Holder<A>): Set<Holder<A>> = setOf(a)
}

@DependencyGraph
interface AppGraph : BaseBindings<String> {
  val list: List<Holder<Int>>
  val plain: Set<Holder<String>>

  @Provides fun string(): Holder<String> = Holder("string")

  @Provides fun int(): Holder<Int> = Holder("int")
}
