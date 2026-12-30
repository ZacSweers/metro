// RUN_PIPELINE_TILL: FIR2IR
// ENABLE_FULL_BINDING_GRAPH_VALIDATION

class A
class B

// Nothing requests A or B. The Lazy request breaks their cycle, so full validation accepts it.
@DependencyGraph
interface AppGraph {
  @Provides fun provideA(b: Lazy<B>): A = A()
  @Provides fun provideB(a: A): B = B()
}
