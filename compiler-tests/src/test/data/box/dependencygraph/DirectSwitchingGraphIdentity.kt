// ENABLE_SWITCHING_PROVIDERS: true

private var nullCalls = 0

class Value<T>(val owner: Graph<T>)

@DependencyGraph(AppScope::class)
interface Graph<T> {
  val value: Value<T>
  val provider: Provider<Value<T>>
  val lazyValue: Lazy<Value<T>>
  val missing: String?
  val missingProvider: Provider<String?>

  @Provides @SingleIn(AppScope::class)
  fun provideValue(): Value<T> = Value(this)

  @Provides @SingleIn(AppScope::class)
  fun provideMissing(): String? {
    nullCalls++
    return null
  }
}

fun box(): String {
  nullCalls = 0
  val first = createGraph<Graph<String>>()
  val second = createGraph<Graph<String>>()
  val lazyValue = first.lazyValue
  assertSame<Any>(first.provider, lazyValue)
  assertFalse(lazyValue.isInitialized())

  val value = first.value
  assertTrue(lazyValue.isInitialized())
  assertSame(value, lazyValue.value)
  assertSame(value, first.provider())
  assertSame(first, value.owner)
  assertNotSame(value, second.value)
  assertSame(second, second.value.owner)

  assertEquals(0, nullCalls)
  assertNull(first.missingProvider())
  assertNull(first.missing)
  assertEquals(1, nullCalls)
  assertNull(second.missing)
  assertEquals(2, nullCalls)
  return "OK"
}
