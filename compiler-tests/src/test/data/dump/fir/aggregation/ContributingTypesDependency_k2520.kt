// MIN_COMPILER_VERSION: 2.5.20-dev-7971

// MODULE: lib

@ContributesTo(AppScope::class)
interface ContributedInterface

// MODULE: main(lib)

@DependencyGraph(scope = AppScope::class)
interface ExampleGraph
