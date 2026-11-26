// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// A report shows a qualified key and a scope the way the use site wrote them. An argument left at
// its default is left out of headers, trace lines, notes and binding summaries.

@Qualifier annotation class Tagged(val tag: String = "untagged")

@Qualifier annotation class Labeled(val label: String = "unlabeled", val index: Int = 0)

@Scope annotation class Cached(val name: String = "default")

@Scope annotation class Shared(val name: String = "default")

@Inject class Consumer(@Tagged <!MISSING_BINDING!>val seed: Int<!>)

// The header, chain, trace, similar bindings and help note all name the missing key.
@DependencyGraph
interface MissingBindingGraph {
  val consumer: Consumer

  @Provides @Labeled(index = 1) fun provideLabeled(): Int = 1
}

// A property's trace line ends with its key.
@DependencyGraph
interface BoundPropertyGraph {
  val number: Number

  @Binds val <!MISSING_BINDING!>@receiver:Tagged Int<!>.bound: Number
}

@Shared @Inject class SharedValue

// The header names the graph's scope. The trace names the binding's scope.
@Cached
@DependencyGraph
interface <!INCOMPATIBLE_SCOPE!>ScopedGraph<!> {
  val value: SharedValue
}

interface Service

@Tagged @ContributesBinding(AppScope::class) @Inject class FirstService : Service

@Tagged @ContributesBinding(AppScope::class) @Inject class SecondService : Service

// Each location says which key the class contributes.
@DependencyGraph(AppScope::class)
interface <!DUPLICATE_BINDING!>ContributedGraph<!> {
  @Tagged val service: Service
}
