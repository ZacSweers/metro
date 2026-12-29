// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.graph.WrappedType.Canonical
import dev.zacsweers.metro.compiler.graph.WrappedType.Provider
import dev.zacsweers.metro.compiler.graph.identity.TypeArgumentIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity
import dev.zacsweers.metro.compiler.graph.reporting.ExtensionTypeParameter
import dev.zacsweers.metro.compiler.graph.reporting.graphReportFileName
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrReportSink
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.getAnnotation
import dev.zacsweers.metro.compiler.ir.overriddenSymbolsSequence
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.renderSourceLocation
import dev.zacsweers.metro.compiler.ir.sourceGraphIfMetroGraph
import dev.zacsweers.metro.compiler.ir.toProjectionVariance
import dev.zacsweers.metro.compiler.ir.typeIdentity
import dev.zacsweers.metro.gradle.analysis.ExtensionAccessorMetadata
import dev.zacsweers.metro.gradle.analysis.ExtensionFactoryAccessorMetadata
import dev.zacsweers.metro.gradle.analysis.ExtensionsMetadata
import dev.zacsweers.metro.gradle.analysis.GraphOptimizationStatsMetadata
import dev.zacsweers.metro.gradle.analysis.GraphStatsMetadata
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.expressions.IrVararg
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.name.StandardClassIds

