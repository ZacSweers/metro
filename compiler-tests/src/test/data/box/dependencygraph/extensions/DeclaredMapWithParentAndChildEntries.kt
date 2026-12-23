class Entry

@DependencyGraph(AppScope::class)
interface AppGraph {
  val entries: Map<String, Entry>
  val child: ChildGraph

  @Provides @IntoMap @StringKey("parent") @SingleIn(AppScope::class)
  fun parentEntry(): Entry = Entry()
}

@GraphExtension
interface ChildGraph {
  @Multibinds val providers: Map<String, () -> Entry>
  val entries: Map<String, Entry>

  @Provides @IntoMap @StringKey("child") fun childEntry(): Entry = Entry()
}

fun box(): String {
  val app = createGraph<AppGraph>()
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
