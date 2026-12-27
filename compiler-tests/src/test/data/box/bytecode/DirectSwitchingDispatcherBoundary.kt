// METRO_JVM_ONLY
// ENABLE_SWITCHING_PROVIDERS: true
// STATEMENTS_PER_INIT_FUN: 4
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Inject @SingleIn(AppScope::class) class Client(val self: Provider<Client>)
@Inject @SingleIn(AppScope::class) class Repository(val client: Client)
@Inject @SingleIn(AppScope::class) class Service(val repository: Repository)
@Inject @SingleIn(AppScope::class) class Extra
@Inject class Request(val repository: Repository)

// Two caches, a third provider and the dispatcher exactly fill the constructor budget.
@DependencyGraph(AppScope::class)
interface Mixed {
  val client: Provider<Client>
  val repository: Provider<Repository>
  val request: Provider<Request>
}

@DependencyGraph(AppScope::class)
interface AllScoped {
  val client: Provider<Client>
  val repository: Provider<Repository>
  val service: Provider<Service>
}

// Adding one field must preserve both the split and the no-argument helpers.
@DependencyGraph(AppScope::class)
interface SplitMixed {
  val client: Provider<Client>
  val repository: Provider<Repository>
  val request: Provider<Request>
  val extra: Provider<Extra>
}

@DependencyGraph(AppScope::class)
interface SplitScoped {
  val client: Provider<Client>
  val repository: Provider<Repository>
  val service: Provider<Service>
  val extra: Provider<Extra>
}

// A small extension keeps its own dispatcher field even without any parent dependencies.
@DependencyGraph
interface Root {
  val child: Child
}

@GraphExtension(AppScope::class)
interface Child {
  val client: Provider<Client>
  val repository: Provider<Repository>
}

// FILE: Test.kt

fun box(): String {
  val mixed = createGraph<Mixed>()
  val request = mixed.request()
  assertNotSame(request, mixed.request())
  assertSame(request.repository, mixed.repository())
  assertSame(mixed.client(), request.repository.client.self())

  val scoped = createGraph<AllScoped>()
  val service = scoped.service()
  assertSame(service, scoped.service())
  assertSame(service.repository, scoped.repository())
  assertSame(scoped.client(), service.repository.client.self())
  assertNotSame(mixed.client(), scoped.client())

  val splitMixed = createGraph<SplitMixed>()
  assertNotSame(splitMixed.request(), splitMixed.request())
  assertSame(splitMixed.client(), splitMixed.request().repository.client.self())
  assertSame(splitMixed.extra(), splitMixed.extra())

  val splitScoped = createGraph<SplitScoped>()
  assertSame(splitScoped.service(), splitScoped.service())
  assertSame(splitScoped.client(), splitScoped.service().repository.client.self())
  assertSame(splitScoped.extra(), splitScoped.extra())

  val child = createGraph<Root>().child
  assertSame(child.client(), child.repository().client.self())
  return "OK"
}

// @Mixed$Impl.class:
// 1 NEW Mixed\$Impl\$SwitchingProvider
// 0 PUTFIELD .* Ldev/zacsweers/metro/internal/SwitchingProvider;
// 0 INVOKE.*Mixed\$Impl\.init[0-9]* \(

// @AllScoped$Impl.class:
// 1 NEW AllScoped\$Impl\$SwitchingProvider
// 0 PUTFIELD .* Ldev/zacsweers/metro/internal/SwitchingProvider;
// 0 INVOKE.*AllScoped\$Impl\.init[0-9]* \(

// @SplitMixed$Impl.class:
// 1 NEW SplitMixed\$Impl\$SwitchingProvider
// 1 PUTFIELD .* Ldev/zacsweers/metro/internal/SwitchingProvider;
// 2 INVOKE.*SplitMixed\$Impl\.init[0-9]* \(\)V

// @SplitScoped$Impl.class:
// 1 NEW SplitScoped\$Impl\$SwitchingProvider
// 1 PUTFIELD .* Ldev/zacsweers/metro/internal/SwitchingProvider;
// 2 INVOKE.*SplitScoped\$Impl\.init[0-9]* \(\)V

// @Root$Impl$ChildImpl.class:
// 1 PUTFIELD .* Ldev/zacsweers/metro/internal/SwitchingProvider;
// 0 INVOKE.*ChildImpl\.init[0-9]* \(
