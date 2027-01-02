// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// An included graph's implicit assisted factory member isn't exposed as a binding.

// MODULE: lib
@Inject class ApiService

@AssistedInject
class Clock(val api: ApiService)

@DependencyGraph
interface LibGraph {
  val clock: Clock
}

// MODULE: main(lib)
@DependencyGraph
interface AppGraph {
  val <!INVALID_ASSISTED_BINDING!>clockProvider<!>: () -> Clock

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes libGraph: LibGraph): AppGraph
  }
}
