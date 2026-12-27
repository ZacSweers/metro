// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.sharding

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.ir.ClassFactory
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.MemberNamer
import dev.zacsweers.metro.compiler.ir.addAnnotationCompat
import dev.zacsweers.metro.compiler.ir.allocateName
import dev.zacsweers.metro.compiler.ir.deepCopyWithSymbols
import dev.zacsweers.metro.compiler.ir.graph.BindingPropertyContext
import dev.zacsweers.metro.compiler.ir.graph.CacheSlot
import dev.zacsweers.metro.compiler.ir.graph.IrBinding
import dev.zacsweers.metro.compiler.ir.graph.IrBindingGraph
import dev.zacsweers.metro.compiler.ir.graph.PropertyKind
import dev.zacsweers.metro.compiler.ir.graph.ShardLayout
import dev.zacsweers.metro.compiler.ir.graph.SwitchingProviderLayout
import dev.zacsweers.metro.compiler.ir.graph.ensureInitialized
import dev.zacsweers.metro.compiler.ir.graph.setJvmCacheType
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.isExternalParent
import dev.zacsweers.metro.compiler.ir.writeDiagnostic
import dev.zacsweers.metro.compiler.newName
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.builders.declarations.addConstructor
import org.jetbrains.kotlin.ir.builders.declarations.addField
import org.jetbrains.kotlin.ir.builders.declarations.addProperty
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.makeNullable
import org.jetbrains.kotlin.ir.types.starProjectedType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.types.typeWithParameters
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.copyTypeParametersFrom
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.platform.jvm.isJvm

/**
 * Generates IR for shard classes when graph sharding is enabled.
 *
 * When a dependency graph has many bindings, the generated class can exceed JVM class size limits.
 * Sharding distributes provider properties across static nested shard classes. Each shard owns a
 * subset of providers. The main graph class keeps field instances of each shard.
 *
 * There are two modes of operation:
 * 1. **Single shard (graph-as-shard)**: When sharding is disabled or the graph is small enough,
 *    properties are placed directly on the graph class. The graph class acts as its own "shard"
 *    with no nested classes.
 * 2. **Multiple shards**: When the graph exceeds the shard threshold, Metro can distribute
 *    properties across static nested shard classes. A shard receives a reference to the main graph
 *    only if it needs to access bound instances or dependencies from other shards.
 *
 * Example generated structure (multiple shards):
 * ```kotlin
 * class Impl : AppGraph {
 *   private val shard1 = Shard1()
 *   private val shard2 = Shard2(this)
 *
 *   private class Shard1 {
 *     val repoProvider: Provider<Repository> = Repository.MetroFactory.create()
 *     val apiProvider: Provider<ApiService> = ApiService.MetroFactory.create(repoProvider)
 *   }
 *
 *   private class Shard2(graph: Impl) {
 *     val serviceProvider: Provider<Service> = Service.MetroFactory.create(graph.shard1.repoProvider)
 *   }
 * }
 * ```
 *
 * @param graphClass The main graph implementation class
 * @param bindingGraph The binding graph for dependency lookups
 * @param propertyNameAllocator Name allocator for properties on the graph class
 */
