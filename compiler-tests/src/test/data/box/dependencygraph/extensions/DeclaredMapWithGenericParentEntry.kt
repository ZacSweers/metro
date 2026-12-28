class Entry

@BindingContainer
class Entries<T : Any>(private val create: () -> T) {
  @Provides @IntoMap @StringKey("parent") @SingleIn(AppScope::class)
  fun parentEntry(): T = create()
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val entries: Map<String, Entry>
  val child: ChildGraph

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes entries: Entries<Entry>): AppGraph
  }
}

@GraphExtension
interface ChildGraph {
  @Multibinds val providers: Map<String, () -> Entry>
  val entries: Map<String, Entry>

  @Provides @IntoMap @StringKey("child") fun childEntry(): Entry = Entry()
}

fun box(): String {
  val app = createGraphFactory<AppGraph.Factory>().create(Entries(::Entry))
  val child = app.child
  val providers = child.providers
  val entries = child.entries
  assertEquals(setOf("parent", "child"), providers.keys)
  assertEquals(providers.keys, entries.keys)
  assertEquals(setOf("parent"), app.entries.keys)
  assertSame(app.entries.getValue("parent"), providers.getValue("parent")())
  assertSame(app.entries.getValue("parent"), entries.getValue("parent"))
  assertNotSame(entries.getValue("child"), providers.getValue("child")())
  return "OK"
}
