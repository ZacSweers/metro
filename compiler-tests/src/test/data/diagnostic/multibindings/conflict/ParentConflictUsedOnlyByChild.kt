// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

@SingleIn(AppScope::class)
@DependencyGraph(AppScope::class)
interface <!MULTIBINDING_CONFLICT, SUSPICIOUS_UNUSED_MULTIBINDING!>AppGraph<!> {
  @Provides fun provideStrings(): Set<String> = setOf("whole")

  @Provides @IntoSet fun provideParent(): String = "parent"

  // Only the parent graph can locate a scoped contribution.
  @Provides fun provideInts(): Set<Int> = setOf(1)

  @SingleIn(AppScope::class) @Provides @IntoSet fun provideParentInt(): Int = 2

  fun child(): ChildGraph
}

@GraphExtension
interface ChildGraph {
  val strings: Set<String>
  val ints: Set<Int>
}
