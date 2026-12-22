// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import androidx.collection.MutableScatterMap
import dev.zacsweers.metro.compiler.BitFieldBuilder
import dev.zacsweers.metro.compiler.CompanionMode
import dev.zacsweers.metro.compiler.METADATA_VERSION
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.PLUGIN_ID
import dev.zacsweers.metro.compiler.ir.graph.GraphNode
import dev.zacsweers.metro.compiler.ir.graph.IrBinding
import dev.zacsweers.metro.compiler.ir.graph.IrBindingGraph
import dev.zacsweers.metro.compiler.proto.AssistedFactoryImplProto
import dev.zacsweers.metro.compiler.proto.CompanionMode as CompanionModeProto
import dev.zacsweers.metro.compiler.proto.DependencyGraphProto
import dev.zacsweers.metro.compiler.proto.InjectedClassProto
import dev.zacsweers.metro.compiler.proto.MetroMetadata
import dev.zacsweers.metro.compiler.proto.ProviderFactoryProto
import dev.zacsweers.metro.compiler.proto.SignatureCarrier
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.parentClassOrNull
import org.jetbrains.kotlin.name.ClassId

/** Factory function that ensures [METADATA_VERSION] is always set correctly. */
internal fun createMetroMetadata(
  dependency_graph: DependencyGraphProto? = null,
  injected_class: InjectedClassProto? = null,
  assisted_factory_impl: AssistedFactoryImplProto? = null,
) =
  MetroMetadata(
    version = METADATA_VERSION,
    dependency_graph = dependency_graph,
    injected_class = injected_class,
    assisted_factory_impl = assisted_factory_impl,
  )

/** Records the producer's mode in binary metadata. */
internal fun CompanionMode.toProto(): CompanionModeProto =
  when (this) {
    CompanionMode.COMPANION_OBJECT -> CompanionModeProto.COMPANION_OBJECT
    CompanionMode.COMPANION_BLOCK -> CompanionModeProto.COMPANION_BLOCK
    CompanionMode.COMPATIBILITY -> CompanionModeProto.COMPATIBILITY
    CompanionMode.NONE -> CompanionModeProto.NONE
  }

/** Reads the producer's mode, which can differ from the consumer's compiler options. */
internal fun CompanionModeProto.toCompanionMode(): CompanionMode =
  when (this) {
    CompanionModeProto.COMPANION_OBJECT -> CompanionMode.COMPANION_OBJECT
    CompanionModeProto.COMPANION_BLOCK -> CompanionMode.COMPANION_BLOCK
    CompanionModeProto.COMPATIBILITY -> CompanionMode.COMPATIBILITY
    CompanionModeProto.NONE -> CompanionMode.NONE
  }

/** Owns the metadata for one module fragment. Local writes replace earlier misses. */
internal class IrMetroMetadata(private val context: IrMetroContext) {
  private val classes = MutableScatterMap<IrClass, MetroMetadata?>()

  operator fun get(declaration: IrClass): MetroMetadata? {
    if (declaration in classes) {
      return classes[declaration]
    }

    val metadata = read(declaration)
    classes[declaration] = metadata
    return metadata
  }

  operator fun set(declaration: IrClass, metadata: MetroMetadata) {
    context.metadataDeclarationRegistrarCompat.addCustomMetadataExtension(
      declaration,
      PLUGIN_ID,
      metadata.encode(),
    )
    classes[declaration] = metadata
  }

  private fun read(declaration: IrClass): MetroMetadata? {
    val bytes =
      context.metadataDeclarationRegistrarCompat.getCustomMetadataExtension(declaration, PLUGIN_ID)
        ?: return null
    val metadata =
      try {
        MetroMetadata.ADAPTER.decode(bytes)
      } catch (e: Exception) {
        context.reportCompat(
          declaration,
          context.metroDiagnostics.METRO_ERROR,
          "Failed to decode Metro metadata for '${declaration.classIdOrFail}'. " +
            "The metadata format may be incompatible with this Metro version. " +
            "Please recompile the upstream module with a compatible Metro version. " +
            "Error: ${e.message}",
        )
        return null
      }

    if (metadata.version != METADATA_VERSION) {
      context.reportCompat(
        declaration,
        context.metroDiagnostics.METRO_ERROR,
        "Metro metadata version mismatch for '${declaration.classIdOrFail}'. " +
          "Metadata was generated with version ${metadata.version}, " +
          "but the current compiler expects version $METADATA_VERSION. " +
          "Please recompile the upstream module with a compatible Metro version.",
      )
      return null
    }

    return metadata
  }
}

