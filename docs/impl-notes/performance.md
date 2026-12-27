# Performance Implementation Notes

Notes on compiler performance, generated code, and large graphs. The [user-facing performance guide](../performance.md) covers benchmarks and configuration.

## Performance model

Metro resolves dependency graphs during compilation and emits Kotlin IR directly. It does not generate another round of Kotlin source or resolve the graph through reflection at runtime.

Most performance decisions balance three costs:

- Compiler work affects build time and memory.
- Generated declarations affect binary size.
- Factories, providers, fields, and dispatch affect runtime speed and memory.

A smaller implementation is not always faster! For example:

- A shared provider can avoid duplicate work but add a field.
- A helper getter can prevent a compiler stack overflow but add a method.

Keep those tradeoffs explicit when changing graph generation.

## Compiler work

### Reachable bindings

Metro computes graph reachability from entry points and their dependencies. `shrink-unused-bindings` removes unreachable bindings from the generated graph by default.

```kotlin
interface AppGraph {
  val service: Service
}

@Inject class Database
@Inject class Service(val database: Database)
@Inject class Unused
```

The graph implementation constructs `Service` and `Database`. `Unused` does not become part of that graph, although its reusable declaration factory can still be generated.

Graph population uses a work queue instead of recursively resolving every dependency.

### Scatter collections and retained graph state

Metro uses AndroidX scatter collections for graph indexes and contribution data that remain live throughout graph analysis and generation. These collections store entries in compact arrays rather than allocating a separate node for every entry.

Each binding graph keeps its bindings in a compact map:

```kotlin
final override val bindings: ScatterMap<TypeKey, Binding>
  field = MutableScatterMap<TypeKey, Binding>(256)
```

Compilation-wide contribution data also uses scatter maps and sets:

```kotlin
private val contributions =
  MutableScatterMap<Scope, MutableScatterSet<IrType>>()
```

This matters most for cascading graph extension trees. A parent graph and its child graphs can all remain live while the tree is validated and generated. Each graph owns its own binding map, so per-entry overhead multiplies across the whole tree. Contribution indexes are shared across the compilation rather than copied into every child.

Primitive-value collections such as `MutableObjectIntMap` also avoid boxing integer indexes. Shard lookup and strongly connected component analysis use the same approach for graph and shard IDs.

Scatter collections do not provide sorted iteration or safe concurrent mutation. Keep deterministic ordering in the sorted graph structures.

Temporary analysis state does not need this. Ordinary `HashMap`, `HashSet`, etc. are fine when their contents are released after a short analysis pass.

### Stable graph ordering

`buildFullAdjacency` stores graph vertices in a sorted map and each vertex's dependencies in a sorted set. The same graph is therefore traversed in the same order even when bindings are discovered in a different order or come from hash-based collections.

```text
First discovery order:  A -> C, B
Second discovery order: A -> B, C
Stored order:           A -> B, C
```

Stable ordering keeps these outputs deterministic:

- Strongly connected component discovery and cycle diagnostics.
- Topological binding order and provider initialization.
- Shard partitioning and generated declaration order.

!!! note "Binding keys"
    `TypeKey` identifies a binding by its type and qualifier. `ContextualTypeKey` also describes how that binding is requested, such as through `Provider`, `Lazy`, or a suspend wrapper.

Several contextual requests can share one adjacency edge.

```kotlin
@Inject class A(
  val direct: B,
  val deferred: Lazy<B>,
)
```

Both requests point to `B`. The edge still counts as eager because one request needs `B` immediately. Collapsing adjacency must not discard that information.

### Diagnostic routes

Graph errors need a route from an accessor to the failing binding. When an error first needs a route, Metro runs a breadth-first search from every graph root over the existing sorted forward adjacency. It records each binding's parent and preserves the original entry for each root so later errors can reuse the same routes.

Breadth-first traversal picks the shortest dependency path, and stable root and dependency ordering keeps equally short routes consistent. Keep the original contextual root entry so provider, lazy, and suspend accessors appear correctly in diagnostics.

The index is populated only when an error needs a route. Successful graphs do not perform the extra traversal, and route reconstruction does not rebuild reverse adjacency or recurse through the graph. When we're gonna fail, we're ok with failing slowly in service of more actionable information to the user.

### Strongly connected components

