// RUN_PIPELINE_TILL: FIR2IR
// ENABLE_SUSPEND_PROVIDERS
// ENABLE_DERIVED_BINDINGS

// The child asks whether Cache needs suspension before the parent graph is sealed.
abstract class ParentScope private constructor()

class Encoder<T>

@SingleIn(ParentScope::class)
@Inject
class Cache(val encoder: Encoder<String>)

@GraphExtension
interface ChildGraph {
  val cache: Cache
}

@DependencyGraph(ParentScope::class)
interface <!DIVERGENT_DERIVED_BINDING!>ParentGraph<!> {
  val child: ChildGraph

  @Provides fun <T> wrapped(inner: Encoder<List<T>>): Encoder<T> = Encoder()
}
