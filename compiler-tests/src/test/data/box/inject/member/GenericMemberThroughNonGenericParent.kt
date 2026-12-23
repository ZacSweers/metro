// GENERATE_CLASSES_IN_IR: false
// MODULE: lib

interface Marker

@HasMemberInjections
abstract class Base<T : Any> {
  @Inject @Named("inherited") var value: T? = null
}

@HasMemberInjections
abstract class Middle : Base<String>()

// Each leaf needs a declared injection for FIR to generate its own MetroMembersInjector.
@Inject class LocalMarkerFirst : Marker, Middle() {
  @Inject var local: String? = null
}

@Inject class LocalParentFirst : Middle(), Marker {
  @Inject var local: String? = null
}

// MODULE: main(lib)

@Inject class BinaryMarkerFirst : Marker, Middle() {
  @Inject var local: String? = null
}

@Inject class BinaryParentFirst : Middle(), Marker {
  @Inject var local: String? = null
}

@DependencyGraph
interface AppGraph {
  val localMarkerFirst: LocalMarkerFirst
  val localParentFirst: LocalParentFirst
  val binaryMarkerFirst: BinaryMarkerFirst
  val binaryParentFirst: BinaryParentFirst

  @Provides fun local(): String? = "local"
  @Provides @Named("inherited") fun value(): String? = "injected"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertEquals("injected", graph.localMarkerFirst.value)
  assertEquals("injected", graph.localParentFirst.value)
  assertEquals("injected", graph.binaryMarkerFirst.value)
  assertEquals("injected", graph.binaryParentFirst.value)
  return "OK"
}
