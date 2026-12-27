// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.asCanonicalProviderKey
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.irGetProperty
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.sourceGraphIfMetroGraph
import dev.zacsweers.metro.compiler.ir.transformers.ValidationResult
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.isSubtypeOf

/** A graph accessor can return a stored provider directly if its declared type accepts it. */
context(metro: IrMetroContext)
internal fun WrappedType.Provider<IrType>.needsAccessorAdapter(
  storedKey: IrContextualTypeKey,
  returnType: IrType,
): Boolean {
  // An @Binds alias can reuse the same provider even when invariance makes the subtype check fail.
  val isMetroProvider = providerType == MetroIds.ClassIds.metroProvider
  if (isMetroProvider && innerType.isScalarLeaf()) {
    return false
  }

  return !storedKey.toIrType().isSubtypeOf(returnType, metro.irTypeSystemContext)
}

/** All reads of a binding use the same slot, including requests through an alias. */
internal class CacheSlot(val index: Int, kind: Kind) {
  enum class Kind {
    VALUE,
    PROVIDER,
  }

  val storesProvider = kind == Kind.PROVIDER
}

/**
 * Represents a binding property along with the contextual type key it was stored under. This allows
 * consumers to know whether the property returns a provider or instance type.
 *
 * @property property The binding property itself or the cache that holds its value or provider
 * @property cacheSlot The dispatch ID and the kind of object stored at that index. The stored key
 *   still identifies the provider kind so a suspend read can be emitted at the call site.
 * @property storedKey The contextual type key the property was stored under
 * @property isIncludedAccessor Whether this property represents an accessor from an included
 *   dependency.
 * @property shardProperty If non-null, the property lives in a shard class and must be accessed
 *   through this shard property (e.g., `graph.shard1.providerProperty`)
 * @property ownerGraphKey If non-null, this property was found in an ancestor context with this
 *   graph key. Used to determine if ancestor chain access is needed.
 */
internal data class BindingProperty(
  val property: IrProperty,
  val storedKey: IrContextualTypeKey,
  val isIncludedAccessor: Boolean,
  val shardProperty: IrProperty? = null,
  val ownerGraphKey: IrTypeKey? = null,
  val cacheSlot: CacheSlot? = null,
)

/**
 * Tracks binding properties by their contextual type key. The contextual type key distinguishes
 * between scalar and provider access (e.g., `Foo` vs `Provider<Foo>`) as well as multibinding
 * variants (e.g., `Map<K, V>` vs `Map<K, Provider<V>>`).
 *
 * Supports hierarchical lookup through parent contexts for extension graphs. When a property is
 * found in a parent context, the returned [BindingProperty] includes the
 * [BindingProperty.ownerGraphKey] to indicate which ancestor owns the property.
 */