internal class GraphMetadataReporter(
  private val reports: IrReportSink,
  private val options: MetroOptions,
  private val json: Json = Json {
    prettyPrint = true
    encodeDefaults = true
    @OptIn(ExperimentalSerializationApi::class)
    prettyPrintIndent = "  "
    @OptIn(ExperimentalSerializationApi::class)
    explicitNulls = false
  },
) {

  fun write(
    node: GraphNode.Local,
    bindingGraph: IrBindingGraph,
    sealResult: IrBindingGraph.BindingGraphResult,
    codegenStats: CodegenStats?,
  ) {
    val extensionType = node.contributedGraphTypeKey
    val extensionGraph = bindingGraph.takeIf { extensionType != null }
    val bindings =
      bindingGraph
        .bindingsSnapshot()
        .asMap()
        .values
        .sortedBy { it.typeKey }
        .map { binding -> buildBindingJson(binding, node.typeKey, extensionGraph) }

    // Build roots object with accessors, lifecycle callbacks, and injectors
    val rootsJson = buildJsonObject {
      putIfNotEmpty(
        "accessors",
        buildJsonArray {
          for (accessor in node.accessors) {
            add(buildAccessorJson(accessor))
          }
          val recordedKeys = node.accessors.mapTo(mutableSetOf()) { it.contextKey }
          for (accessor in bindingGraph.inheritedAccessors()) {
            if (!recordedKeys.add(accessor.contextKey)) {
              continue
            }
            add(buildAccessorJson(accessor))
          }
        },
      )
      // Callbacks are roots even when they request no bindings.
      if (node.lifecycleCallbacks.isNotEmpty()) {
        put(
          "lifecycleCallbacks",
          buildJsonArray {
            for (callback in node.lifecycleCallbacks) {
              add(
                buildJsonObject {
                  put("phase", JsonPrimitive(callback.phase.name))
                  put("declaration", JsonPrimitive(callback.original.kotlinFqName.asString()))
                  putIfTrue("isSuspend", callback.graphFunction.isSuspend)
                  putIfNotEmpty(
                    "parameters",
                    buildJsonArray {
                      for (parameter in callback.parameters) {
                        add(
                          buildJsonObject {
                            put("name", JsonPrimitive(parameter.source.name.asString()))
                            put("request", buildDependencyJson(parameter.key))
                          },
                        )
                      }
                    },
                  )
                },
              )
            }
          },
        )
      }
      putIfNotEmpty(
        "injectors",
        buildJsonArray {
          for (injector in node.injectors) {
            add(
              buildJsonObject {
                put("key", JsonPrimitive(injector.contextKey.typeKey.identity.encoded))
                put(
                  "renderedKey",
                  JsonPrimitive(injector.contextKey.render(short = false, includeQualifier = true)),
                )
                put(
                  "name",
                  JsonPrimitive(injector.metroFunction.callableId.callableName.asString()),
                )
              },
            )
          }
        },
      )
    }

    val extensions = buildExtensions(node.graphExtensions.values.flatten())
    val graphJson = buildJsonObject {
      put("graph", JsonPrimitive(node.sourceGraph.kotlinFqName.asString()))
      put("key", JsonPrimitive(node.typeKey.identity.encoded))
      graphSourceFile(node)?.let { put("sourceFile", JsonPrimitive(it)) }
      if (extensionType != null) {
        put("graphType", JsonPrimitive(extensionType.identity.encoded))
        extensionType.classId?.let { put("extensionClassId", JsonPrimitive(it.asString())) }
        val parameters = extensionType.type.rawTypeOrNull()?.typeParameters.orEmpty()
        if (parameters.isNotEmpty()) {
          val arguments = (extensionType.identity.type as TypeIdentity.Class).arguments
          val declarations = parameters.mapIndexed { index, parameter ->
            val argument = arguments[index] as? TypeArgumentIdentity.Projection
            ExtensionTypeParameter(
              name = parameter.name.asString(),
              variance = parameter.variance.toProjectionVariance(),
              bounds = parameter.superTypes.map { it.typeIdentity() },
              argument = argument?.type as? TypeIdentity.TypeParameter,
            )
          }
          put("extensionTypeParameters", Json.encodeToJsonElement(declarations))
        }
      }

      node.parentGraph?.let {
        put("parentGraph", JsonPrimitive(it.sourceGraph.kotlinFqName.asString()))
      }
      if (node.includedGraphNodes.isNotEmpty()) {
        put(
          "includedGraphs",
          buildJsonArray {
            for ([key, includedNode] in node.includedGraphNodes) {
              add(
                buildJsonObject {
                  put("key", JsonPrimitive(key.identity.encoded))
                  put("graph", JsonPrimitive(includedNode.sourceGraph.kotlinFqName.asString()))
                },
              )
            }
          },
        )
      }
      put("scopes", buildAnnotationArray(node.scopes))
      put(
        "aggregationScopes",
        JsonArray(node.aggregationScopes.map { JsonPrimitive(it.asSingleFqName().asString()) }),
      )

      if (rootsJson.isNotEmpty()) {
        put("roots", rootsJson)
      }

      if (extensions.accessors.isNotEmpty() || extensions.factoryAccessors.isNotEmpty()) {
        put("extensions", Json.encodeToJsonElement(extensions))
      }

      // Keep the full configuration even when other metadata omits default values.
      put("config", json.encodeToJsonElement(options))
      codegenStats?.let {
        val stats = buildStats(node, bindingGraph, sealResult, it, extensions)
        put("stats", Json.encodeToJsonElement(stats))
      }
      put("bindings", JsonArray(bindings))
      bindingGraph.decisionCapture?.let { capture ->
        val explanations = capture.snapshot()
        if (explanations.isNotEmpty()) {
          put("bindingExplanations", Json.encodeToJsonElement(explanations))
        }
      }
    }

    val fileName = graphReportFileName(node.sourceGraph.kotlinFqName.asString(), "json", "graph-")
    reports.write(
      "graph-metadata/$fileName",
      json.encodeToString(JsonObject.serializer(), graphJson),
    )
  }

  private fun JsonObjectBuilder.putIfTrue(name: String, value: Boolean) {
    if (value) {
      put(name, JsonPrimitive(true))
    }
  }

  private fun JsonObjectBuilder.putIfNotEmpty(name: String, values: JsonArray) {
    if (values.isNotEmpty()) {
      put(name, values)
    }
  }

  private fun buildExtensions(extensions: List<GraphExtensionAccessor>): ExtensionsMetadata {
    val accessors = mutableListOf<ExtensionAccessorMetadata>()
    val factories = mutableListOf<ExtensionFactoryAccessorMetadata>()

    for (extension in extensions) {
      val function = extension.accessor.ir
      val property = function.correspondingPropertySymbol?.owner
      val name = (property?.name ?: function.name).asString()
      val key = extension.key.typeKey.identity.encoded
      val renderedKey = extension.key.render(short = false, includeQualifier = true)

      if (extension.isFactory) {
        factories +=
          ExtensionFactoryAccessorMetadata(
            key = key,
            name = name,
            isProperty = property != null,
            renderedKey = renderedKey,
            isSAM = extension.isFactorySAM,
          )
      } else {
        accessors +=
          ExtensionAccessorMetadata(
            key = key,
            name = name,
            isProperty = property != null,
            renderedKey = renderedKey,
          )
      }
    }

    return ExtensionsMetadata(
      accessors = accessors,
      factoryAccessors = factories,
      factoriesImplemented = factories.map { it.renderedKey },
    )
  }

  /**
   * Returns the absolute path of the file that declares the user's graph class, or null if it's in
   * another module. For an extension, that's the declared `@GraphExtension` type.
   */
  private fun graphSourceFile(node: GraphNode.Local): String? {
    val extensionClass = node.contributedGraphTypeKey?.type?.rawTypeOrNull()
    val userGraph = extensionClass ?: node.sourceGraph.sourceGraphIfMetroGraph
    return userGraph.fileOrNull?.fileEntry?.name
  }

  private fun buildAnnotationArray(annotations: Collection<IrAnnotation>): JsonArray {
    return JsonArray(annotations.map { JsonPrimitive(it.render(short = false)) })
  }

  private fun buildAccessorJson(accessor: GraphAccessor): JsonObject {
    val function = accessor.metroFunction.ir
    val property = function.correspondingPropertySymbol?.owner
    val name = property?.name ?: function.name
    return buildJsonObject {
      put("key", JsonPrimitive(accessor.contextKey.typeKey.identity.encoded))
      put(
        "renderedKey",
        JsonPrimitive(accessor.contextKey.render(short = false, includeQualifier = true)),
      )
      put("name", JsonPrimitive(name.asString()))
      putIfTrue("isProperty", property != null)
      putIfTrue("isSuspend", function.isSuspend)
      putIfTrue("isMultibinds", accessor.metroFunction.annotations.isMultibinds)
      // Keep the declaring interface for members merged into this graph.
      val owner =
        function
          .overriddenSymbolsSequence()
          .map { it.owner }
          .filterNot { it.isFakeOverride }
          .map { it.parentAsClass }
          .distinct()
          .singleOrNull()
      if (owner != null && owner != function.parentAsClass.sourceGraphIfMetroGraph) {
        put("declaringType", JsonPrimitive(owner.kotlinFqName.asString()))
      }
      putIfTrue("isDeferrable", accessor.contextKey.wrappedType.isDeferrable())
      accessor.contextKey.wrappedType.wrapperTypeName()?.let {
        put("wrapperType", JsonPrimitive(it))
      }
      accessor.declaringGraph?.let { declaringGraph ->
        put("isInherited", JsonPrimitive(true))
        put("declaringGraph", JsonPrimitive(declaringGraph))
        put("declaringType", JsonPrimitive(accessor.declaringType))
        accessor.origin?.let { location ->
          put("origin", JsonPrimitive(location))
        }
      }
    }
  }

  private fun buildStats(
    node: GraphNode.Local,
    bindingGraph: IrBindingGraph,
    sealResult: IrBindingGraph.BindingGraphResult,
    codegenStats: CodegenStats,
    extensions: ExtensionsMetadata,
  ): GraphStatsMetadata {
    val bindings = bindingGraph.bindingsSnapshot().asMap().values
    val shardedSupertypes =
      node.supertypes.count { it.rawTypeOrNull()?.origin == Origins.ContributionSupertypeChunk }
    val bindingsPruned =
      if (options.shrinkUnusedBindings) {
        bindings.size - sealResult.sortedKeys.size
      } else {
        0
      }

    return GraphStatsMetadata(
      providerFactories = node.providerFactories.values.sumOf { it.size },
      bindsCallables = node.bindsCallables.values.sumOf { it.size },
      multibindsCallables = node.multibindsCallables.size,
      optionalBindings = node.optionalKeys.values.sumOf { it.size },
      accessors = node.accessors.size,
      injectors = node.injectors.size,
      graphExtensionAccessors = extensions.accessors.size,
      graphExtensionFactories = extensions.factoryAccessors.size,
      includedGraphs = node.includedGraphNodes.size,
      bindingContainers = node.bindingContainers.size,
      dynamicBindings = node.dynamicTypeKeys.values.sumOf { it.size },
      graphPrivateKeys = node.graphPrivateKeys.size,
      publishedBindsKeys = node.publishedBindsKeys.size,
      populatedKeys = bindings.size,
      validatedKeys = sealResult.sortedKeys.size,
      reachableKeys = sealResult.reachableKeys.size,
      deferredKeys = sealResult.deferredTypes.size,
      unusedInputs = sealResult.unusedKeys.count { it.value != null },
      providerProperties = codegenStats.providerProperties,
      scopedProviderProperties = codegenStats.scopedProviderProperties,
      shards = codegenStats.shards,
      optimizations =
        GraphOptimizationStatsMetadata(
          bindingsPrunedByShrinking = bindingsPruned.coerceAtLeast(0),
          classConstructorDirectInvocations = codegenStats.classConstructorDirectInvocations,
          classConstructorNewInstanceCalls = codegenStats.classConstructorNewInstanceCalls,
          providerDirectInvocations = codegenStats.providerDirectInvocations,
          providerNewInstanceCalls = codegenStats.providerNewInstanceCalls,
          shardsGenerated = codegenStats.shards,
          shardedSupertypes = shardedSupertypes,
          shardedInitFunctions = codegenStats.shardedInitFunctions,
          providerInlines = codegenStats.providerInlines,
          providerInlineFallbacks =
            buildMap {
              if (codegenStats.providerInlineDeferredAccess != 0) {
                put("deferredAccess", codegenStats.providerInlineDeferredAccess)
              }

              if (codegenStats.providerInlineUnavailableValue != 0) {
                put("unavailableValue", codegenStats.providerInlineUnavailableValue)
              }
            },
        ),
    )
  }

  /**
   * Builds JSON for a binding. Used for both graph bindings and encapsulated assisted-inject
   * targets.
   *
   * @param binding The binding to serialize
   * @param graphTypeKey The graph's type key (for detecting the graph's own BoundInstance). Pass
   *   null when serializing assisted-inject targets (they're not in the graph).
   * @param extensionGraph Supplies the metadata for generating dependency accessors. It's null for
   *   root graphs and assisted-inject targets.
   */
  private fun buildBindingJson(
    binding: IrBinding,
    graphTypeKey: IrTypeKey?,
    extensionGraph: IrBindingGraph?,
  ): JsonObject {
    return buildJsonObject {
      put("key", JsonPrimitive(binding.typeKey.identity.encoded))
      put(
        "renderedKey",
        JsonPrimitive(binding.contextualTypeKey.render(short = false, includeQualifier = true)),
      )

      if (extensionGraph != null) {
        put("identity", Json.encodeToJsonElement(binding.typeKey.identity))
        putIfTrue("requiresSuspend", extensionGraph.isTransitivelySuspend(binding.typeKey))
        binding.typeKey.qualifier?.let { qualifier ->
          put("qualifierParameters", buildQualifierParametersJson(qualifier))
          qualifierTargets(qualifier)?.let { put("qualifierTargets", it) }
        }

        val inheritedFrom = extensionGraph.decisionCapture?.inheritedFrom?.get(binding.typeKey)
        if (inheritedFrom != null) {
          val ancestorName = inheritedFrom.sourceGraphIfMetroGraph.kotlinFqName.asString()
          put("inheritedFrom", JsonPrimitive(ancestorName))
        }
      }

      val bindingKind = binding.javaClass.simpleName ?: binding.javaClass.name
      put("bindingKind", JsonPrimitive(bindingKind))
      binding.scope?.let { put("scope", JsonPrimitive(it.render(short = false))) }
      put("isScoped", JsonPrimitive(binding.isScoped()))
      put("nameHint", JsonPrimitive(binding.nameHint))
      if (binding is IrBinding.BoundInstance) {
        put("isGraphInput", JsonPrimitive(binding.isGraphInput))
      }
      if (binding is IrBinding.GraphExtensionFactory) {
        put("extensionType", JsonPrimitive(binding.extensionTypeKey.identity.encoded))
      }
      if (binding is IrBinding.GraphDependency) {
        put(
          "graphDependency",
          buildJsonObject {
            put("ownerKey", JsonPrimitive(binding.ownerKey.identity.encoded))
            val ownerKey = binding.token?.ownerGraphKey ?: binding.ownerKey
            val owner = ownerKey.type.rawTypeOrNull()?.sourceGraphIfMetroGraph
            owner?.let { put("ownerGraph", JsonPrimitive(it.kotlinFqName.asString())) }
            putIfTrue("fromParent", binding.token != null)
          },
        )
      }

      // For the graph's own binding (BoundInstance), dependencies are empty -
      // accessors are tracked separately in the "roots" object.
      // For Assisted factories, dependencies are empty - the factory only "depends on" its target,
      // and the target's actual dependencies are shown in the assistedTarget object.
      val isOwnKey = binding.typeKey == graphTypeKey
      val isGraphBinding = binding is IrBinding.BoundInstance && isOwnKey
      val dependencies =
        when {
          isGraphBinding -> JsonArray(emptyList())
          binding is IrBinding.AssistedFactory -> JsonArray(emptyList())
          else -> buildDependenciesArray(binding.dependencies, binding)
        }
      put("dependencies", dependencies)

      // Determine if this is a synthetic/generated binding
      val isSynthetic =
        when {
          // Alias bindings without a source declaration are synthetic
          binding is IrBinding.Alias && binding.bindsCallable == null -> true
          // MetroContribution types are synthetic
          binding.contextualTypeKey
            .render(short = false, includeQualifier = true)
            .contains("MetroContribution") -> true
          // CustomWrapper bindings are synthetic
          binding is IrBinding.CustomWrapper -> true
          // MembersInjected bindings are synthetic
          binding is IrBinding.MembersInjected -> true
          else -> false
        }
      putIfTrue("isSynthetic", isSynthetic)

      binding.reportableDeclaration?.let { declaration ->
        declaration.renderSourceLocation(short = true)?.let { location ->
          put("origin", JsonPrimitive(location))
        }
        put("declaration", JsonPrimitive(declaration.name.asString()))
      }

      when (binding) {
        is Multibinding -> put("multibinding", binding.toJson())
        else -> Unit
      }
      when (binding) {
        is CustomWrapper -> put("optionalWrapper", binding.toJson())
        else -> Unit
      }
      if (binding is IrBinding.Alias) {
        put("aliasTarget", JsonPrimitive(binding.aliasedType.identity.encoded))
      }
      binding.derivationOrNull()?.let { derivation ->
        put("derivedFrom", buildDerivedFromJson(derivation))
      }
      if (binding is IrBinding.AssistedFactory) {
        put("assistedTarget", buildAssistedTargetJson(binding))
      }

      // For assisted-inject targets, add the assisted parameters
      if (binding is IrBinding.ConstructorInjected && binding.isAssisted) {
        put(
          "assistedParameters",
          buildJsonArray {
            for (param in binding.parameters.regularParameters.filter { it.isAssisted }) {
              add(
                buildJsonObject {
                  put(
                    "key",
                    JsonPrimitive(
                      param.contextualTypeKey.render(short = false, includeQualifier = true),
                    ),
                  )
                  put("name", JsonPrimitive(param.name.asString()))
                },
              )
            }
          },
        )
      }
    }
  }

  /** Names a derived binding's generic provider and its type arguments by type parameter name. */
  private fun buildDerivedFromJson(derivation: BindingDerivation): JsonObject {
    return buildJsonObject {
      put("provider", JsonPrimitive(derivation.providerName))
      put(
        "typeArguments",
        buildJsonObject {
          for ([name, type] in derivation.renderedTypeArguments(short = false)) {
            put(name, JsonPrimitive(type))
          }
        },
      )
    }
  }

  /** Builds JSON for an assisted factory's encapsulated assisted-inject target binding. */
  private fun buildAssistedTargetJson(assistedFactory: IrBinding.AssistedFactory): JsonObject {
    // Reuse the standard binding serialization, passing null for graphTypeKey
    // since assisted-inject targets are not in the main graph
    return buildBindingJson(
      assistedFactory.targetBinding,
      graphTypeKey = null,
      extensionGraph = null,
    )
  }

  /**
   * Lists the qualifier's constructor parameter names. The encoded key writes one positional
   * argument for each constructor argument slot in the same order, so index i names argument i. A
   * vararg parameter takes one slot.
   */
  private fun buildQualifierParametersJson(qualifier: IrAnnotation): JsonArray {
    val call = qualifier.ir
    val parameters = call.symbol.owner.parameters
    return JsonArray(call.arguments.indices.map { JsonPrimitive(parameters[it].name.asString()) })
  }

  /** Read the annotation's `@Target` so a generated accessor can carry the same qualifier. */
  private fun qualifierTargets(qualifier: IrAnnotation): JsonArray? {
    val type = qualifier.ir.symbol.owner.parentAsClass
    val target =
      type.getAnnotation(StandardClassIds.Annotations.Target.asSingleFqName()) ?: return null
    val targets = target.arguments[0] as? IrVararg ?: return null
    val names =
      targets.elements.filterIsInstance<IrGetEnumValue>().map { it.symbol.owner.name.asString() }
    if ("PROPERTY" in names && "FUNCTION" in names) {
      return null
    }

    return JsonArray(names.map(::JsonPrimitive))
  }

  private fun buildDependenciesArray(
    deps: List<IrContextualTypeKey>,
    binding: IrBinding? = null,
  ): JsonArray {
    // MembersInjected bindings are treated as deferrable - they inject into an
    // existing instance rather than providing the type, so their dependencies
    // don't represent construction-time dependencies.
    val isMembersInjected = binding is IrBinding.MembersInjected
    return buildJsonArray {
      for (dependency in deps) {
        add(buildDependencyJson(dependency, isMembersInjected))
      }
    }
  }

  private fun buildDependencyJson(
    dependency: IrContextualTypeKey,
    isMembersInjected: Boolean = false,
  ): JsonObject = buildJsonObject {
    put("key", JsonPrimitive(dependency.typeKey.identity.encoded))
    put(
      "renderedKey",
      JsonPrimitive(dependency.render(short = false, includeQualifier = true)),
    )
    put("hasDefault", JsonPrimitive(dependency.hasDefault))
    // Get the wrapper type name if wrapped (Provider, Lazy, etc.)
    // MembersInjected dependencies are treated as deferrable
    val wrapperType =
      dependency.wrappedType.wrapperTypeName() ?: if (isMembersInjected) "MembersInjected" else null
    if (wrapperType != null) {
      put("wrapperType", JsonPrimitive(wrapperType))
    }
  }

  /** Returns the wrapper type name (e.g., "Provider", "Lazy") or null if not wrapped. */
  private fun <T : Any> WrappedType<T>.wrapperTypeName(): String? =
    when (this) {
      is Canonical -> null
      is Provider -> "Provider"
      is WrappedType.SuspendProvider -> "SuspendProvider"
      is WrappedType.SuspendLazy -> "SuspendLazy"
      is WrappedType.Lazy -> "Lazy"
      is WrappedType.Map -> valueType.wrapperTypeName()
    }

  private fun IrBinding.Multibinding.toJson(): JsonObject {
    return buildJsonObject {
      put("type", JsonPrimitive(if (isMap) "MAP" else "SET"))
      put("allowEmpty", JsonPrimitive(allowEmpty))
      put("sources", JsonArray(sourceBindings.map { JsonPrimitive(it.identity.encoded) }))
    }
  }

  private fun IrBinding.CustomWrapper.toJson(): JsonObject {
    return buildJsonObject {
      put(
        "wrappedType",
        JsonPrimitive(wrappedContextKey.render(short = false, includeQualifier = true)),
      )
      put("allowsAbsent", JsonPrimitive(allowsAbsent))
      put("wrapperKey", JsonPrimitive(wrapperKey))
    }
  }

  /** Counts emitted code sites. Repeated runtime calls don't change these counts. */
  class CodegenStats {
    var providerProperties: Int = 0
    var scopedProviderProperties: Int = 0
    var shards: Int = 0
    var classConstructorDirectInvocations: Int = 0
    var classConstructorNewInstanceCalls: Int = 0
    var providerDirectInvocations: Int = 0
    var providerNewInstanceCalls: Int = 0
    var providerInlines: Int = 0
    // Count only known inline candidates that fall back while generating an access expression.
    var providerInlineDeferredAccess: Int = 0
    var providerInlineUnavailableValue: Int = 0
    var shardedInitFunctions: Int = 0
  }
}
