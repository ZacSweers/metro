// ENABLE_SWITCHING_PROVIDERS: true
// STATEMENTS_PER_INIT_FUN: 5
// FUNCTION_CHUNKING_FACTOR: 0.5

/**
 * The factor lowers the limit from five to two for both init and switching provider helpers.
 *
 * SwitchingProvider.invoke() selects a helper directly using id / 2. The helpers handle IDs
 * 0-1, 2-3, and 4 respectively. Each helper throws for an unexpected ID.
 */
@DependencyGraph(AppScope::class)
interface AppGraph {
  val a: ClassA
  val b: ClassB
  val c: ClassC
  val d: ClassD
  val e: ClassE
}

@Inject @SingleIn(AppScope::class) class ClassA

@Inject @SingleIn(AppScope::class) class ClassB

@Inject @SingleIn(AppScope::class) class ClassC

@Inject @SingleIn(AppScope::class) class ClassD

@Inject @SingleIn(AppScope::class) class ClassE
