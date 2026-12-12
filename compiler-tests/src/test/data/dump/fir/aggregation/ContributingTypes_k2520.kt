// MIN_COMPILER_VERSION: 2.5.20-dev-8102

@ContributesTo(AppScope::class)
interface ContributedInterface

@DependencyGraph(scope = AppScope::class)
interface ExampleGraph
