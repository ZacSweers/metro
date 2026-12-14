// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// Extension contributions merge in IR. Their inputs follow the same rules as declared creators.
abstract class DuplicateScope private constructor()

@GraphExtension
interface DuplicateChild {
  val value: String
}

@ContributesTo(DuplicateScope::class)
interface DuplicateCreator {
  fun create(@Provides first: String, @Provides second: String): DuplicateChild
}

@GraphExtension(DuplicateScope::class)
interface <!GRAPH_CREATORS_ERROR!>DuplicateParent<!>

@DependencyGraph
interface DuplicateRoot {
  val parent: DuplicateParent
}

abstract class VarargScope private constructor()

@GraphExtension
interface VarargChild {
  val values: Array<out String>
}

@ContributesTo(VarargScope::class)
interface VarargCreator {
  fun create(@Provides vararg values: String): VarargChild
}

@GraphExtension(VarargScope::class)
interface <!GRAPH_CREATORS_ERROR!>VarargParent<!>

@DependencyGraph
interface VarargRoot {
  val parent: VarargParent
}

abstract class SelfScope private constructor()

@GraphExtension interface SelfChild

@ContributesTo(SelfScope::class)
interface SelfCreator {
  fun create(@Provides child: SelfChild): SelfChild
}

@GraphExtension(SelfScope::class)
interface <!GRAPH_CREATORS_ERROR!>SelfParent<!>

@DependencyGraph
interface SelfRoot {
  val parent: SelfParent
}
