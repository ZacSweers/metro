// RENDER_DIAGNOSTICS_FULL_TEXT
// LANGUAGE: +ContextParameters
abstract class AppScope2 private constructor()

@GraphExtension
interface ChildGraph {
  val input: String
}

@GraphExtension
interface OtherChildGraph {
  val input: String
}

@GraphExtension
interface ThirdChildGraph {
  val input: String
}

@GraphExtension
interface FourthChildGraph {
  val input: String
}

@SingleIn(AppScope2::class)
@GraphExtension(AppScope2::class)
interface ScopedChildGraph {
  val input: String
}

@DependencyGraph(AppScope2::class)
interface AppGraph {
  fun <!DEPENDENCY_GRAPH_ERROR!>Int<!>.createChild(@Provides input: String): ChildGraph

  context(<!DEPENDENCY_GRAPH_ERROR!>int<!>: Int)
  fun createOtherChild(@Provides input: String): OtherChildGraph

  fun <T> <!DEPENDENCY_GRAPH_ERROR!>createThirdChild<!>(@Provides input: String): ThirdChildGraph

  fun <!GRAPH_CREATORS_ERROR!>createScopedChild<!>(@Provides input: String): ScopedChildGraph

  fun createFourthChild(@Provides input: String, @Provides child: <!GRAPH_CREATORS_ERROR!>FourthChildGraph<!>): FourthChildGraph
}

// Two functions with parameters create the same child.
@GraphExtension
interface DuplicateChildGraph {
  val input: String
}

@DependencyGraph
interface DuplicateFunctionsGraph {
  fun <!DEPENDENCY_GRAPH_ERROR!>createChild<!>(@Provides input: String): DuplicateChildGraph

  fun <!DEPENDENCY_GRAPH_ERROR!>createOtherChild<!>(@Provides input: String, @Provides count: Int): DuplicateChildGraph
}

// Two parameters have the same type.
@GraphExtension
interface DuplicateTypesChildGraph {
  val input: String
}

@DependencyGraph
interface DuplicateParameterTypesGraph {
  fun createChild(@Provides first: String, @Provides <!GRAPH_CREATORS_ERROR!>second<!>: String): DuplicateTypesChildGraph
}

// A parameter has both @Provides and @Includes.
class Settings

@GraphExtension
interface SettingsChildGraph {
  val settings: Settings
}

@DependencyGraph
interface ProvidesAndIncludesGraph {
  fun createChild(@Provides @Includes <!GRAPH_CREATORS_ERROR!>settings<!>: Settings): SettingsChildGraph
}

// A parameter has neither annotation, in a declared and an inherited function.
@GraphExtension
interface UnannotatedChildGraph {
  val long: Long
}

@DependencyGraph
interface UnannotatedParameterGraph {
  fun createChild(<!GRAPH_CREATORS_ERROR!>param1<!>: Long, @Provides param2: Int): UnannotatedChildGraph
}

interface UnannotatedChildGraphProvider {
  fun createChild(param: Long): UnannotatedChildGraph
}

@DependencyGraph
interface <!GRAPH_CREATORS_ERROR!>UnannotatedInheritedGraph<!> : UnannotatedChildGraphProvider

// A vararg parameter.
@GraphExtension
interface VarargChildGraph {
  val inputs: Array<out String>
}

@DependencyGraph
interface VarargGraph {
  fun createChild(@Provides <!GRAPH_CREATORS_VARARG_ERROR!>vararg<!> inputs: String): VarargChildGraph
}

// An accessor and a function with parameters create the same child.
@GraphExtension
interface AccessorChildGraph {
  val input: String
}

@DependencyGraph
interface AccessorGraph {
  @Provides fun provideInput(): String = "hello"

  val <!DEPENDENCY_GRAPH_ERROR!>child<!>: AccessorChildGraph

  fun <!DEPENDENCY_GRAPH_ERROR!>createChild<!>(@Provides input: String): AccessorChildGraph
}

interface AccessorChildGraphProvider {
  fun createChild(@Provides input: String): AccessorChildGraph
}

// The implicit factory is inherited, so the error goes on the graph.
@DependencyGraph
interface <!DEPENDENCY_GRAPH_ERROR!>AccessorInheritedGraph<!> : AccessorChildGraphProvider {
  @Provides fun provideInput(): String = "hello"

  val <!DEPENDENCY_GRAPH_ERROR!>child<!>: AccessorChildGraph
}
