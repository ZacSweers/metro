@HasMemberInjections
abstract class Base {
  @Inject lateinit var name: String

  @Provides @IntoSet fun one(): Int = 1
}

@DependencyGraph
abstract class AppGraph : Base() {
  abstract val numbers: Set<Int>
}

fun box(): String {
  assertEquals(setOf(1), createGraph<AppGraph>().numbers)
  return "OK"
}
