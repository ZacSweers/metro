// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// GENERATE_CLASSES_IN_IR: true
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: lib
// Both scopes produce a hint named Feature_Scope. Each overload needs its own provider container.
class Feature {
  class Scope
}

class Feature_Scope

interface Service {
  val name: String
}

@ContributesBinding(Feature.Scope::class)
internal object NestedService : Service {
  override val name: String = "nested"
}

@ContributesBinding(Feature_Scope::class)
internal object FlatService : Service {
  override val name: String = "flat"
}

// MODULE: main(lib)
@DependencyGraph(Feature.Scope::class)
interface NestedGraph {
  val service: Service
}

@DependencyGraph(Feature_Scope::class)
interface FlatGraph {
  val service: Service
}

fun box(): String {
  assertEquals("nested", createGraph<NestedGraph>().service.name)
  assertEquals("flat", createGraph<FlatGraph>().service.name)
  return "OK"
}
