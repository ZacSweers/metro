// An abstract parent graph function with @Provides or @Includes parameters creates a graph
// extension that has no @GraphExtension.Factory. Each scenario below uses its own graphs.

// @Provides parameters bind in the child. The parent keeps its own bindings, and each call
// creates a new child.
@Inject class Greeter(val input: String, val count: Int)

@GraphExtension
interface ProvidesChildGraph {
  val input: String
  val greeter: Greeter
}

@Inject class Holder(val child: ProvidesChildGraph)

@DependencyGraph
interface ProvidesParentGraph {
  @Provides fun provideCount(): Int = 3

  @Provides fun suppliedChild(): ProvidesChildGraph =
    object : ProvidesChildGraph {
      override val input = "supplied"
      override val greeter = Greeter(input, 0)
    }

  val holder: Holder

  fun createChild(@Provides input: String): ProvidesChildGraph
}

// @Includes parameters contribute a binding container and a plain class's accessors.
@BindingContainer
class ChildBindings(private val prefix: String) {
  @Provides fun provideMessage(count: Int): String = "$prefix$count"
}

class Settings(val enabled: Boolean)

@GraphExtension
interface IncludesChildGraph {
  val message: String
  val enabled: Boolean
}

@DependencyGraph
interface IncludesParentGraph {
  @Provides fun provideCount(): Int = 3

  fun createChild(@Includes bindings: ChildBindings, @Includes settings: Settings): IncludesChildGraph
}

// A child can create its own child with an implicit factory function.
@GraphExtension
interface ChainedGrandchildGraph {
  val name: String
  val id: Long
  val count: Int
}

@GraphExtension
interface ChainedChildGraph {
  val name: String

  fun createGrandchild(@Provides id: Long): ChainedGrandchildGraph
}

@DependencyGraph
interface ChainedParentGraph {
  @Provides fun provideCount(): Int = 3

  fun createChild(@Provides name: String): ChainedChildGraph
}

// Two parent graphs can create the same child with different inputs.
@GraphExtension
interface SharedChildGraph {
  val label: String
}

@DependencyGraph
interface FirstParent {
  fun createChild(@Provides label: String): SharedChildGraph
}

@DependencyGraph
interface SecondParent {
  @Provides fun provideLabel(prefix: Char, id: Int): String = "$prefix$id"

  fun createChild(@Provides prefix: Char, @Provides id: Int): SharedChildGraph
}

// A function inherited from a plain supertype works.
@GraphExtension
interface InheritedChildGraph {
  val input: String
  val count: Int
}

interface InheritedChildGraphProvider {
  fun createChild(@Provides input: String): InheritedChildGraph
}

@DependencyGraph
interface InheritedParentGraph : InheritedChildGraphProvider {
  @Provides fun provideCount(): Int = 3
}

// A function from a @ContributesTo interface works.
abstract class ContributedParentScope private constructor()

@GraphExtension
interface ContributedChildGraph {
  val input: String
  val count: Int
}

@ContributesTo(ContributedParentScope::class)
interface ContributedChildGraphProvider {
  fun createChild(@Provides input: String): ContributedChildGraph
}

@DependencyGraph(ContributedParentScope::class)
interface ContributedParentGraph {
  @Provides fun provideCount(): Int = 3
}

// The grandchild function is contributed to an extension, so it only merges in IR.
abstract class ContributingChildScope private constructor()

@GraphExtension
interface ContributedGrandchildGraph {
  val name: String
  val id: Long
}

@GraphExtension(ContributingChildScope::class)
interface ContributingChildGraph {
  val name: String
}

@ContributesTo(ContributingChildScope::class)
interface ContributedGrandchildGraphProvider {
  fun createGrandchild(@Provides id: Long): ContributedGrandchildGraph
}

@DependencyGraph
interface ContributingParentGraph {
  fun createChild(@Provides name: String): ContributingChildGraph
}

// A @GraphExtension.Factory reached through an intermediate interface stays a factory.
@GraphExtension
interface IndirectChildGraph {
  val input: String