internal class BindingPropertyContext(
  graph: ValidationResult,
  private val parent: BindingPropertyContext? = null,
) {
  /** Extensions have an owning graph even if they need no parent bindings. */
  val isRoot: Boolean
    get() = parent == null

  val graphExtensionImpls = graph.graphExtensionImpls

  private val graphKey = graph.node.typeKey
  private val bindingGraph = graph.bindingGraph
  private val sortedKeys = graph.sealResult.sortedKeys

  private var parentProperty: IrProperty? = null

  private val properties = mutableMapOf<IrContextualTypeKey, BindingProperty>()

  // A parent's multibinding helpers need to know which children can reuse them.
  private var pendingChildren: MutableMap<IrBindingGraph, BindingPropertyContext>? = null

  fun prepareChild(graph: ValidationResult): BindingPropertyContext {
    val children =
      pendingChildren
        ?: mutableMapOf<IrBindingGraph, BindingPropertyContext>().also {
          pendingChildren = it
        }

    return children.getOrPut(graph.bindingGraph) { BindingPropertyContext(graph, this) }
  }

  /** Release the parent's reference as soon as the child starts generating its own properties. */
  fun child(graph: ValidationResult): BindingPropertyContext =
    pendingChildren?.remove(graph.bindingGraph) ?: BindingPropertyContext(graph, this)

  /** A sibling can request a child through the synchronous getter on their common parent. */
  context(context: IrMetroContext)
  fun childForProperty(property: BindingProperty): IrClass? {
    val ownerKey = property.ownerGraphKey
    val owner =
      if (ownerKey == null) {
        this
      } else {
        checkNotNull(findAncestorContext(ownerKey))
      }

    val key = property.storedKey.typeKey
    val child = owner.graphExtensionImpls[key] ?: return null
    if (owner.bindingGraph.findBinding(key) !is IrBinding.GraphExtension) {
      return null
    }

    return child
  }

  context(context: IrMetroContext)
  fun childForSuspendAccess(property: BindingProperty): IrClass? =
    childForProperty(property)?.takeIf { it.needsLifecycleInit() }

  /** Factory parameters can request either the parent implementation or its source interface. */
  context(metro: IrMetroContext)
  fun registerParent(type: IrType, property: IrProperty) {
    parentProperty = property
    put(IrContextualTypeKey(IrTypeKey(type)), property)

    val implementation = type.rawTypeOrNull() ?: return
    val source = implementation.sourceGraphIfMetroGraph
    if (source != implementation) {
      put(IrContextualTypeKey(IrTypeKey(source)), property)
    }
  }

  /** Each extension stores its immediate parent, even when it lives outside the parent class. */
  context(scope: IrBuilderWithScope)
  fun ancestor(graph: IrExpression, key: IrTypeKey): IrExpression {
    var current = this
    var instance = graph
    while (true) {
      val property = current.parentProperty ?: break
      current = current.parent ?: break
      instance = scope.irGetProperty(instance, property)
      if (current.graphKey == key) {
        return instance
      }
    }

    reportCompilerBug("No ancestor graph property chain found for $key")
  }

  /** A builder helper and the graph or shard instance it reads its entries from. */
  class MultibindingChunk(
    val function: IrSimpleFunction,
    val keys: List<IrTypeKey>,
    val ownerGraphKey: IrTypeKey,
    val shardProperty: IrProperty?,
    val needsGraphParameter: Boolean,
  )

  // A direct map and its provider use different builders. A child can skip an incompatible
  // helper on its parent and still reuse one from its grandparent.
  private val chunks by irLazy {
    mutableMapOf<IrContextualTypeKey, MutableMap<IrTypeKey, MultibindingChunk>>()
  }

  /** Records a helper so extension graphs can find it with [reusableChunk]. */
  fun registerChunk(collection: IrContextualTypeKey, chunk: MultibindingChunk) {
    val byFirstKey = chunks.getOrPut(collection) { mutableMapOf() }
    byFirstKey[chunk.keys.first()] = chunk
  }

  /**
   * Returns an ancestor's helper that adds the same run of [entries] starting at [start], if any.
   *
   * A child's entry can land anywhere in the sorted entries. Match the entire run starting at
   * [start] so an insertion only invalidates the helper it splits. A child can also replace a
   * dependency of an inherited entry without changing the entry's key.
   */
  fun reusableChunk(
    collection: IrContextualTypeKey,
    entries: List<IrTypeKey>,
    start: Int,
  ): MultibindingChunk? {
    val first = entries[start]
    var ancestor = parent
    while (ancestor != null) {
      val chunk = ancestor.chunks[collection]?.get(first)
      if (chunk != null && matchesEntries(ancestor, chunk.keys, start, entries)) {
        return chunk
      }

      ancestor = ancestor.parent
    }

    return null
  }

  /** Reuse requires the same entries in the same order with the same dependencies. */
  fun matchesEntries(
    ancestor: BindingPropertyContext,
    keys: List<IrTypeKey>,
    start: Int,
    entries: List<IrTypeKey>,
  ): Boolean {
    if (start + keys.size > entries.size) {
      return false
    }

    for ((offset = index, key = value) in keys.withIndex()) {
      if (entries[start + offset] != key) {
        return false
      }

      if (!matchesBinding(ancestor, key)) {
        return false
      }
    }

    return true
  }

  fun matchesBinding(ancestor: BindingPropertyContext, key: IrTypeKey): Boolean {
    val signature = signatures[key] ?: return false
    return signature == ancestor.signatures[key]
  }

  /**
   * Signatures of this graph's bindings, keyed by type key. Bindings that can't be compared with
   * another graph's are left out.
   */
  private val signatures: Map<IrTypeKey, BindingSignature.Resolved> by irLazy {
    buildMap {
      // Dependencies come before their consumers, so their signatures already exist.
      for (key in sortedKeys) {
        val binding = bindingGraph.findBinding(key) ?: continue
        val candidate = resolveSignature(binding, this) ?: continue

        // Sharing equal signatures lets consumers compare each shared dependency by identity.
        val ancestor = nearestAncestorWith(key)?.signatures?.get(key)
        put(
          key,
          if (ancestor != null && candidate == ancestor) {
            ancestor
          } else {
            candidate
          },
        )
      }
    }
  }

  private fun resolveSignature(
    binding: IrBinding,
    known: Map<IrTypeKey, BindingSignature.Resolved>,
  ): BindingSignature.Resolved? {
    if (binding.isSuspend) {
      return null
    }
    val owner = binding.sharedInstanceOwner()
    if (owner != null) {
      return BindingSignature.Resolved.Shared(owner)
    }
    val signature = binding.signature() ?: return null
    val dependencySignatures =
      binding.dependencies.map { dependency ->
        dependencySignature(dependency, known) ?: return null
      }
    return BindingSignature.Resolved.Built(
      signature = signature,
      dependencySignatures = dependencySignatures,
    )
  }

  private fun dependencySignature(
    dependency: IrContextualTypeKey,
    known: Map<IrTypeKey, BindingSignature.Resolved>,
  ): BindingSignature.Resolved? {
    val signature = known[dependency.typeKey]
    if (signature != null) {
      return signature
    }
    if (!dependency.hasDefault) {
      return null
    }
    val binding = bindingGraph.findBinding(dependency.typeKey)
    val isAbsent = binding == null || binding is IrBinding.Absent
    return if (isAbsent) {
      BindingSignature.Resolved.Absent
    } else {
      null
    }
  }

  /**
   * Returns the graph that owns this binding's shared instance, or null if each graph builds its
   * own.
   */
  private fun IrBinding.sharedInstanceOwner(): IrTypeKey? =
    when (this) {
      is IrBinding.GraphDependency -> token?.ownerGraphKey
      is IrBinding.BoundInstance -> token?.ownerGraphKey ?: graphKey
      else -> graphKey.takeIf { isScoped() }
    }

  /**
   * Finds an ancestor property this graph can reuse for [key] without changing either resolved
   * graph.
   *
   * The nearest ancestor that has a binding for [key] decides. Its binding must build the same
   * value, so its signature has to match this graph's. Bindings an ancestor owns are shared through
   * tokens instead.
   */
  context(metroContext: IrMetroContext)
  fun reusableBinding(key: IrContextualTypeKey): BindingProperty? {
    if (key.hasDefault) {
      return null
    }
    val ancestor = nearestAncestorWith(key.typeKey) ?: return null
    val signature = signatures[key.typeKey] as? BindingSignature.Resolved.Built ?: return null
    if (signature != ancestor.signatures[key.typeKey]) {
      return null
    }
    val property = ancestor.get(key.canonicalize()) ?: return null
    return property.copy(ownerGraphKey = property.ownerGraphKey ?: ancestor.graphKey)
  }

  /**
   * Returns the nearest ancestor whose graph has a binding for [key].
   *
   * This walks up one level at a time. Graph trees are shallow, so it's only a few lookups. A
   * precomputed map from keys to ancestors would copy every ancestor's keys into each graph.
   */
  private fun nearestAncestorWith(key: IrTypeKey): BindingPropertyContext? {
    var current = parent
    while (current != null) {
      if (key in current.bindingGraph) {
        return current
      }
      current = current.parent
    }
    return null
  }

  /** Lazily computed map of ancestor graph keys to their contexts. */
  private val ancestorContextCache: Map<IrTypeKey, BindingPropertyContext> by irLazy {
    buildMap {
      var current: BindingPropertyContext? = parent
      while (current != null) {
        put(current.graphKey, current)
        current = current.parent
      }
    }
  }

  fun put(
    key: IrContextualTypeKey,
    property: IrProperty,
    shardProperty: IrProperty? = null,
    cacheSlot: CacheSlot? = null,
  ) {
    val binding = bindingGraph.findBinding(key.typeKey)
    properties[key] =
      BindingProperty(
        property = property,
        storedKey = key,
        isIncludedAccessor = binding is IrBinding.GraphDependency && binding.getter != null,
        shardProperty = shardProperty,
        cacheSlot = cacheSlot,
      )
  }

  /**
   * Looks up a property for the given contextual type key.
   *
   * For non-provider requests, this will also try the provider variant of the key since a provider
   * property can satisfy an instance request (via .invoke()).
   *
   * When [searchParents] is true, this will search parent contexts if the key is not found locally.
   * Properties found in parent contexts will have [BindingProperty.ownerGraphKey] set to indicate
   * which ancestor owns the property. By default, only the local context is searched.
   *
   * @param key The contextual type key to look up
   * @param searchParents Whether to search parent contexts if not found locally (default: false)
   * @return A [BindingProperty] containing both the property and the key it was stored under, or
   *   null if no matching property exists.
   */
  context(metroContext: IrMetroContext)
  fun get(key: IrContextualTypeKey, searchParents: Boolean = false): BindingProperty? {
    properties[key]?.let {
      return it
    }

    // Properties use one canonical Metro Provider/SuspendProvider layer regardless of how many
    // scalar wrappers the consumer requested. Preserve map value structure while normalizing the
    // outer stack, and prefer the provider kind required by the innermost scalar wrapper.
    val canonicalKey = key.canonicalize()
    val providerKey = canonicalKey.asCanonicalProviderKey(usesSuspendProvider = false)
    val suspendProviderKey = canonicalKey.asCanonicalProviderKey(usesSuspendProvider = true)
    val providerLookupKeys =
      if (key.wrappedType.usesSuspendProvider() == true) {
        listOf(suspendProviderKey, providerKey)
      } else {
        listOf(providerKey, suspendProviderKey)
      }
    for (providerLookupKey in providerLookupKeys) {
      properties[providerLookupKey]?.let {
        return it
      }
    }

    reusableBinding(key)?.let {
      return it
    }

    // For aliases, try the aliased target
    bindingGraph.findBinding(key.typeKey)?.let {
      if (it is IrBinding.Alias && it.kotlinClassMap == null) {
        return get(key.withIrTypeKey(it.aliasedType), searchParents)
      }
    }

    // Search parent context if allowed
    if (searchParents && parent != null) {
      parent.get(key, searchParents = true)?.let { parentResult ->
        // Mark with the owner graph key (use parent's key or propagate existing)
        return parentResult.copy(ownerGraphKey = parentResult.ownerGraphKey ?: parent.graphKey)
      }
    }

    return null
  }

  /**
   * Finds the ancestor context with the given graph key.
   *
   * @param targetGraphKey The graph type key to find
   * @return The ancestor context with the matching graph key, or null if not found
   */
  fun findAncestorContext(targetGraphKey: IrTypeKey): BindingPropertyContext? =
    ancestorContextCache[targetGraphKey]

  context(metroContext: IrMetroContext)
  operator fun contains(key: IrContextualTypeKey): Boolean = get(key) != null
}
