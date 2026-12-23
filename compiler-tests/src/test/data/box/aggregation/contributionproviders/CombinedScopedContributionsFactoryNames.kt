// MIN_COMPILER_VERSION: 2.3.20
// METRO_JVM_ONLY
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

abstract class OtherScope

interface Reader
interface Writer

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<Reader>())
@ContributesBinding(OtherScope::class, binding = binding<Writer>())
internal class Store(@Named("seed") val seed: Any) : Reader, Writer

@DependencyGraph(AppScope::class)
interface ReadGraph {
  val reader: Reader

  @Provides @Named("seed") fun seed(): Any = object : Reader {}
}

fun box(): String {
  assertTrue(createGraph<ReadGraph>().reader is Store)

  // Older FIR and IR factories pass the seed to a method with the same erased signature.
  val store = Store::class.java
  val container = Class.forName(store.name + "Contributions\$ToAppScope", false, store.classLoader)
  val methods = container.declaredMethods.map { it.name }
  val factories = container.declaredClasses.map { it.simpleName }
  assertFalse("provideStoreAsReader" in methods)
  assertFalse("providesStore" in methods)
  assertFalse("ProvideStoreAsReaderMetroFactory" in factories)
  assertFalse("ProvidesStoreMetroFactory" in factories)
  return "OK"
}
