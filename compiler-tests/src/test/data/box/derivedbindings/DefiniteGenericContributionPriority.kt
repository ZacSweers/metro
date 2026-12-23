// MODULE: lib
interface Encoder<T> {
  val label: String
}

@ContributesBinding(AppScope::class)
@Inject
class Fallback<T> : Encoder<T> {
  override val label = "fallback"
}

@ContributesBinding(AppScope::class, priority = 1)
@Inject
class NonNull<T> : Encoder<T & Any> {
  override val label = "non-null"
}

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface Example {
  val nullable: Encoder<String?>
}

fun box(): String {
  assertEquals("fallback", createGraph<Example>().nullable.label)
  return "OK"
}
