// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// Each grandchild function is contributed to an extension, so only IR sees it. Each case uses its
// own scope and graphs.

// The grandchild has a @GraphExtension.Factory that must be used instead.
abstract class HasFactoryScope private constructor()

@GraphExtension
interface HasFactoryGrandchildGraph {
  val id: Long

  @GraphExtension.Factory
  interface Factory {
    fun create(@Provides id: Long): HasFactoryGrandchildGraph
  }
}

@ContributesTo(HasFactoryScope::class)
interface HasFactoryGrandchildGraphProvider {
  fun createGrandchild(@Provides id: Long): HasFactoryGrandchildGraph
}

@GraphExtension(HasFactoryScope::class)
interface <!GRAPH_EXTENSION_FACTORY_REQUIRED!>HasFactoryChildGraph<!>

@DependencyGraph
interface HasFactoryAppGraph {
  val child: HasFactoryChildGraph
}

// A parameter has no @Provides or @Includes.
abstract class UnannotatedScope private constructor()

@GraphExtension
interface UnannotatedGrandchildGraph {
  val id: Long
}

@ContributesTo(UnannotatedScope::class)
interface UnannotatedGrandchildGraphProvider {
  fun createGrandchild(id: Long): UnannotatedGrandchildGraph
}

@GraphExtension(UnannotatedScope::class)
interface <!GRAPH_CREATORS_ERROR!>UnannotatedChildGraph<!>

@DependencyGraph
interface UnannotatedAppGraph {
  val child: UnannotatedChildGraph
}

// The child also declares an accessor for the grandchild.
abstract class DuplicateScope private constructor()

@GraphExtension
interface DuplicateGrandchildGraph {
  val id: Long
}

@ContributesTo(DuplicateScope::class)
interface DuplicateGrandchildGraphProvider {
  fun createGrandchild(@Provides id: Long): DuplicateGrandchildGraph
}

@GraphExtension(DuplicateScope::class)
interface <!DEPENDENCY_GRAPH_ERROR!>DuplicateChildGraph<!> {
  @Provides fun provideId(): Long = 3L

  val grandchild: DuplicateGrandchildGraph
}

@DependencyGraph
interface DuplicateAppGraph {
  val child: DuplicateChildGraph
}

// A contributed creator can't introduce type parameters.
abstract class GenericScope private constructor()

@GraphExtension interface Grandchild

@ContributesTo(GenericScope::class)
interface GenericCreator {
  fun <T> create(@Provides input: T): Grandchild
}

@GraphExtension(GenericScope::class)
interface <!DEPENDENCY_GRAPH_ERROR!>Child<!>

@DependencyGraph interface Parent { val child: Child }
