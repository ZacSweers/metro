// MODULE: lib
@DependencyGraph(AppScope::class)
interface Root {
  val value: String

  @Provides fun provideReal(): String = "real"
}

// MODULE: main(lib)
@GraphExtension
interface Child {
  val value: String

  @GraphExtension.Factory
  @ContributesTo(AppScope::class)
  interface Factory {
    fun createChild(): Child
  }
}

@BindingContainer
object FakeBindings {
  @Provides fun provideFake(): String = "fake"
}

fun box(): String {
  val static = createGraph<Root>()
  assertEquals("real", static.value)
  assertFalse(static is Child.Factory)

  val dynamic = createDynamicGraph<Root>(FakeBindings)
  assertEquals("fake", (dynamic as Child.Factory).createChild().value)
  return "OK"
}