`MetroSort` identifies strongly connected components (via Tarjan's algo) before ordering bindings. It maps vertices to dense integer IDs and uses primitive arrays for adjacency, discovery indexes, and low-link values.

The strongly connected component traversal uses explicit work stacks. This avoids allocating a traversal object for every edge and prevents that traversal from depending on the JVM call stack.

A valid cycle needs a deferred request or an intrinsically deferrable binding. `Provider` and `Lazy` requests allow a binding to be wired before its value is requested.

```kotlin
@Inject class A(val b: B)
@Inject class B(val a: () -> A)
```

Metro orders the cycle, creates a delegate provider, and connects that provider after the required fields exist.

```kotlin
val bProvider = DelegateFactory<B>()
val aProvider = A.MetroFactory.create(bProvider)
DelegateFactory.setDelegate(bProvider, B.MetroFactory.create(aProvider))
```

Metro first checks whether a single candidate can break the cycle, preferring implicitly deferrable bindings and then their natural order. If overlapping cycles need multiple deferrals, it validates the full candidate set and tries to remove the lowest-priority candidates first. These checks start at the binding being restored because any new cycle must pass through it. Removing any remaining deferral would restore a cycle, although another valid combination could use fewer bindings.

Sorted adjacency and repeated cycle checks add work beyond the component traversal itself. Avoid describing the entire graph pipeline as a single linear-time algorithm.

`ReusableCycleChecker` also uses heap-backed traversal frames instead of recursive calls. It reuses its frame stack and visited sets when testing different deferred bindings.

### Binding property analysis

`BindingPropertyCollector` visits bindings in reverse topological order. By the time it processes a binding, its consumers have already contributed their scalar and provider reference counts.

A simple binding can usually stay inline.

```kotlin
val service: Service
  get() = Service(Database())
```

Repeated scalar access to a nontrivial unscoped binding can use a private getter.

```kotlin
private val database: Database
  get() = Database(connection())

val first: Service
  get() = Service(database)

val second: Worker
  get() = Worker(database)
```

That getter does not cache `Database`. Each read still creates a fresh unscoped instance.

Provider fields can be needed for:

- Repeated provider access.
- Mixed scalar and provider access.
- Scoped bindings.
- Deferred cycles.

Bound instances are already stored on the graph, so a single provider request can wrap the existing instance without adding another field.

Keep scalar and provider reference counts separate. Treating every repeated binding as a cached value changes unscoped behavior.

When several accessors request the same key and return type, the first accessor holds the binding's code and the others call it. A multibinding with a single reader is built inline at that reader. One with more than `multibinding-getter-threshold` contributions keeps a getter so it doesn't crowd the reader's method.

### Graph extension reuse

`BindingPropertyContext` fingerprints each binding's declaration and resolved dependencies. A child reuses a property from the nearest ancestor that binds the key when the fingerprints match and the ancestor has a property for the same contextual key. Added contributions or overridden contribution dependencies keep the collection in the child. `Map<K, V>` and `Map<K, Provider<V>>` require separate properties.

Collections whose contributions have defaulted parameters or `@BindsOptionalOf` dependencies can also reuse parent getters. For `Adapter(exporter: Exporter? = null)`, both graphs must leave `Exporter?` absent or resolve it to the same binding.

When the parent exposes `Set<Adapter>`, a single child can obtain that set from the parent's collection getter when constructing an unscoped `TrackingHandler`. Each injection creates a new handler and a new set.

When two or more child graphs use the same binding, their nearest common ancestor generates its construction code in a getter that they all call. Each call still creates a new instance for an unscoped binding.

```kotlin
// Before
class ChildAImpl { val shared get() = Shared(Dependency()) }
class ChildBImpl { val shared get() = Shared(Dependency()) }

// After
class AppGraphImpl { val shared get() = Shared(Dependency()) }
class ChildAImpl { val shared get() = appGraphImpl.shared }
class ChildBImpl { val shared get() = appGraphImpl.shared }
```

The nearest common ancestor can be several levels up. Consider this tree.

```text
A
├── B
│   ├── C
│   └── D
└── E
```

A binding that C, D, and E all build goes in A. One that only C and D build goes in B. One that only C and E build also goes in A, since B has just one child that reads it. Each graph keeps calling the copy nearest to it. In the C, D, and E case, B doesn't build its own copy.

An ancestor can only build a binding if it declares the binding the same way. If B adds a contribution to a multibinding, C and D share B's version, and E builds A's version itself.

Each child works out how many ancestors in a row could build its binding the same way, including every dependency. It reports every eligible dependency to those ancestors while its graph is sealed. Ancestors count reads per direct child.

For example, three children can construct different repositories that all depend on `TrackingHandler`. The parent generates a handler getter even when each repository stays in its own child and the parent has no handler accessor.

A binding requested by two children is kept while the parent resolves its graph. The parent then checks which consumers it builds. Children can reuse those consumers' getters, so their dependencies don't need separate getters. Dependencies whose consumers stay in the children keep their own getters. A single child can also reuse a dependency getter when the parent already builds that dependency.

### Graph and contribution caches

Graph construction reuses several kinds of state:

- Binding lookups.
- Constructor factories.
- Assisted factories.
- Inherited parent graph data.

Contribution merging also caches work by scope, caller visibility, exclusions, and replacements.

Cache keys must preserve:

- Contextual wrapper types.
- Qualifiers.
- Caller visibility.
- Graph ownership.

A cache keyed only by the underlying type can incorrectly merge provider and scalar requests.

IR caches are intentionally thread-unsafe. Do not assume a cache is bounded or thread-safe without checking its implementation.

Completed graphs release lookup state that is no longer needed. Avoid retaining graph analysis structures after sealing or code generation has finished.

### Parallel graph validation

`parallel-threads` defaults to `0`, which keeps validation sequential. When enabled, sibling graph extensions can be analyzed on a `ForkJoinPool`. Workers receive only primitive graph data.

The parent graph is represented by an immutable snapshot. Each child records its own used keys, and results are merged in a stable order after validation.

```kotlin
val parentSnapshot = parent.snapshot()

val first = validate(firstChild, parentSnapshot)
val second = validate(secondChild, parentSnapshot)

merge(first)
merge(second)
```

(The example shows the ownership model rather than the exact scheduling code. Child analysis can overlap. Graph declaration creation and result merging stay on the thread that runs the pipeline.)

Parallel processing is extremely experimental as the underlying compiler doesn't really support it. Metro's support tries to gate information gathering first and then only parallelize graph processing.

### Incremental compilation tracking

`buffered-ic-tracking` is enabled by default. Metro buffers and deduplicates lookup records and expect-actual links during graph work, then flushes them after validation.

```kotlin
// Before
recordLookup(binding)
recordLookup(binding)
recordLookup(binding)

// After
bufferLookup(binding)
flushBufferedLookups()
```

Cache hits still need the relevant lookup records. Omitting them can make incremental builds fast but incorrect.

## Generated runtime code

### Direct construction

When a constructor or provider declaration can be called directly, Metro emits the direct call.

```kotlin
// Before
Foo.MetroFactory.create(barProvider)()

// After
Foo(bar)
```

Visibility rules still apply. If a direct constructor call is inaccessible, Metro can call a generated factory entry point instead.

```kotlin
Foo.MetroFactory.newInstance(bar)
```

Factories are associated with the binding declaration and can be reused across graphs and modules. Do not replace a valid direct call with a factory just to make generated shapes uniform.

### JVM class initialization

For a direct call such as `Parent(Child())`, the JVM normally initializes and allocates `Parent` before it evaluates `Child()`. With [`defer-jvm-allocation`](../performance.md#defer-jvm-allocation) enabled, Metro can allocate the child first. This lets the JVM skip some garbage collector write barriers when the parent stores its arguments.

An empty static method on `Parent` triggers class initialization at the original allocation site. If initialization fails, the child never runs. An allocation failure can follow child side effects.

Metro evaluates arguments once in order. In `Parent(Child(), this.value)`, it evaluates `Child()`, allocates `Parent`, then reads the `value` field. Only trailing direct field reads stay after allocation. Calls with only direct field reads keep their original order.

Only final classes qualify. A static method on an open class can break calls to interface defaults on subclasses. All superclasses and interfaces except `Any` must be in the same compilation. Metro checks the class, its supertypes and their companions for conflicting JVM names.

In a module that opts in, each eligible source class gets the synthetic method even if the compilation has no graph. This lets an unchanged class compile again without its callers. Rebuild local graphs if eligibility changes. Graphs never call the method on independently compiled classes. Traced and suspend calls keep the original order.

### Factory reuse

A factory with no dependencies can be generated as an object rather than a new instance for every request.

```kotlin
// Before
class Foo {
  class MetroFactory : Factory<Foo> {
    override fun invoke() = Foo()
  }
}
```

```kotlin
// After
class Foo {
  object MetroFactory : Factory<Foo> {
    override fun invoke() = Foo()
  }
}
```

Factory construction also reuses equivalent dependency parameters where their provider keys allow it. Assisted parameters and defaulted parameters must keep their original behavior and cannot be merged blindly.

Direct suspend providers have reusable source-level suspend factories. Graph-local suspend factories for transitively suspend bindings are generated only when a graph needs them. They store only their required dependencies and callable receivers. See the [suspend provider notes](suspend-providers.md) for details.

### Static factory entry points

`generate-static-annotations` is enabled by default. Generated factory and member-injection entry points can receive `@JvmStatic` or `@JsStatic` so platform code can call them directly.

```kotlin
Foo.MetroFactory.create(barProvider)
Foo.MetroFactory.newInstance(bar)
Foo.MetroMembersInjector.injectBar(instance, bar)
```

Static entry points avoid an extra object dispatch at the call site. They can also add generated bridges, so preserve the existing platform-specific rules when changing factory APIs.

### Constant provider inlining

`enable-provider-inlining` is enabled by default. Unscoped providers with no parameters can be inlined when their values are safe to materialize directly.

```kotlin
@BindingContainer
object Bindings {
  @Provides
  fun answer(): Int = 42
}
```

```kotlin
// Before
Bindings.AnswerMetroFactory.create()()

// After
42
```

Supported values include:

- Primitive literals and strings.
- `null`.
- Public object instances and enum entries.
- Class literals and compatible constant values.

Provider metadata carries the inlined value across module boundaries.

Object instances, enum entries, and class literals must not be moved across provider or lazy boundaries when doing so would initialize a class too early. Scoped bindings must not be inlined in a way that bypasses scope identity.

Primitive provider wrappers avoid general-purpose factory objects where possible. Boolean factories reuse shared true and false instances. `InstanceFactory` is a value class and reuses a shared factory for `null`.

The [inline provider notes](inline-providers.md) describe eligibility, metadata, visibility, and lazy initialization in more detail.

### Scoped values

Scoped providers use `DoubleCheck` to initialize a value once and return the cached value on later calls.

```kotlin
private val databaseProvider =
  DoubleCheck.provider(Database.MetroFactory.create(connectionProvider))
```

The fast path avoids repeating the guarded initialization. The delegate is released after initialization, and an existing memoizing provider or lazy wrapper is reused when possible.

Suspend bindings use `SuspendDoubleCheck` when scoped. Its initialization path coordinates concurrent requests and preserves cancellation behavior without turning an ordinary property getter into a suspend function.

An unscoped binding can reuse its provider. Caching the result would change object identity and when side effects run.

### Collection bindings

`MultibindingExpressionGenerator` uses smaller generated shapes for empty and singleton collections.

```kotlin
emptySet()
setOf(singleValue)

buildSet(expectedSize) {
  add(first)
  add(second)
}
```

Maps use pre-sized builders where possible.

```kotlin
buildMap(expectedSize) {
  put(firstKey, firstValue)
  put(secondKey, secondValue)
}
```

Provider-backed collections use matching empty and singleton factory paths. Collection generation also preserves these properties:

- Collection-valued contributions are evaluated once per collection construction and reused for capacity and elements.
- Provider-backed contributions stay deferred until the factory is invoked.
- Map iteration order remains deterministic.

A direct request for a multibound `Map<K, Provider<V>>` builds a fresh map on each read. The graph stores the providers so each entry keeps its identity. If the graph also needs a `Provider<Map<K, Provider<V>>>`, both requests use the same map from the factory. In both cases the values stay lazy.

### Function chunking

`MetroOptions` applies [`function-chunking-factor`](../performance.md#function-chunking-factor) when it computes the limits that generators read. Serialization and `toBuilder()` use the original inputs so rebuilding the options applies the factor only once.

### Binding expression depth and size

`BindingExpressionDepthLimiter` inserts uncached helper getters when a binding chain reaches the depth limit or an expression grows too large. The default depth limit is 64 bindings. Small graphs skip the analysis if both the number of reachable keys and the total number of inputs fit the limits.

Only ordinary constructor bindings and provided bindings can receive these helper getters. Assisted bindings and other special binding shapes are excluded.

```kotlin
// Before
val root: A
  get() = A(B(C(D(E()))))
```

```kotlin
// After
private val d: D
  get() = D(E())

val root: A
  get() = A(B(C(d)))
```

A shallow tree can also exceed the JVM method size limit. Metro counts each occurrence of an inlined expression. A field read costs one unit. Reading a scalar from a provider costs two. Runtime tracing adds code to each constructor call, so the compiler splits traced expressions earlier.

Metro sizes dependencies before their callers in one pass. It reserves a read for each argument. If a dependency exceeds the remaining budget, Metro emits a private getter and counts only its read in the caller. The [direct call limit](../performance.md#max-inline-binding-size) defaults to 112 units on JVM and 768 on other targets.

If a direct call exceeds its limit or an argument already uses a size getter, Metro also extracts siblings that contain no size getter and add more than a quarter of the limit beyond their reserved read. The quarter is a heuristic. At a limit of 112, an extra cost of 28 does not qualify. An extra cost of 29 does. Four such extra costs alone exceed the limit. Aliases and wrappers forward the size and getter information.

Smaller getters can help HotSpot inline constructors on the JVM. On Android, R8 can rewrite calls when it builds the DEX. ART can inline remaining calls on the device. Extra getters can increase method count and native code size.

Each getter creates a new value when read. It must not become a backing field because unscoped bindings need to remain unscoped.

The getter type depends on the binding:

- Provider-only paths use provider-valued getters.
- Suspend paths use `SuspendProvider` getters because Kotlin property getters cannot suspend.

```kotlin
private val dependencySuspendProvider: SuspendProvider<Dependency>
  get() = DependencySuspendFactory(nestedSuspendProvider)
```

The provider is invoked later from the existing suspend context. The getter itself does not call suspend code.

### Initializer chunking

Large graph constructors can exceed JVM method limits when every provider field is initialized in one body. Metro splits initialization into private helpers when a graph or shard exceeds the field limit. Each shared dispatcher counts toward the limit, even when it becomes a constructor local.

```kotlin
// Before
init {
  firstProvider = First.MetroFactory.create()
  secondProvider = Second.MetroFactory.create(firstProvider)
  thirdProvider = Third.MetroFactory.create(secondProvider)
}
```

```kotlin
// After
init {
  init1()
  init2()
}

private fun init1() {
  firstProvider = First.MetroFactory.create()
  secondProvider = Second.MetroFactory.create(firstProvider)
}

private fun init2() {
  thirdProvider = Third.MetroFactory.create(secondProvider)
}
```

The example uses a limit of two. [`statements-per-init-fun`](../dependency-graphs.md#chunking) defaults to 25 before [scaling](../performance.md#function-chunking-factor). It limits field initializers per helper and binding cases per switch helper. Metro applies the same limit separately to cycle delegate calls after all fields are ready.

### Multibinding builders

Once Metro has placed the graph properties, `GraphLayout` assigns each collection helper its entries, class and visibility. It applies [`multibinding-chunk-size`](../performance.md#multibinding-chunk-size) to the map or set built by a getter, provider or accessor. The limit is independent of `statements-per-init-fun`.

The caller invokes the helpers in entry order and passes the same builder to each. Direct requests pass the mutable receiver of `buildMap` or `buildSet`. Provider requests and runtime tracing pass the factory builder. If a shard constructor or switching provider holds the graph in a local variable, it also passes that reference to each helper.

An extension with unchanged entries can call the parent's getter or read its stored provider. When the extension adds an entry, Metro looks for whole parent chunks in the new order. An insertion between two chunks preserves both. An insertion inside a chunk splits that run, so the child generates those additions locally. The builder type and every entry's binding fingerprint must match. Tracing keeps helpers local to the requesting graph so spans have the right owner.

Binding properties and local additions share the same `keys-per-graph-shard` limit. An inlined entry still counts as an addition. A call to an inherited helper uses no space in the child's shard. Once a class reaches its target, Metro uses space in existing shards and creates extra nested classes only as needed. Helpers on other classes are static and take the original receiver explicitly. This lets a constructor call a helper before the shard containing it has been initialized.

Direct sets evaluate each `@ElementsIntoSet` collection once. Metro uses local variables for collections that fit in one chunk. When the collections alone exceed the limit, helpers store them in a list so the caller can loop over them twice. The first loop adds their sizes to the individual element count to compute capacity. The second appends the collections after all the individual elements.

### Graph sharding

Graph sharding is enabled by default. The default target is 2,000 binding keys per shard.

Small graphs act as their own shard and do not receive extra nested classes. Larger graphs place binding properties on generated shard classes, while the main graph stores references to those shards.

```kotlin
// Before
interface AppGraph {
  class Impl : AppGraph {
    private val firstProvider = First.MetroFactory.create()
    private val secondProvider = Second.MetroFactory.create(firstProvider)
    private val thirdProvider = Third.MetroFactory.create(secondProvider)
  }
}
```

```kotlin
// After
interface AppGraph {
  class Impl : AppGraph {
    internal val shard1 = Shard1()
    internal val shard2 = Shard2(this)

    private class Shard1 {
      internal val firstProvider = First.MetroFactory.create()
      internal val secondProvider = Second.MetroFactory.create(firstProvider)
    }

    private class Shard2(internal val graph: Impl) {
      internal val thirdProvider = Third.MetroFactory.create(graph.shard1.secondProvider)
    }
  }
}
```

`GraphPartitioner` keeps strongly connected components together. A cycle can therefore make one shard larger than the target. The 2,000-key setting is a target rather than a hard maximum.

Nested shard properties use the visibility needed for cross-shard access. Their backing fields remain private so generated JVM and JS code stays valid.

`enable-graph-sharding` controls the feature. `keys-per-graph-shard` controls the target size.

### Switching providers

`enable-switching-providers` is off by default. Enable it to share a generated provider class across eligible fields. Plain [`@Includes`](../dependency-graphs.md#includes) accessors that need providers can use this class even when the option is off.

In this example, both bindings are unscoped. Each provider stores its own ID.

```kotlin
interface AppGraph {
  class Impl : AppGraph {
    private val firstProvider = SwitchingProvider<First>(this, 1)
    private val secondProvider = SwitchingProvider<Second>(this, 0)

    private class SwitchingProvider<T>(
      private val graph: Impl,
      private val id: Int,
    ) : Provider<T> {
      override fun invoke(): T = when (id) {
        0 -> Second(graph.firstProvider()) as T
        1 -> First() as T
        else -> error("Unexpected SwitchingProvider id: " + id)
      }
    }
  }
}
```

A class with one binding omits the ID and switch. Otherwise Metro assigns consecutive IDs. Each shard starts at zero and gives [`SwitchingSuspendProvider`](suspend-providers.md#graph-fields) its own IDs. Above the [initializer limit](#initializer-chunking), `invoke` selects a helper by dividing the ID by the limit. Even a final helper with one case checks the ID.

By default, a scoped binding that's alone in its switch gets its own switching provider. When a scoped binding has a peer in its switch, they use one [shared dispatcher](../dependency-graphs.md#switching-providers). Each scoped provider stores its own ID and calls `dispatcher(id)` directly on a cache miss. If all N bindings are scoped, sharing saves N − 1 allocations when the graph is created. Each binding still caches its own value.

An assisted factory uses the dispatcher even when it's the only binding in the switch. `SingleCheckSwitchingProvider` caches the factory on first use. Each call to the factory still creates a fresh product.

If the switch only handles scoped bindings and assisted factories, the shared dispatcher stores just the graph or shard reference. If other unscoped bindings share the switch, the generated class implements both the provider and dispatcher interfaces. Their providers forward `invoke()` to `invoke(id)` with their stored ID on every call.

#### Indexed binding cache

The `indexed-binding-cache` compiler option defaults to `none`. It has no effect when switching providers are disabled. In `value_only` mode, each switch can store scoped values in one atomic array. In `all` mode, it can also store scoped providers in that array. Unscoped providers keep their fields in both modes.

Metro divides eligible scoped bindings into two groups. The first contains bindings that callers only request by value. The second contains bindings that need a provider. A `Provider` or `Lazy` request puts a binding in the second group. A factory can also need a provider for a plain value parameter.

Providers used by adapters during graph construction keep their fields. So do deferred cycle delegates and `@Provides` contributions to sets and maps. Metro also skips bindings it reserves for a child graph, including the targets of `@Binds` aliases the child reads.

The `indexed-binding-cache-threshold` compiler option sets the minimum number of eligible bindings per group in each switch. It defaults to `8` and accepts any positive integer. For example, a switch with eight values and seven providers indexes only the values at the default threshold. Lowering the threshold to `7` lets both groups use the array in `all` mode.

Metro skips a provider-only array when it can tell that graph construction would fill every slot. For example, a stored set factory captures the providers for its `@Binds` entries when the graph is built. The same can happen with stored map entries or a target shared by two assisted factories. Metro follows inline factory arguments to find those providers. If the switch already has an array for values, eligible providers can share it.

If an `@OnGraphInit` callback takes a `Service`, Metro follows the dependencies needed to construct it. If the callback takes a `Provider<Service>`, Metro counts only the provider. It can't predict whether the callback will invoke it.

Metro assigns consecutive IDs to indexed values first, then indexed providers. Each ID doubles as the array index. The remaining bindings get IDs after the last slot. Each group keeps its reverse initialization order.

For example, if 100 scoped bindings need only their values, their IDs run from 0 through 99. All 100 slots start empty. If the app reads ten distinct bindings, only those ten slots need guards.

The first caller installs a guard in the value slot. Once initialization succeeds, the cached value replaces the guard. If initialization fails before the slot has a value, the next caller retries with the same guard. Different slots can initialize concurrently.

A provider slot holds one provider for the life of the graph. Metro creates it on first use, which can happen during graph construction. If another binding requests the value directly, the generated code calls that same provider. A scoped provider releases its dispatcher once it caches the value. [Suspend bindings](suspend-providers.md#graph-fields) follow the same rule.

A switch with one binding calls it directly. A threshold of `1` lets a single eligible scoped binding get a cache and a dispatcher.

#### Switching provider tradeoffs

- They can reduce eager class loading and graph initialization work.
- Scoped providers and assisted factory providers dispatch on cache misses. Other switching providers dispatch on every call.
- A provider that caches a scoped value or an assisted factory releases its dispatcher after initialization. Other switching providers keep their graph or shard alive. In a mixed switch, one unscoped provider serves as the dispatcher.
- An unsharded root that initializes its providers in the constructor uses a local dispatcher. In an all-scoped switch without an indexed cache, the last provider to initialize can release it. Indexed caches, graph extensions, shards and graphs with split initialization retain the dispatcher.

## Generated binary size

### Smaller call sites

Several small changes keep per-site code down. Graphs read `this` and no longer store themselves in a field. Generated code wraps instances with `providerOf()` and SAM-converts provider lambdas to `Provider` directly. On JVM, fields in graphs, shards, and switching providers are package-private, which avoids synthetic accessors. `@JvmStatic` functions in objects and companion objects are called statically, so companion classes stay out of the caller's constant pool. On JS, converting a `Provider` to a function type calls a shared runtime helper.

### Supertype chunking

Large contribution graphs can exceed the JVM class-signature limit when thousands of interfaces appear in one generated supertype list.

```kotlin
// Before
interface AppGraph {
  class Impl : AppGraph, Contribution1, Contribution2, Contribution3, Contribution4
}
```

```kotlin
// After
interface AppGraph {
  class Impl : AppGraph, ContributionChunk_0, ContributionChunk_1 {
    interface ContributionChunk_0 : Contribution1, Contribution2
    interface ContributionChunk_1 : Contribution3, Contribution4
  }
}
```

`merged-supertype-chunk-size` controls how many contribution markers are grouped into each synthetic interface. Its default is `0`, which disables chunking. Values below `2` are also disabled.

Promoted parent interfaces can add more supertypes to a chunk. The configured size counts contribution markers rather than every resulting interface.

### IR contribution merging

Normally, contributions are visible during FIR processing and appear in graph metadata. `@MergeContributionsInIr` postpones contribution merging until the graph implementation is generated in IR.

This avoids building a large public graph supertype list in FIR. It can also combine well with supertype chunking for very large graphs.

Contributions merged only in IR are not available through:

- The source graph's Kotlin metadata.
- IDE completion.
- Graph includes.
- Kotlin/Native framework export.

Binding contributions can also use binding containers instead of adding one graph supertype per contributed implementation. `generate-contribution-providers` is disabled by default and can generate providers that expose only the bound type. This lets the implementation remain internal and can improve incremental compilation. The implementation type is no longer available directly from the graph unless it is exposed separately.

Preserve scope, replacement, and visibility rules when changing contribution representation.

### Generated member names

The default `member-naming-strategy` is `DESCRIPTIVE`. It keeps generated graphs readable.

```kotlin
private val accountRepositoryProvider = AccountRepository.MetroFactory.create()
private val authenticationServiceProvider =
  AuthenticationService.MetroFactory.create(accountRepositoryProvider)
```

`TYPED` and `MINIMAL` shorten generated names.

```kotlin
private val provider = AccountRepository.MetroFactory.create()
private val provider2 = AuthenticationService.MetroFactory.create(provider)
```

Short names reduce string-table size in unminified JVM artifacts. Nested shards restart their name allocator and can reuse the same short names across classes.

R8 and similar shrinkers can already rename private members. Do not assume the naming strategy changes the size of a fully minified artifact.

### Compile-time-only declarations

Some factory or mirror declarations exist for compiler metadata and cross-module discovery even when generated graph code does not need them at runtime. Eligible declarations can be marked `@ComptimeOnly` so JVM shrinkers can remove them.

Constant provider inlining must not remove a factory that is still needed to preserve lazy class initialization. Declaration mirrors must also remain available when compiler metadata does not provide the same information.

`omit-redundant-mirrors` is enabled by default on Kotlin 2.4.0 and newer. It is disabled by default on older Kotlin versions. Changes to mirrors need both binary-size measurements and cross-module coverage.

## Measuring changes

Measure each of these separately:

- Build time and allocations.
- Generated declarations and artifact size.
- Runtime startup.

An improvement in one area can regress another.

The benchmark project generates repeatable workloads and records compiler work, runtime work, and garbage collection. Its README describes stable seeds and allocation profiling.

```bash
cd benchmark
./run_benchmarks.sh metro
./run_benchmarks.sh metro --profile async-profiler-heap
./run_startup_benchmarks.sh jvm --modes metro
```

Compiler tracing measures work performed by FIR and IR extensions. Runtime tracing measures work performed by generated graphs. They answer different questions.

`enable-runtime-tracing` is disabled by default. Its additional spans and provider wrappers change startup costs, so traced runs should not be compared directly with uninstrumented benchmarks.

Graph metadata reports expose binding counts, provider properties, shard counts, and generated initialization methods. Reports are intended for debugging and add enough work that they should not be treated as free instrumentation.

Use ordinary box tests for small generated shapes and IR dump tests when generated structure matters. Large generated graphs belong in tests named `StressTest` and run with the existing `metro.enableLargeTests` property.

```bash
./gradlew :compiler-tests:test -Pmetro.enableLargeTests
```

## Defaults that affect performance

| Setting                           | Default       | Effect                                              |
|-----------------------------------|---------------|-----------------------------------------------------|
| `shrink-unused-bindings`          | `true`        | Removes unreachable bindings                        |
| `function-chunking-factor`        | `1.0`         | Scales function limits by `0.8` with runtime tracing |
| Binding expression depth          | `64`          | Splits deep generated expressions with getters      |
| `max-inline-binding-size`         | `112` on JVM, `768` elsewhere | Splits direct binding calls with getters |
| `defer-jvm-allocation`            | `false`       | Defers allocation for eligible local JVM bindings   |
| `cache-jvm-scoped-values`         | `false`       | Caches eligible scoped values in JVM graph fields   |
| `statements-per-init-fun`         | `25`          | Limits fields, cycle delegates and switch cases separately |
| `enable-graph-sharding`           | `true`        | Allows large graphs to use nested shards            |
| `keys-per-graph-shard`            | `2000`        | Sets the target number of bindings per shard        |
| `enable-switching-providers`      | `false`       | Keeps ordinary binding-specific provider generation |
| `indexed-binding-cache`           | `none`        | Keeps individual provider fields                    |
| `indexed-binding-cache-threshold` | `8`           | Sets the minimum per group of values or providers   |
| `force-provider-getters`          | `false`       | Rebuilds eligible providers on each read            |
| `merged-supertype-chunk-size`     | `0`           | Leaves contribution supertypes unchunked            |
| `multibinding-chunk-size`         | `64`          | Limits entries per multibinding helper              |
| `multibinding-getter-threshold`   | `25`          | Gives larger single-reader multibindings a getter   |
| `generate-static-annotations`     | `true`        | Adds platform static factory entry points           |
| `enable-provider-inlining`        | `true`        | Inlines eligible constant providers                 |
| `generate-contribution-providers` | `false`       | Keeps the default contribution representation       |
| `enable-runtime-tracing`          | `false`       | Leaves generated graphs uninstrumented              |
| `parallel-threads`                | `0`           | Keeps graph validation sequential                   |
| `buffered-ic-tracking`            | `true`        | Deduplicates incremental compilation records        |
| `member-naming-strategy`          | `DESCRIPTIVE` | Keeps generated member names readable               |

## Contributor guidelines

When changing graph generation:

- Preserve deterministic graph ordering, binding identity, visibility, initialization order, and lazy behavior.
- Keep cycle members together when partitioning graphs.
- Preserve contextual provider and suspend wrappers when reusing binding keys or adding generated properties.
- Record incremental compilation lookups even when a cache answers the request.
- Keep shared graph snapshots immutable when validating siblings in parallel.
- Prefer existing graph representations and runtime helpers over duplicate infrastructure.
- Use memory-conscious collections for retained graph state and ordinary collections for short-lived analysis when appropriate.

Check the [inline provider notes](inline-providers.md), [suspend provider notes](suspend-providers.md), and [runtime tracing notes](runtime-tracing.md) before changing their respective paths.