context(context: IrMetroContext)
internal var IrClass.metroMetadata: MetroMetadata?
  get() = context.classMetadata[this]
  set(value) {
    if (value != null) {
      context.classMetadata[this] = value
    }
  }

context(context: IrMetroContext)
internal fun GraphNode.graphMetadata(
  bindingGraph: IrBindingGraph,
  declarations: MetroDeclarations,
): MetroMetadata {
  val multibindingAccessors = BitFieldBuilder()
  val accessorNames =
    accessors
      .sortedBy { it.metroFunction.ir.name.asString() }
      .onEachIndexed { index, (contextKey, _, _) ->
        val isMultibindingAccessor =
          bindingGraph.requireBinding(contextKey) is IrBinding.Multibinding
        if (isMultibindingAccessor) {
          multibindingAccessors.set(index)
        }
      }
      .map { it.metroFunction.ir.name.asString() }

  return declarations
    .findBindingContainer(sourceGraph)
    .graphMetadata(
      accessorNames = accessorNames,
      multibindingAccessorIndices = multibindingAccessors.build().toIntList(),
    )
}

/**
 * Downstream compilers discover accessors from the class and only need the graph's own factories.
 */
context(context: IrMetroContext)
internal fun BindingContainer?.graphMetadata(
  accessorNames: Collection<String> = emptyList(),
  multibindingAccessorIndices: List<Int> = emptyList(),
): MetroMetadata {
  // Consumers resolve factories from included binding containers independently.
  val graphProto =
    createGraphProto(
      isGraph = true,
      providerFactories = this?.providerFactories?.values.orEmpty().toSet(),
      generateClassesInIr = context.options.generateClassesInIr,
      companionMode = context.options.companionMode,
      accessorNames = accessorNames,
      multibindingAccessorIndices = multibindingAccessorIndices,
    )
  return createMetroMetadata(dependency_graph = graphProto)
}

internal fun BindingContainer.toProto(
  generateClassesInIr: Boolean,
  companionMode: CompanionMode,
): DependencyGraphProto {
  return createGraphProto(
    isGraph = false,
    providerFactories = providerFactories.values,
    generateClassesInIr = generateClassesInIr,
    companionMode = companionMode,
    includedBindingContainers = includes.map { it.asString() },
  )
}

// TODO metadata for graphs and containers are a bit conflated, would be nice to better separate
//  these
private fun createGraphProto(
  isGraph: Boolean,
  providerFactories: Collection<ProviderFactory> = emptyList(),
  generateClassesInIr: Boolean,
  companionMode: CompanionMode,
  accessorNames: Collection<String> = emptyList(),
  multibindingAccessorIndices: List<Int> = emptyList(),
  includedBindingContainers: Collection<String> = emptyList(),
): DependencyGraphProto {
  return DependencyGraphProto(
    is_graph = isGraph,
    provider_factories =
      providerFactories
        .map { factory ->
          val factoryClass = factory.factoryClass
          val isInvisible =
            !generateClassesInIr &&
              (factoryClass.parentClassOrNull?.hasAnnotation(MetroIds.ClassIds.irOnlyFactories) ==
                true || !factoryClass.hasAnnotation(MetroIds.ClassIds.CallableMetadata))
          ProviderFactoryProto(
            class_id = factoryClass.classIdOrFail.protoString,
            invisible = isInvisible,
            is_object = factoryClass.isObject,
            callable_name = factory.callableId.callableName.asString(),
            property_name =
              if (factory.isPropertyAccessor) factory.callableId.callableName.asString() else "",
            new_instance_name = factory.newInstanceName.asString(),
            inlined = factory.inlinedValue?.toProto(),
            signature_carrier =
              when (factory) {
                is ProviderFactory.Metro -> factory.signatureCarrier
                is ProviderFactory.Dagger -> SignatureCarrier.MIRROR_FUNCTION
              },
            is_companion_block_member =
              when (factory) {
                is ProviderFactory.Metro -> factory.isCompanionBlockMember
                is ProviderFactory.Dagger -> false
              },
          )
        }
        .sortedBy { it.class_id },
    accessor_callable_names = accessorNames.sorted(),
    multibinding_accessor_indices = multibindingAccessorIndices,
    included_binding_containers = includedBindingContainers.sorted(),
    companion_mode = companionMode.toProto(),
  )
}

private val ClassId.protoString: String
  get() = asString()
