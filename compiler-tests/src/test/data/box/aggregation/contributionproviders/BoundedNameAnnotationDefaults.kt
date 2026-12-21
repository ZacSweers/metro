// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: api
@Qualifier
@Target(AnnotationTarget.TYPE, AnnotationTarget.PROPERTY, AnnotationTarget.FUNCTION)
annotation class Route(val id: UInt = 4294967295u)

@MapKey
@Target(AnnotationTarget.TYPE, AnnotationTarget.PROPERTY, AnnotationTarget.FUNCTION)
annotation class RouteKey(val value: String = "default")

interface RouteHandler {
  val text: String
}

// MODULE: lib(api)
// MAX_GENERATED_CLASS_NAME_LENGTH: 135

@ContributesBinding(AppScope::class, binding = binding<@Route RouteHandler>())
@ContributesBinding(AppScope::class, binding = binding<@Route(1u) RouteHandler>())
@ContributesIntoMap(AppScope::class, binding = binding<@RouteKey RouteHandler>())
@ContributesIntoMap(AppScope::class, binding = binding<@RouteKey("other") RouteHandler>())
@Inject
internal class RouteHandlerWithALongNameThatForcesProviderNamesToBeShortened : RouteHandler {
  override val text = "OK"
}

// MODULE: main(api, lib)

@DependencyGraph(AppScope::class)
interface Graph {
  @Route(4294967295u) val explicit: RouteHandler
  @Route val omitted: RouteHandler
  @Route(1u) val other: RouteHandler
  val handlers: Map<String, RouteHandler>
}

fun box(): String {
  val graph = createGraph<Graph>()
  assertEquals("OK", graph.explicit.text)
  assertEquals("OK", graph.omitted.text)
  assertEquals("OK", graph.other.text)
  assertEquals(setOf("default", "other"), graph.handlers.keys)
  return "OK"
}
