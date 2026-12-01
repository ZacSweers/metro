// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.createCompilerReport
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.graph.WrappedType.Canonical
import dev.zacsweers.metro.compiler.graph.WrappedType.Provider
import dev.zacsweers.metro.compiler.graph.reporting.graphReportFileName
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.getAnnotation
import dev.zacsweers.metro.compiler.ir.overriddenSymbolsSequence
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.renderSourceLocation
import dev.zacsweers.metro.compiler.ir.sourceGraphIfMetroGraph
import kotlin.io.path.writeText
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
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
  private val context: IrMetroContext,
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
    val reportsDir = context.reportsDir ?: return

    val bindings =
      bindingGraph
        .bindingsSnapshot()
        .asMap()
        .values
        .sortedBy { it.typeKey }
        .map { binding -> buildBindingJson(binding, node.typeKey, bindingGraph) }

    // Build roots object with accessors, lifecycle callbacks, and injectors
    val rootsJson = buildJsonObject {
      put(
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
                  put("isSuspend", JsonPrimitive(callback.graphFunction.isSuspend))
                  put(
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
      put(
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

    // Build extensions object
    val extensionsJson = buildJsonObject {
      // Extension accessors (non-factory)
      val allExtensionAccessors = node.graphExtensions.values.flatten()
      put(
        "accessors",
        buildJsonArray {
          for (ext in allExtensionAccessors.filter { !it.isFactory }) {
            val function = ext.accessor.ir
            val property = function.correspondingPropertySymbol?.owner
            val name = property?.name ?: function.name
            add(
              buildJsonObject {
                put("key", JsonPrimitive(ext.key.typeKey.identity.encoded))
                put(
                  "renderedKey",
                  JsonPrimitive(ext.key.render(short = false, includeQualifier = true)),
                )
                put("name", JsonPrimitive(name.asString()))
                put("isProperty", JsonPrimitive(property != null))
              },
            )
          }
        },
      )
      // Extension factory accessors
      put(
        "factoryAccessors",
        buildJsonArray {
          for (ext in allExtensionAccessors.filter { it.isFactory }) {
            val function = ext.accessor.ir
            val property = function.correspondingPropertySymbol?.owner
            val name = property?.name ?: function.name
            add(
              buildJsonObject {
                put("key", JsonPrimitive(ext.key.typeKey.identity.encoded))
                put(
                  "renderedKey",
                  JsonPrimitive(ext.key.render(short = false, includeQualifier = true)),
                )
                put("name", JsonPrimitive(name.asString()))
                put("isProperty", JsonPrimitive(property != null))
                put("isSAM", JsonPrimitive(ext.isFactorySAM))
              },
            )
          }
        },
      )
      // Factory interfaces implemented by this graph (from graph extension factory accessors)
      put(
        "factoriesImplemented",
        buildJsonArray {
          for (ext in allExtensionAccessors.filter { it.isFactory }) {
            add(JsonPrimitive(ext.key.render(short = false, includeQualifier = true)))
          }
        },
      )
    }

    val graphJson = buildJsonObject {
      put("graph", JsonPrimitive(node.sourceGraph.kotlinFqName.asString()))
      put("key", JsonPrimitive(node.typeKey.identity.encoded))
      graphSourceFile(node)?.let { put("sourceFile", JsonPrimitive(it)) }
      node.contributedGraphTypeKey?.let { put("graphType", JsonPrimitive(it.identity.encoded)) }
      node.parentGraph?.let {
        put("parentGraph", JsonPrimitive(it.sourceGraph.kotlinFqName.asString()))
      }
      if (node.includedGraphNodes.isNotEmpty()) {
        put(
          "includedGraphs",
          buildJsonArray {
            for ((key, includedNode) in node.includedGraphNodes) {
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
      put("roots", rootsJson)
      put("extensions", extensionsJson)
      put("config", json.encodeToJsonElement(context.options))
      codegenStats?.let { put("stats", buildStatsJson(node, bindingGraph, sealResult, it)) }
      put("bindings", JsonArray(bindings))
      bindingGraph.decisionCapture?.let { capture ->
        put("bindingExplanations", json.encodeToJsonElement(capture.snapshot()))
      }
    }

    val fileName = graphReportFileName(node.sourceGraph.kotlinFqName.asString(), "json", "graph-")
    val outputFile = reportsDir.createCompilerReport("graph-metadata/$fileName")
    outputFile.writeText(json.encodeToString(JsonObject.serializer(), graphJson))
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
      put("isProperty", JsonPrimitive(property != null))
      if (function.isSuspend) {
        put("isSuspend", JsonPrimitive(true))
      }
      if (accessor.metroFunction.annotations.isMultibinds) {
        put("isMultibinds", JsonPrimitive(true))
      }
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
      put("isDeferrable", JsonPrimitive(accessor.contextKey.wrappedType.isDeferrable()))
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

  private fun buildStatsJson(
    node: GraphNode.Local,
    bindingGraph: IrBindingGraph,
    sealResult: IrBindingGraph.BindingGraphResult,
    codegenStats: CodegenStats,
  ): JsonObject {
    val bindings = bindingGraph.bindingsSnapshot().asMap().values
    val options = context.options
    val shardedSupertypes =
      node.supertypes.count { it.rawTypeOrNull()?.origin == Origins.ContributionSupertypeChunk }
    return buildJsonObject {
      put("providerFactories", JsonPrimitive(node.providerFactories.values.sumOf { it.size }))
      put("bindsCallables", JsonPrimitive(node.bindsCallables.values.sumOf { it.size }))
      put("multibindsCallables", JsonPrimitive(node.multibindsCallables.size))
      put("optionalBindings", JsonPrimitive(node.optionalKeys.values.sumOf { it.size }))
      put("accessors", JsonPrimitive(node.accessors.size))
      put("injectors", JsonPrimitive(node.injectors.size))
      val graphExtensionAccessors = node.graphExtensions.values.flatten()
      put("graphExtensionAccessors", JsonPrimitive(graphExtensionAccessors.count { !it.isFactory }))
      put("graphExtensionFactories", JsonPrimitive(graphExtensionAccessors.count { it.isFactory }))
      put("includedGraphs", JsonPrimitive(node.includedGraphNodes.size))
      put("bindingContainers", JsonPrimitive(node.bindingContainers.size))
      put("dynamicBindings", JsonPrimitive(node.dynamicTypeKeys.values.sumOf { it.size }))
      put("graphPrivateKeys", JsonPrimitive(node.graphPrivateKeys.size))
      put("publishedBindsKeys", JsonPrimitive(node.publishedBindsKeys.size))
      put("populatedKeys", JsonPrimitive(bindings.size))
      put("validatedKeys", JsonPrimitive(sealResult.sortedKeys.size))
      put("reachableKeys", JsonPrimitive(sealResult.reachableKeys.size))
      put("deferredKeys", JsonPrimitive(sealResult.deferredTypes.size))
      put("unusedInputs", JsonPrimitive(sealResult.unusedKeys.count { it.value != null }))
      put("providerProperties", JsonPrimitive(codegenStats.providerProperties))
      put("scopedProviderProperties", JsonPrimitive(codegenStats.scopedProviderProperties))
      put("shards", JsonPrimitive(codegenStats.shards))
      put(
        "optimizations",
        buildJsonObject {
          val bindingsPruned =
            if (options.shrinkUnusedBindings) {
              bindings.size - sealResult.sortedKeys.size
            } else {
              0
            }
          put("bindingsPrunedByShrinking", JsonPrimitive(bindingsPruned.coerceAtLeast(0)))
          put(
            "classConstructorDirectInvocations",
            JsonPrimitive(codegenStats.classConstructorDirectInvocations),
          )
          put(
            "classConstructorNewInstanceCalls",
            JsonPrimitive(codegenStats.classConstructorNewInstanceCalls),
          )
          put("providerDirectInvocations", JsonPrimitive(codegenStats.providerDirectInvocations))
          put("providerNewInstanceCalls", JsonPrimitive(codegenStats.providerNewInstanceCalls))
          put("shardsGenerated", JsonPrimitive(codegenStats.shards))
          put("shardedSupertypes", JsonPrimitive(shardedSupertypes))
          put("shardedInitFunctions", JsonPrimitive(codegenStats.shardedInitFunctions))
          put("providerInlines", JsonPrimitive(codegenStats.providerInlines))
          put(
            "providerInlineFallbacks",
            buildJsonObject {
              put("deferredAccess", JsonPrimitive(codegenStats.providerInlineDeferredAccess))
              put("unavailableValue", JsonPrimitive(codegenStats.providerInlineUnavailableValue))
            },
          )
        },
      )
    }
  }

  /**
   * Builds JSON for a binding. Used for both graph bindings and encapsulated assisted-inject
   * targets.
   *
   * @param binding The binding to serialize
   * @param graphTypeKey The graph's type key (for detecting the graph's own BoundInstance). Pass
   *   null when serializing assisted-inject targets (they're not in the graph).
   * @param bindingGraph The graph that holds [binding]. Pass null for assisted-inject targets. It
   *   adds the fields that only graph bindings report.
   */
  private fun buildBindingJson(
    binding: IrBinding,
    graphTypeKey: IrTypeKey?,
    bindingGraph: IrBindingGraph?,
  ): JsonObject {
    return buildJsonObject {
      put("key", JsonPrimitive(binding.typeKey.identity.encoded))
      put(
        "renderedKey",
        JsonPrimitive(binding.contextualTypeKey.render(short = false, includeQualifier = true)),
      )
      if (bindingGraph != null) {
        if (bindingGraph.isTransitivelySuspend(binding.typeKey)) {
          put("requiresSuspend", JsonPrimitive(true))
        }
        binding.typeKey.qualifier?.let { qualifier ->
          put("qualifierParameters", buildQualifierParametersJson(qualifier))
          qualifierTargets(qualifier)?.let { put("qualifierTargets", it) }
        }

        val inheritedFrom = bindingGraph.inheritedFrom(binding.typeKey)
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
            put("fromParent", JsonPrimitive(binding.token != null))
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
      put("isSynthetic", JsonPrimitive(isSynthetic))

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
          for ((name, type) in derivation.renderedTypeArguments(short = false)) {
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
    return buildBindingJson(assistedFactory.targetBinding, graphTypeKey = null, bindingGraph = null)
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
