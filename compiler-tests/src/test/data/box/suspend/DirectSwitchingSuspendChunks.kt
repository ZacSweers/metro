// ENABLE_SUSPEND_PROVIDERS
// ENABLE_SWITCHING_PROVIDERS: true
// STATEMENTS_PER_INIT_FUN: 2

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine

private var pending: Continuation<Source>? = null

class Source
@Inject @SingleIn(AppScope::class) class Repository(val source: Source)
@Inject @SingleIn(AppScope::class) class Service(val repository: Repository)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val source: SuspendProvider<Source>
  val repository: SuspendProvider<Repository>
  val serviceProvider: SuspendProvider<Service>
  val lazyService: SuspendLazy<Service>
  suspend fun service(): Service

  @Provides @SingleIn(AppScope::class)
  suspend fun provideSource(): Source = suspendCoroutine { pending = it }
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  val lazyService = graph.lazyService
  assertSame<Any>(graph.serviceProvider, lazyService)
  var result: Result<Service>? = null

  // Resolving the chain visits all three IDs, including the only case in the last chunk.
  val call: suspend () -> Service = { graph.service() }
  call.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
  assertNull(result)
  assertFalse(lazyService.isInitialized())

  val source = Source()
  assertNotNull(pending).resume(source)
  pending = null
  val service = assertNotNull(result).getOrThrow()
  assertSame(source, service.repository.source)
  assertTrue(lazyService.isInitialized())

  return runBlocking {
    assertSame(service, lazyService.await())
    assertSame(service, graph.serviceProvider())
    assertSame(service.repository, graph.repository())
    assertSame(source, graph.source())
    "OK"
  }
}
