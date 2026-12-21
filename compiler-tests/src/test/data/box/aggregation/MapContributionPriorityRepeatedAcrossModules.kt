// MODULE: lib
interface Handler

@Inject
@ContributesIntoMap(AppScope::class, binding = binding<@StringKey("first") Handler>(), priority = -1)
@ContributesIntoMap(AppScope::class, binding = binding<@StringKey("second") Handler>(), priority = 1)
class SharedHandler : Handler

// MODULE: main(lib)
@Inject
@StringKey("first")
@ContributesIntoMap(AppScope::class, priority = 0)
class FirstHandler : Handler

@Inject
@StringKey("second")
@ContributesIntoMap(AppScope::class, priority = 0)
class SecondHandler : Handler

@DependencyGraph(AppScope::class)
interface AppGraph {
  val handlers: Map<String, Handler>
}

fun box(): String {
  val handlers = createGraph<AppGraph>().handlers
  assertIs<FirstHandler>(handlers.getValue("first"))
  assertIs<SharedHandler>(handlers.getValue("second"))
  return "OK"
}
