// An abstract graph member that returns an @AssistedInject class creates it directly. Each
// scenario below uses its own graph.
@Inject class ApiService

@AssistedInject
class LoginScreen(val api: ApiService, @Assisted val token: String)

// Basic: each call creates a new instance with the given parameter.
@DependencyGraph
interface BasicGraph {
  fun createLoginScreen(token: String): LoginScreen
}

// Two members can create the same target.
@DependencyGraph
interface TwoMembersGraph {
  fun create(token: String): LoginScreen

  fun createAgain(token: String): LoginScreen
}

// A member from a @ContributesTo interface works.
abstract class ContributedScope private constructor()

@ContributesTo(ContributedScope::class)
interface ContributedLoginScreenProvider {
  fun createLoginScreen(token: String): LoginScreen
}

@DependencyGraph(ContributedScope::class) interface ContributedGraph

// A member inherited from a plain supertype works, including through a generic supertype.
@AssistedInject
class Box<T>(@Assisted val value: T)

interface LoginScreenProvider {
  fun createLoginScreen(token: String): LoginScreen = error("overridden")
}

interface BoxProvider<T> {
  fun createBox(value: T): Box<T>
}

@DependencyGraph
interface InheritedGraph : LoginScreenProvider, BoxProvider<Lazy<Int>> {
  override fun createLoginScreen(token: String): LoginScreen
}

// A generic target resolves its type parameters from the member's return type.
@AssistedInject
class LabeledBox<T>(@Assisted val value: T, val label: String, val items: List<T>)

@DependencyGraph
interface GenericGraph {
  fun create(value: String): LabeledBox<String>

  fun createInt(value: Int): LabeledBox<Int>

  @Provides fun provideLabel(): String = "label"

  @Provides fun provideStrings(): List<String> = listOf("a")

  @Provides fun provideInts(): List<Int> = listOf(1)
}

// Parameters with the same type match the @Assisted constructor parameters by name.
@AssistedInject
class Greeting(@Assisted val greeting: String, @Assisted val name: String, val suffix: Int)

@DependencyGraph
interface SameTypedGraph {
  // Declared in a different order than the constructor.
  fun createGreeting(name: String, greeting: String): Greeting

  @Provides fun provideSuffix(): Int = 3
}

// The target's @Inject members are injected after construction.
@AssistedInject
class MemberInjectedScreen(@Assisted val token: String) {
  @Inject lateinit var api: ApiService
  @Inject lateinit var label: String
}

@DependencyGraph
interface MemberInjectionGraph {
  fun create(token: String): MemberInjectedScreen

  @Provides fun provideLabel(): CharSequence = "label"

  @Provides fun provideString(label: CharSequence): String = label.toString()
}

// A property or no-arg function works for a target with no @Assisted parameters.
var clocksCreated = 0

@AssistedInject
class Clock(val api: ApiService) {
  init {
    clocksCreated++
  }
}

@DependencyGraph
interface ZeroArgsGraph {
  val clock: Clock

  fun newClock(): Clock
}

// A plain @Includes class still exposes an accessor that returns an @AssistedInject class.
@AssistedInject
class HeldClock(val api: ApiService)

class ClockHolder {
  val clock: HeldClock = HeldClock(ApiService())
}

@DependencyGraph
interface IncludedClassGraph {
  val clockProvider: () -> HeldClock

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes holder: ClockHolder): IncludedClassGraph
  }
}

// A target can have an @AssistedFactory and an implicit member in the same graph.
@Inject @SingleIn(AppScope::class) class ScopedApiService

@AssistedInject
class FactoryScreen(val api: ScopedApiService, @Assisted val token: String) {
  @AssistedFactory
  fun interface Factory {
    fun create(token: String): FactoryScreen
  }
}

@DependencyGraph(AppScope::class)
interface ExplicitFactoryGraph {
  val factory: FactoryScreen.Factory
  val otherFactory: FactoryScreen.Factory

  fun createScreen(token: String): FactoryScreen
}

