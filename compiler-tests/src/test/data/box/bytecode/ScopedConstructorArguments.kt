// METRO_JVM_ONLY
// CACHE_JVM_SCOPED_VALUES
// ENABLE_SWITCHING_PROVIDERS: false
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

val events = mutableListOf<String>()

@Inject @SingleIn(AppScope::class) class First {
  init {
    events += "first"
  }
}

@Inject @SingleIn(AppScope::class) class Second {
  init {
    events += "second"
  }
}

@Inject @SingleIn(AppScope::class)
class Service(val first: First, val second: Second) {
  companion object {
    init {
      events += "service class"
    }
  }

  init {
    events += "service"
  }
}

@DependencyGraph(AppScope::class)
interface Graph {
  val service: Service
  val first: First
  val second: Second
}

// FILE: Test.kt

/** Both provider calls must precede the first active use of Service. */
fun box(): String {
  val graph = createGraph<Graph>()
  assertTrue(events.isEmpty())
  val service = graph.service
  assertEquals(listOf("first", "second", "service class", "service"), events)
  assertSame(service, graph.service)
  assertSame(graph.first, service.first)
  assertSame(graph.second, service.second)
  return "OK"
}

// Both inputs keep their existing caches. Only the service uses a typed slot.
// @Graph$Impl.class:
// 2 final Ldev/zacsweers/metro/internal/DoubleCheck;
// 1 private volatile synthetic LService;
// 1 private volatile synthetic LService\$MetroFactory;
// 1 MONITORENTER
// 2 MONITOREXIT
// 1 INVOKE(STATIC|VIRTUAL) Service\$MetroFactory(\$Companion)?\.create
// 1 INVOKEVIRTUAL Service\$MetroFactory\.invoke
// 0 INVOKE(STATIC|VIRTUAL) Service\$MetroFactory(\$Companion)?\.newInstance
// 0 java/lang/invoke/LambdaMetafactory
// 0 kotlin/jvm/functions/Function[01]
// 0 INVOKESTATIC dev/zacsweers/metro/internal/ScopedConstructorKt
// 1 INVOKESTATIC dev/zacsweers/metro/internal/BaseDoubleCheckKt\.reentrantCheck
// 0 INVOKESTATIC dev/zacsweers/metro/internal/BaseDoubleCheckKt\.access
// 0 Scoped provider was invoked recursively
// 0 INVOKESTATIC kotlin/StandardKt.synchronized
