// MIN_COMPILER_VERSION: 2.3.20
// METRO_JVM_ONLY
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// MAX_GENERATED_CLASS_NAME_LENGTH: 96

// MODULE: lib
// COMPANION_MODE: COMPANION_OBJECT
// FILE: Library.kt

interface Plugin

// These qualifiers also collide in the shortened provider name.
@Inject
@ContributesIntoSet(AppScope::class, binding<@Named("Aa") Plugin>())
@ContributesIntoSet(AppScope::class, binding<@Named("BB") Plugin>())
class SharedPlugin(val value: String) : Plugin

// MODULE: main(lib)
// COMPANION_MODE: COMPANION_OBJECT
// FILE: Graph.kt

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Named("Aa") val first: Set<Plugin>
  @Named("BB") val second: Set<Plugin>

  @Provides fun value(): String = "plugin"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertIs<SharedPlugin>(graph.first.single())
  assertIs<SharedPlugin>(graph.second.single())

  // The second provider needs a counter even though both names fill the byte budget.
  val origin = SharedPlugin::class.java
  val container = Class.forName(origin.name + "Contributions\$ToAppScope", false, origin.classLoader)
  val factories = container.declaredClasses.filter { it.simpleName.endsWith("MetroFactory") }
  assertEquals(2, factories.size)
  for (factory in factories) {
    val companion = factory.declaredClasses.single { it.simpleName == "Companion" }
    val binaryName = companion.name.substringAfterLast('.')
    assertTrue(binaryName.encodeToByteArray().size <= 96, binaryName)
  }
  return "OK"
}
