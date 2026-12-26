// ENABLE_SUSPEND_PROVIDERS

// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

class Token

@AssistedInject class Panel(@Assisted val id: Int, val token: Token)

@AssistedFactory
interface First {
  suspend fun create(id: Int): Panel
}

@AssistedFactory
interface Second {
  suspend fun create(id: Int): Panel
}

@DependencyGraph(AppScope::class)
interface Graph {
  val first: First
  val second: Second

  @Provides @SingleIn(AppScope::class) suspend fun provideToken(): Token = Token()
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<Graph>()
  val first = runBlocking { graph.first.create(1) }
  val second = runBlocking { graph.second.create(2) }
  assertEquals(1, first.id)
  assertEquals(2, second.id)
  assertSame(first.token, second.token)
  return "OK"
}

// @Graph$Impl.class:
// 0 LPanel\$MetroFactory;
