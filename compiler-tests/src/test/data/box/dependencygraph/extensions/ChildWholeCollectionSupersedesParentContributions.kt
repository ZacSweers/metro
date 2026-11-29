// A graph extension's whole Set or Map replaces the parent's multibinding for the same key, like
// any other child binding replaces a parent binding. The parent keeps its own multibinding.

@DependencyGraph
interface AppGraph {
  val strings: Set<String>
  val ints: Map<String, Int>

  @Provides @IntoSet fun provideParent(): String = "parent"

  @Provides @IntoMap @StringKey("parent") fun provideParentInt(): Int = 1

  fun child(): ChildGraph
}

@GraphExtension
interface ChildGraph {
  val strings: Set<String>
  val ints: Map<String, Int>

  @Provides fun provideStrings(): Set<String> = setOf("child")

  @Provides fun provideInts(): Map<String, Int> = mapOf("child" to 2)
}

// Scoped parent contributions are replaced too.
@SingleIn(AppScope::class)
@DependencyGraph(AppScope::class)
interface ScopedAppGraph {
  val strings: Set<String>

  @SingleIn(AppScope::class) @Provides @IntoSet fun provideParent(): String = "parent"

  fun child(): ScopedChildGraph
}

@GraphExtension
interface ScopedChildGraph {
  val strings: Set<String>

  @Provides fun provideStrings(): Set<String> = setOf("child")
}

// So is a parent's @Multibinds declaration.
@DependencyGraph
interface DeclaringAppGraph {
  @Multibinds(allowEmpty = true) val strings: Set<String>

  fun child(): DeclaringChildGraph
}

@GraphExtension
interface DeclaringChildGraph {
  val strings: Set<String>

  @Provides fun provideStrings(): Set<String> = setOf("child")
}

// @Binds and contributed parent contributions are replaced too.
interface Contributed

@ContributesIntoSet(AppScope::class)
@Inject
class ContributedImpl : Contributed

@Inject class BoundImpl : Contributed

@DependencyGraph(AppScope::class)
interface ContributingAppGraph {
  val contributed: Set<Contributed>

  @Binds @IntoSet val BoundImpl.bind: Contributed

  fun child(): ContributingChildGraph
}

@GraphExtension
interface ContributingChildGraph {
  val contributed: Set<Contributed>

  @Provides fun provideContributed(): Set<Contributed> = emptySet()
}

// The closest graph wins. The leaf sees the middle graph's set over the root's contributions.
@DependencyGraph
interface RootGraph {
  val strings: Set<String>

  @Provides @IntoSet fun provideRoot(): String = "root"

  fun middle(): MiddleGraph
}

@GraphExtension
interface MiddleGraph {
  val strings: Set<String>

  @Provides fun provideStrings(): Set<String> = setOf("middle")

  fun leaf(): LeafGraph
}

@GraphExtension
interface LeafGraph {
  val strings: Set<String>
}

fun box(): String {
  val app = createGraph<AppGraph>()
  assertEquals(setOf("parent"), app.strings)
  assertEquals(mapOf("parent" to 1), app.ints)
  assertEquals(setOf("child"), app.child().strings)
  assertEquals(mapOf("child" to 2), app.child().ints)

  val scopedApp = createGraph<ScopedAppGraph>()
  assertEquals(setOf("parent"), scopedApp.strings)
  assertEquals(setOf("child"), scopedApp.child().strings)

  val declaringApp = createGraph<DeclaringAppGraph>()
  assertEquals(emptySet(), declaringApp.strings)
  assertEquals(setOf("child"), declaringApp.child().strings)

  val contributingApp = createGraph<ContributingAppGraph>()
  assertEquals(2, contributingApp.contributed.size)
  assertEquals(emptySet(), contributingApp.child().contributed)

  val root = createGraph<RootGraph>()
  assertEquals(setOf("root"), root.strings)
  assertEquals(setOf("middle"), root.middle().strings)
  assertEquals(setOf("middle"), root.middle().leaf().strings)
  return "OK"
}
