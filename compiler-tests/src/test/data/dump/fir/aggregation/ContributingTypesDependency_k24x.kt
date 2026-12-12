// MIN_COMPILER_VERSION: 2.4
// MAX_COMPILER_VERSION: 2.5.20-dev-7970

// MODULE: lib

@ContributesTo(AppScope::class)
interface ContributedInterface

// MODULE: main(lib)

@DependencyGraph(scope = AppScope::class)
interface ExampleGraph
