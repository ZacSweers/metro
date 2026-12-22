# Graph Sharding

This document describes the implementation of graph sharding in Metro's compiler plugin.

## Problem

When a dependency graph has many bindings, the generated `Impl` graph implementation class can exceed JVM class file size limits.

## Solution Overview

Sharding distributes provider fields and their initialization logic across multiple nested classes ("shards"). Each shard is responsible for initializing a subset of provider fields.

### Key Design Decisions

1. Small graphs store provider properties directly on the graph. Larger graphs distribute them across nested classes.
2. The graph constructs its shards in dependency order. Each shard can read earlier shards through the graph. A shard that only needs the graph during initialization uses its constructor parameter directly.
3. Bindings in a dependency cycle stay together so the shard can initialize the providers that break the cycle.
4. Large multibindings can also use nested classes that contain only static helpers. These classes need no instance on the graph.

## Architecture

### Files

```
metro-common/src/main/kotlin/dev/zacsweers/metro/compiler/graph/
└── GraphPartitioner.kt              # SCC-aware partitioning algorithm

compiler/src/main/kotlin/dev/zacsweers/metro/compiler/ir/graph/
├── IrBindingGraph.kt                # Records dependency cycles during validation
├── GraphLayout.kt                   # Groups binding properties and assigns switching provider IDs
├── IrGraphGenerator.kt              # Initializes shards and their properties
└── sharding/
    ├── IrGraphShardGenerator.kt     # Declares shards and their properties
    ├── MultibindingShards.kt        # Places helpers for large collections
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
ValidationResult  (dependency order and any groups of keys that must stay together)
    │
    ▼
ValidationResult.layout()
    │
    ▼
GraphLayout  (properties and switching provider IDs for each shard)
    │
    ▼
IrGraphShardGenerator.generateShards()
    │
    ▼
List<Shard>  (each shard and its declared properties)
    │
    ▼
IrGraphGenerator  (initializes the providers and constructs the shards)
```

## Partitioning Algorithm

When a graph has a cycle spanning several keys, `IrBindingGraph.finishSeal()` uses `partitionBySCCs(keysPerGraphShard = 1)` to keep each strongly connected component (SCC) together in dependency order. Acyclic graphs can use the sorted keys directly.

`GraphLayout.kt` keeps all the properties for a key in the same shard. For example, a Metro provider and its adapter for another provider type each take a slot toward `keysPerGraphShard`.

When a group leaves space in an earlier shard, Metro can fill it with a later binding. Metro checks the most recent shard with room and only puts the binding there if all its dependencies are available by then. This includes dependencies reached through aliases and inlined bindings.

The following pseudocode shows how `GraphPartitioner.kt` groups keys.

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

A single cycle can exceed `keysPerGraphShard`. Metro keeps the whole cycle in one shard to preserve initialization order. The sharding report shows the number of properties in each shard.

## IR Code Generation

`IrGraphShardGenerator` declares all properties before `IrGraphGenerator` generates their initializers. A property can then refer to an earlier shard through the field that holds that shard on the graph.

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
// In IrGraphShardGenerator.declareProperties()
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

### Multibinding Helpers

`MultibindingShards` counts each entry a helper adds against the space left after the shard's properties and earlier helpers. A graph extension can reuse an ancestor's helper if the builder type, ordered entries and dependencies match. An extension that requests a direct map can reuse its grandparent's helper even if its parent requests a provider of that map.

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
| `keysPerGraphShard`    | `2000`  | Target number of properties and multibinding entries per shard |
| `statementsPerInitFun` | `25`    | Max statements per init function        |

## Diagnostics

When `reportsDestination` is set, `ShardingDiagnostics.kt` generates a report under `sharding-plan/` for each graph with multiple property shards. If sharding is enabled and you change `keysPerGraphShard`, Metro warns you when the graph still fits in one shard.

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
