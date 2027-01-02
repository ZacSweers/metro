// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// ENABLE_FULL_BINDING_GRAPH_VALIDATION

class A
class B

// Nothing requests A or B, but full validation checks every binding.
@DependencyGraph
interface <!GRAPH_DEPENDENCY_CYCLE!>AppGraph<!> {
  @Provides fun provideA(b: B): A = A()
  @Provides fun provideB(a: A): B = B()
}
