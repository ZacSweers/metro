// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: lib
// FILE: foo.kt
interface Service

@ContributesBinding(AppScope::class)
object Foo : Service

// FILE: authored.kt
class FooContributions {
  object ToAppScope {
    val value: String = "OK"
  }
}

// MODULE: main(lib)
@DependencyGraph(AppScope::class)
interface Graph {
  val service: Service
}

fun box(): String {
  assertSame<Service>(Foo, createGraph<Graph>().service)
  return FooContributions.ToAppScope.value
}
