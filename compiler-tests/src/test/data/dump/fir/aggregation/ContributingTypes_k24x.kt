// MIN_COMPILER_VERSION: 2.4
// MAX_COMPILER_VERSION: 2.5.20-dev-8860

@ContributesTo(AppScope::class)
interface ContributedInterface

@DependencyGraph(scope = AppScope::class)
interface ExampleGraph