  @GraphExtension.Factory
  interface Factory {
    fun create(@Provides input: String): IndirectChildGraph
  }
}

interface Factories : IndirectChildGraph.Factory

@DependencyGraph
interface IndirectParentGraph : Factories

// Each child gets its own instance of a binding scoped to the child.
abstract class SessionScope private constructor()

private var sessionsCreated = 0

@SingleIn(SessionScope::class)
@Inject
class Session(val user: String) {
  init {
    sessionsCreated++
  }
}

@GraphExtension(SessionScope::class)
interface SessionChildGraph {
  val session: Session
}

@DependencyGraph(AppScope::class)
interface SessionParentGraph {
  fun createChild(@Provides user: String): SessionChildGraph
}

// Children run their init callbacks and close with their parent.
private val closeableEvents = mutableListOf<String>()

@GraphExtension
interface CloseableChild : CloseableGraph {
  val name: String

  @OnGraphInit fun start() {
    closeableEvents += "start $name"
  }

  @OnGraphClose fun stop() {
    closeableEvents += "stop $name"
  }
}

@DependencyGraph
interface CloseableParent : CloseableGraph {
  fun createChild(@Provides name: String): CloseableChild
}

fun box(): String {
  // @Provides parameters
  val providesParent = createGraph<ProvidesParentGraph>()
  assertEquals("supplied", providesParent.holder.child.input)
  val first = providesParent.createChild("first")
  val second = providesParent.createChild("second")
  assertNotSame(first, second)
  assertEquals("first", first.input)
  assertEquals("second", second.input)
  assertEquals("first", first.greeter.input)
  assertEquals(3, second.greeter.count)

  // @Includes parameters
  val included =
    createGraph<IncludesParentGraph>().createChild(ChildBindings("count="), Settings(true))
  assertEquals("count=3", included.message)
  assertTrue(included.enabled)

  // Chained
  val chainedChild = createGraph<ChainedParentGraph>().createChild("child")
  val chainedGrandchild = chainedChild.createGrandchild(7L)
  assertEquals("child", chainedGrandchild.name)
  assertEquals(7L, chainedGrandchild.id)
  assertEquals(3, chainedGrandchild.count)

  // Two parents
  assertEquals("first", createGraph<FirstParent>().createChild("first").label)
  assertEquals("b2", createGraph<SecondParent>().createChild('b', 2).label)

  // Inherited from supertype
  val inheritedChild = createGraph<InheritedParentGraph>().createChild("hello")
  assertEquals("hello", inheritedChild.input)
  assertEquals(3, inheritedChild.count)

  // Contributed interface
  val contributedParent = createGraph<ContributedParentGraph>()
  val contributedChild = (contributedParent as ContributedChildGraphProvider).createChild("hello")
  assertEquals("hello", contributedChild.input)
  assertEquals(3, contributedChild.count)

  // Contributed to an extension
  val contributingChild = createGraph<ContributingParentGraph>().createChild("child")
  val contributedGrandchild =
    (contributingChild as ContributedGrandchildGraphProvider).createGrandchild(7L)
  assertEquals("child", contributedGrandchild.name)
  assertEquals(7L, contributedGrandchild.id)

  // Indirect factory supertype
  assertEquals("OK", createGraph<IndirectParentGraph>().create("OK").input)

  // Scoped binding
  val sessionParent = createGraph<SessionParentGraph>()
  val alice = sessionParent.createChild("alice")
  assertSame(alice.session, alice.session)
  assertEquals("alice", alice.session.user)
  val bob = sessionParent.createChild("bob")
  assertNotSame(alice.session, bob.session)
  assertEquals("bob", bob.session.user)
  assertEquals(2, sessionsCreated)

  // Closeable
  val closeableParent = createGraph<CloseableParent>()
  closeableParent.createChild("a")
  closeableParent.createChild("b")
  closeableParent.close()
  assertEquals(4, closeableEvents.size)
  assertEquals(setOf("start a", "start b", "stop a", "stop b"), closeableEvents.toSet())
  return "OK"
}
