# Graph Sharding

This document describes the implementation of graph sharding in Metro's compiler plugin.

## Problem

When a dependency graph has many bindings, the generated `Impl` graph implementation class can exceed JVM class file size limits.

## Solution Overview

Sharding distributes provider fields and their initialization logic across multiple nested classes ("shards"). Each shard is responsible for initializing a subset of provider fields.

### Key Design Decisions

1. **Provider fields live on the shards** — This keeps the main graph class small even when there are thousands of providers. If all the bindings fit in a single shard or sharding is disabled, the graph itself acts as that shard.

2. **Shards are private nested classes** — A shard can access its own providers directly. Only shards that need bound instances or providers from other shards take a reference to the graph.

3. **The graph keeps an instance of each shard** — The graph creates the shards in dependency order. This lets a later shard access providers on earlier shards through the graph.

4. **SCC-aware partitioning** — Bindings that form dependency cycles (broken by `Provider`/`Lazy`) are kept together in the same shard to maintain correct initialization order.

## Architecture

### Files

```
metro-common/src/main/kotlin/dev/zacsweers/metro/compiler/graph/
└── GraphPartitioner.kt              # SCC-aware partitioning algorithm

compiler/src/main/kotlin/dev/zacsweers/metro/compiler/ir/graph/
├── IrBindingGraph.kt                # Plans shard groups
├── IrGraphGenerator.kt              # Initializes shards and their properties
└── sharding/
    ├── IrGraphShardGenerator.kt     # IR code generation for shards
    └── ShardingDiagnostics.kt       # Diagnostic report generation
```

### Data Flow

```
GraphTopology (from topological sort)
    │
    ▼
IrBindingGraph.finishSeal()
    │
    ▼
GraphTopology.partitionBySCCs()
    │
    ▼
List<List<IrTypeKey>>  (planned shard groups)
    │
    ▼
IrGraphShardGenerator.generateShards()
    │
    ▼
ShardResult  (shards, binding lookup, and whether the graph is its own shard)
    │
    ▼
IrGraphGenerator  (initializes the providers and constructs the shards)
```

## Partitioning Algorithm

`GraphPartitioner.kt` implements SCC-aware partitioning:

1. **Input**: `GraphTopology` containing topologically sorted keys and SCC information
2. **Process**:
   - Iterate through sorted keys in order
   - Group consecutive keys into partitions up to `keysPerGraphShard` limit
   - Never split an SCC across partitions (cycles must stay together)
3. **Output**: `List<List<T>>` where each inner list contains the keys for a planned shard

```kotlin
// Pseudocode
fun partitionBySCCs(keysPerGraphShard: Int): List<List<T>> {
    val partitions = mutableListOf<List<T>>()
    var currentBatch = mutableListOf<T>()
    val processedComponents = mutableSetOf<Int>()

    fun flushBatch() {
        if (currentBatch.isNotEmpty()) {
            partitions.add(currentBatch)
            currentBatch = mutableListOf()
        }
    }

    // Keep the keys in initialization order within each cycle.
    val validKeys = sortedKeys.filter { it in adjacency.forward }
    val groups = validKeys.groupBy { componentOf[it] }

    for (key in validKeys) {
        val componentId = componentOf[key]
        val sccVertices = groups.getValue(componentId)
        val sccSize = sccVertices.size

        if (sccSize > 1) {
            // Multi-node SCC - add entire cycle as a group
            if (!processedComponents.add(componentId)) {
                continue
            }
            if (currentBatch.size + sccSize > keysPerGraphShard) {
                flushBatch()
            }
            currentBatch.addAll(sccVertices)
        } else {
            // Single node - add individually
            if (currentBatch.size + 1 > keysPerGraphShard) {
                flushBatch()
            }
            currentBatch.add(key)
        }
    }
    flushBatch()
    return partitions
}
```

### Handling Oversized SCCs

If a single SCC exceeds `keysPerGraphShard`, it's kept together anyway. This is correct because:
- Breaking the cycle would cause incorrect initialization order
- Large SCCs are rare in practice
- The sharding plan flags shards that exceed the limit

## IR Code Generation

`IrGraphShardGenerator.kt` generates the actual IR:

### Generated Structure

```kotlin
class Impl : AppGraph {
    private val shard1 = Shard1()
    private val shard2 = Shard2(this)

    private class Shard1 {
        internal val service1Provider = DoubleCheck.provider(Service1.MetroFactory.create())
        internal val service2Provider = DoubleCheck.provider(Service2.MetroFactory.create())
    }

    private class Shard2(graph: Impl) {
        internal val service3Provider = DoubleCheck.provider(
            Service3.MetroFactory.create(graph.shard1.service1Provider, graph.shard1.service2Provider)
        )
    }
}
```

### JVM Visibility Considerations

On JVM, nested classes are compiled as separate class files. In the example above, `Shard2` needs access to the providers on `Shard1`. A private property on `Shard1` wouldn't be visible to `Shard2`.

Metro makes the provider properties `internal` so generated code can access them across shards. The backing fields stay private for JS and KLIB validation.

```kotlin
// In IrGraphShardGenerator.generateNestedShardClasses()
shardClass.addProperty {
    // ...
    visibility = DescriptorVisibilities.INTERNAL
}.apply {
    // ...
    ensureInitialized(
        shardBinding.propertyKind,
        shardBinding.irType,
        backingFieldVisibility = DescriptorVisibilities.PRIVATE,
    )
}
```

### Chunking Within Shards

If a shard has many statements, they're further chunked into private `init()`, `init2()`, etc. functions to avoid method size limits:

```kotlin
private class Shard1 {
    private fun init() { /* first batch */ }
    private fun init2() { /* second batch */ }

    init {
        init()
        init2()
    }
}
```

This is controlled by `statementsPerInitFun` (default: 25).

## Configuration

| Option                 | Default | Description                             |
|------------------------|---------|-----------------------------------------|
| `enableGraphSharding`  | `true`  | Enable/disable sharding                 |
| `keysPerGraphShard`    | `2000`  | Target number of binding keys per shard |
| `statementsPerInitFun` | `25`    | Max statements per init function        |

## Diagnostics

When `reportsDestination` is set, `ShardingDiagnostics.kt` generates a report under `sharding-plan/` for each graph with multiple shards. If sharding is enabled and you change `keysPerGraphShard`, Metro warns you when the graph still fits in one shard.

```
=== Metro Graph Sharding Plan ===

Graph: com.example.AppGraph
Total bindings: 5000
Keys per shard limit: 2000
Shard count: 3
Sharding enabled: true

Initialization order: Shard1 → Shard2 → Shard3

Shard 1:
  Class: Shard1
  Bindings: 2000
  Outgoing cross-shard edges: 0
  Binding keys (first 5):
    - Service1
    - Service2
    ...
```

## Testing

- **Box tests**: `compiler-tests/src/test/data/box/dependencygraph/sharding/` - Runtime verification
- **IR dump tests**: `compiler-tests/src/test/data/dump/ir/dependencygraph/sharding/` - Generated IR verification
- **Unit tests**: `metro-common/src/test/kotlin/dev/zacsweers/metro/compiler/graph/GraphPartitionerTest.kt` - Partitioning algorithm

Test directives:
```kotlin
// ENABLE_GRAPH_SHARDING: true
// KEYS_PER_GRAPH_SHARD: 2
```