// A graph extension member can use bindings from its parent.
abstract class ParentScope private constructor()

abstract class LoggedInScope private constructor()

@Inject @SingleIn(ParentScope::class) class ParentApi

@Inject @SingleIn(LoggedInScope::class) class Session

@AssistedInject
class ProfileScreen(val api: ParentApi, val session: Session, @Assisted val userId: String)

@GraphExtension(LoggedInScope::class)
interface LoggedInGraph {
  val session: Session

  fun createProfileScreen(userId: String): ProfileScreen

  @GraphExtension.Factory
  fun interface Factory {
    fun create(): LoggedInGraph
  }
}

@DependencyGraph(ParentScope::class)
interface ExtensionParentGraph {
  val api: ParentApi
  val loggedInGraphFactory: LoggedInGraph.Factory
}

fun box(): String {
  // Basic
  val basic = createGraph<BasicGraph>()
  val first = basic.createLoginScreen("one")
  val second = basic.createLoginScreen("two")
  assertEquals("one", first.token)
  assertEquals("two", second.token)
  assertNotSame(first, second)
  assertNotNull(first.api)

  // Two members
  val twoMembers = createGraph<TwoMembersGraph>()
  assertEquals("a", twoMembers.create("a").token)
  assertEquals("b", twoMembers.createAgain("b").token)

  // Contributed interface
  assertEquals("token", createGraph<ContributedGraph>().createLoginScreen("token").token)

  // Inherited from supertype
  val inherited = createGraph<InheritedGraph>()
  assertEquals("token", inherited.createLoginScreen("token").token)
  val value = lazyOf(3)
  assertSame(value, inherited.createBox(value).value)

  // Generic target
  val generic = createGraph<GenericGraph>()
  val stringBox = generic.create("hello")
  assertEquals("hello", stringBox.value)
  assertEquals("label", stringBox.label)
  assertEquals(listOf("a"), stringBox.items)
  val intBox = generic.createInt(2)
  assertEquals(2, intBox.value)
  assertEquals(listOf(1), intBox.items)

  // Same-typed parameters
  val greeting = createGraph<SameTypedGraph>().createGreeting(name = "Metro", greeting = "Hello")
  assertEquals("Hello", greeting.greeting)
  assertEquals("Metro", greeting.name)
  assertEquals(3, greeting.suffix)

  // Member injection
  val injected = createGraph<MemberInjectionGraph>().create("token")
  assertEquals("token", injected.token)
  assertEquals("label", injected.label)
  assertNotNull(injected.api)

  // Zero args
  val zeroArgs = createGraph<ZeroArgsGraph>()
  val firstClock = zeroArgs.clock
  val secondClock = zeroArgs.clock
  val thirdClock = zeroArgs.newClock()
  assertNotSame(firstClock, secondClock)
  assertNotSame(secondClock, thirdClock)
  assertEquals(3, clocksCreated)

  // Included class accessor
  val holder = ClockHolder()
  val included = createGraphFactory<IncludedClassGraph.Factory>().create(holder)
  assertSame(holder.clock, included.clockProvider())

  // Explicit factory alongside an implicit member
  val explicit = createGraph<ExplicitFactoryGraph>()
  val fromFactory = explicit.factory.create("a")
  val fromOtherFactory = explicit.otherFactory.create("b")
  val fromMember = explicit.createScreen("c")
  assertEquals("a", fromFactory.token)
  assertEquals("b", fromOtherFactory.token)
  assertEquals("c", fromMember.token)
  assertSame(fromFactory.api, fromMember.api)
  assertSame(fromOtherFactory.api, fromMember.api)

  // Graph extension
  val parent = createGraph<ExtensionParentGraph>()
  val loggedIn = parent.loggedInGraphFactory.create()
  val profile = loggedIn.createProfileScreen("user")
  assertEquals("user", profile.userId)
  assertSame(parent.api, profile.api)
  assertSame(loggedIn.session, profile.session)
  return "OK"
}
