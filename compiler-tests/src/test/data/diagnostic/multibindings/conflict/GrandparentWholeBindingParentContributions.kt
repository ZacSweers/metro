// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// The middle graph's contributions would be dropped in favor of the root's set, even in the leaf.
@DependencyGraph
interface <!MULTIBINDING_CONFLICT!>RootGraph<!> {
  @Provides fun provideStrings(): Set<String> = setOf("root")

  fun middle(): MiddleGraph
}

@GraphExtension
interface MiddleGraph {
  @Provides @IntoSet fun provideMiddle(): String = "middle"

  fun leaf(): LeafGraph
}

@GraphExtension
interface LeafGraph {
  val strings: Set<String>
}
