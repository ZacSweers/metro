// MODULE: lib
interface Encoder<T>

@ContributesBinding(AppScope::class)
@Inject
class NonNull<T> : Encoder<T & Any>

// MODULE: main(lib)
class Missing : Encoder<String?>

@Inject
class Consumer(val encoder: Encoder<String?> = Missing())

@DependencyGraph(AppScope::class)
interface Example {
  val consumer: Consumer
  val encoder: Encoder<String>
}

fun box(): String {
  val graph = createGraph<Example>()
  assertTrue(graph.consumer.encoder is Missing)
  assertTrue(graph.encoder is NonNull<*>)
  return "OK"
}