internal class IrGraphShardGenerator(
  context: IrMetroContext,
  private val graphClass: IrClass,
  private val bindingGraph: IrBindingGraph,
  private val propertyNameAllocator: NameAllocator,
  private val classNameAllocator: NameAllocator,
) : IrMetroContext by context {

  /** Declare every property before an initializer can refer to one in a different shard. */
  fun generateShards(
    layouts: List<ShardLayout>,
    exposedShards: Set<Int>,
    bindings: BindingPropertyContext,
    diagnosticTag: String,
  ): List<Shard> {
    if (layouts.isEmpty()) {
      return emptyList()
    }

    // A small graph declares the properties directly on its implementation class.
    val single = layouts.singleOrNull()
    if (single != null) {
      return listOf(
        Shard(
          index = 0,
          shardClass = graphClass,
          layout = single,
          properties = graphClass.declareProperties(single, propertyNameAllocator, null, bindings),
          propertyNameAllocator = propertyNameAllocator,
          classNameAllocator = classNameAllocator,
        ),
      )
    }

    val classes =
      layouts.indices.map { index ->
        graphClass.addShardClass(
          classNameAllocator.newName("Shard${index + 1}").asName(),
          index in exposedShards,
          copyGraphParameters = graphClass.typeParameters.isNotEmpty(),
        )
      }
    val shards = layouts.mapIndexed { index, layout ->
      classes[index].declareShard(index, layout, bindings)
    }

    writeDiagnostic("sharding-plan", "$diagnosticTag.txt") {
      ShardingDiagnostics.generateShardingPlanReport(
        graphClass = graphClass,
        shards = shards,
        initOrder = shards.indices.toList(),
        totalBindings = shards.sumOf { it.bindings.size },
        options = options,
        bindingGraph = bindingGraph,
      )
    }

    return shards
  }

  private fun IrClass.declareShard(
    index: Int,
    layout: ShardLayout,
    bindings: BindingPropertyContext,
  ): Shard {
    val fieldName = propertyNameAllocator.newName("shard${index + 1}").asName()
    val shardType = symbol.typeWithParameters(graphClass.typeParameters)
    val field = graphClass.addReference(fieldName, shardType)
    val names =
      NameAllocator(mode = NameAllocator.Mode.COUNT).apply {
        reserveName(MetroIds.StringNames.GRAPH)
      }
    val properties = declareProperties(layout, names, field, bindings)
    val constructor = addConstructor {
      isPrimary = true
      origin = Origins.Default
    }

    // Constructors can use the graph parameter directly. Only methods need a stored graph.
    val graphName = Name.identifier(MetroIds.StringNames.GRAPH)
    val graphParam =
      if (layout.needsGraph) {
        constructor.addValueParameter(graphName, graphClass.defaultType)
      } else {
        null
      }

    return Shard(
      index = index,
      shardClass = this,
      layout = layout,
      field = field,
      properties = properties,
      graphParam = graphParam,
      graphProperty =
        graphParam?.let { irLazy { addReference(graphName, graphClass.defaultType) } },
      propertyNameAllocator = names,
      classNameAllocator = NameAllocator(mode = NameAllocator.Mode.COUNT),
    )
  }

  private fun IrClass.declareProperties(
    layout: ShardLayout,
    names: NameAllocator,
    shardField: IrProperty?,
    bindings: BindingPropertyContext,
  ): Shard.Properties {
    // Nested shards use the shortest names whenever the graph uses shortened names.
    val nested = shardField != null
    val shorten = nested && memberNamer != MemberNamer.Descriptive
    val namer =
      if (shorten) {
        MemberNamer.Minimal
      } else {
        memberNamer
      }

    // Only localize dispatchers in an unsplit root. Each deferred delegate has a field,
    // so the delegates also fit whenever the field initializers fit.
    val localDispatchers = !nested && bindings.isRoot && layout.initializeInConstructor

    fun field(type: IrType, hint: String, sharedAcrossShards: Boolean): IrProperty {
      val property = addProperty {
        name = names.allocateName(namer, MemberNamer.Kind.PROVIDER) { hint }.asName()
        visibility =
          if (nested && sharedAcrossShards) {
            DescriptorVisibilities.INTERNAL
          } else {
            DescriptorVisibilities.PRIVATE
          }
      }

      return property.ensureInitialized(PropertyKind.FIELD, type, DescriptorVisibilities.PRIVATE)
    }

    fun declareSwitch(group: SwitchingProviderLayout, isSuspend: Boolean): Shard.SwitchingFields? {
      val type = group.dispatcherType ?: return null
      val hint =
        if (isSuspend) {
          "suspendDispatcher"
        } else {
          "dispatcher"
        }
      val dispatcher =
        if (localDispatchers) {
          null
        } else {
          field(type, hint, sharedAcrossShards = false)
        }
      val cache =
        when {
          group.cacheSize == 0 -> null
          isSuspend ->
            field(metroSymbols.suspendIndexedBindingCache.defaultType, "suspendCache", true)
          else -> field(metroSymbols.indexedBindingCache.defaultType, "cache", true)
        }

      return Shard.SwitchingFields(dispatcher, cache)
    }

    // Small graphs run field initializers in declaration order. Declare each dispatcher before
    // the first provider that reads it.
    val synchronous = declareSwitch(layout.synchronous, isSuspend = false)
    val suspending = declareSwitch(layout.suspending, isSuspend = true)
    val properties = mutableMapOf<IrContextualTypeKey, ShardProperty>()

    for (binding in layout.bindings) {
      val key = binding.contextKey
      val slotKind = binding.cacheSlotKind
      if (slotKind != null) {
        val fields =
          if (key.isWrappedInSuspendProvider) {
            suspending
          } else {
            synchronous
          }

        val slot = CacheSlot(checkNotNull(binding.switchingId), slotKind)
        bindings.put(key, checkNotNull(fields?.cache), shardField, cacheSlot = slot)
        continue
      }

      val property = addProperty {
        name = names.allocateName(namer, binding.kind) { binding.nameHint.asString() }.asName()
        visibility =
          if (nested) {
            DescriptorVisibilities.INTERNAL
          } else {
            DescriptorVisibilities.PRIVATE
          }
      }
      key.typeKey.qualifier?.ir?.let { property.addAnnotationCompat(it.deepCopyWithSymbols()) }

      val factory = binding.directConstructorFactory()
      // A field initializer cannot capture inputs assigned later by a chunked setup method.
      val direct = layout.initializeInConstructor && binding.onlyValueReads
      if (direct && factory != null) {
        val lockType = factory.scopeLockType(binding)
        if (lockType != null) {
          val lock = addField(names.newName("scopeLock"), lockType, DescriptorVisibilities.PRIVATE)
          property.ensureInitialized(PropertyKind.GETTER, binding.typeKey.type)
          properties[key] = ShardProperty(property, binding, ScopedConstructor(factory, lock))
          bindings.put(binding.binding.contextualTypeKey, property)
          continue
        }
      }

      // Nested accessors can cross shards. JS and KLIB still require private backing fields.
      property.ensureInitialized(
        binding.propertyKind,
        binding.irType,
        backingFieldVisibility = DescriptorVisibilities.PRIVATE,
      )

      if (factory != null) {
        val doubleCheck = metroSymbols.metroFrameworkSymbols.doubleCheck
        val cacheType = doubleCheck.typeWith(binding.typeKey.type)
        property.setJvmCacheType(cacheType, doubleCheck.starProjectedType)
      }

      properties[key] = ShardProperty(property, binding)
      bindings.put(key, property, shardField)
    }

    if (platform.isJvm() && layout.synchronous.dispatcherType != null) {
      val storageType = metroSymbols.metroProvider.starProjectedType
      for (entry in layout.synchronous.bindings) {
        // The prefix of indexed IDs shares one array. Only later IDs have their own fields.
        if (entry.id < layout.synchronous.cacheSize) {
          continue
        }

        val (property, shardBinding) = properties.getValue(entry.contextKey)
        // Deferred fields hold a DelegateFactory that points to the cache.
        if (!shardBinding.isScoped || shardBinding.isDeferred) {
          continue
        }

        property.setJvmCacheType(shardBinding.irType, storageType)
      }
    }

    return Shard.Properties(synchronous, suspending, properties)
  }

  /**
   * A constructor's Metro factory returns its own factory type, so it can't be a cache.
   * DoubleCheck.provider always wraps it. Aliases can pass an existing cache through, and
   * deferred fields hold a DelegateFactory. Set the field type before any getter reads it.
   */
  private fun ShardBinding.directConstructorFactory(): ClassFactory.MetroFactory? {
    if (!platform.isJvm() || propertyKind != PropertyKind.FIELD) {
      return null
    }
    if (!isScoped || isDeferred) {
      return null
    }
    if (switchingId != null || !contextKey.isWrappedInProvider) {
      return null
    }

    val constructor = binding as? IrBinding.ConstructorInjected ?: return null
    return constructor.classFactory as? ClassFactory.MetroFactory
  }

  /** Only a fresh local factory can double as the binding's monitor. */
  private fun ClassFactory.MetroFactory.scopeLockType(field: ShardBinding): IrType? {
    val type = targetConstructor?.parentAsClass ?: return null
    val result = field.typeKey.type
    return when {
      result.isNullable() || result.classOrNull?.owner != type -> null
      type.isValue || type.isInner -> null
      field.typeKey.hasTypeArgs || !supportsDirectInvocation(graphClass) -> null
      field.binding.dependencies.isEmpty() -> irBuiltIns.anyType
      type.isExternalParent || factoryClass.isObject -> null
      else -> factoryClass.defaultType.makeNullable()
    }
  }

  private fun IrClass.addReference(name: Name, type: IrType): IrProperty {
    val property = addProperty {
      this.name = name
      visibility = DescriptorVisibilities.INTERNAL
    }

    return property.ensureInitialized(PropertyKind.FIELD, type, DescriptorVisibilities.PRIVATE)
  }
}

/** Creates the nested class shared by the property and multibinding shard generators. */
context(context: IrMetroContext)
internal fun IrClass.addShardClass(
  shardName: Name,
  exposed: Boolean,
  copyGraphParameters: Boolean = false,
): IrClass {
  val graphClass = this
  return context.irFactory
    .buildClass {
      name = shardName
      visibility =
        if (exposed) {
          DescriptorVisibilities.INTERNAL
        } else {
          DescriptorVisibilities.PRIVATE
        }
      modality = Modality.FINAL
    }
    .apply {
      superTypes = listOf(context.irBuiltIns.anyType)

      // Static helpers own their type parameters.
      if (copyGraphParameters) {
        typeParameters = copyTypeParametersFrom(graphClass)
      }

      createThisReceiverParameter()
      parent = graphClass
      graphClass.addChild(this)
    }
}
