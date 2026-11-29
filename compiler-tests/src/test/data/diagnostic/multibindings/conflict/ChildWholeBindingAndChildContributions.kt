// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// The child's set replaces the parent's contribution but still conflicts with its own.
@DependencyGraph
interface <!MULTIBINDING_CONFLICT!>AppGraph<!> {
  val strings: Set<String>

  @Provides @IntoSet fun provideParent(): String = "parent"

  fun child(): ChildGraph
}

@GraphExtension
interface ChildGraph {
  val strings: Set<String>

  @Provides fun provideStrings(): Set<String> = setOf("child")

  @Provides @IntoSet fun provideChild(): String = "child contribution"
}
