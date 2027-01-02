// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.analysis

import dev.zacsweers.metro.compiler.graph.explanation.BindingExplanation
import dev.zacsweers.metro.graph.ExperimentalMetroGraphApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** Aggregated graph metadata for a project. */
@Serializable
@ExperimentalMetroGraphApi
public data class AggregatedGraphMetadata(
  val projectPath: String,
  val graphCount: Int,
  val graphs: List<GraphMetadata>,
)

/**
 * Metadata for a single dependency graph.
 *
 * Fields named `key` or ending in `Key` hold encoded type keys. Bindings and requests are matched
 * by these. Display text lives in `renderedKey` fields.
 */
@Serializable
@ExperimentalMetroGraphApi
public data class GraphMetadata(
  val graph: String,
  /** The graph's own type key. Matches the key of its instance binding. */
  val key: String,
  val scopes: List<String>,
  val aggregationScopes: List<String>,
  /** Root entry points into the graph (accessors and injectors). */
  val roots: RootsMetadata? = null,
  /** Graph extension information. */
  val extensions: ExtensionsMetadata? = null,
  /** Compiler options used for this graph's generated implementation. */
  val config: JsonObject? = null,
  /** Compiler-collected counters for this graph. */
  val stats: GraphStatsMetadata? = null,
  val bindings: List<BindingMetadata>,
  /** Decisions observed while the compiler assembled and resolved this graph. */
  val bindingExplanations: List<BindingExplanation> = emptyList(),
  /** Type key of the original extension type when [graph] names its generated implementation. */
  val graphType: String? = null,
  /** Parent report's graph name for a graph extension. */
  val parentGraph: String? = null,
  /** Graph dependency instances supplied through Includes. */
  val includedGraphs: List<IncludedGraphMetadata> = emptyList(),
  /**
   * Absolute path of the source file that declares the user's graph class. For an extension, it's
   * the file of the `@GraphExtension` type. It's null when the class comes from another module.
   */
  val sourceFile: String? = null,
  /** ClassId of the declared extension, like `com/example/AppGraph.ChildGraph`. */
  val extensionClassId: String? = null,
  /** Type parameter declarations and their arguments in the parent graph. */
  val extensionTypeParameters: JsonArray? = null,
)

/** A graph instance supplied through Includes. */
@Serializable
@ExperimentalMetroGraphApi
public data class IncludedGraphMetadata(
  /** Type key of the supplied instance. It can carry a qualifier. */
  val key: String,
  /** Name of the included graph's report. */
  val graph: String,
)

/** Compiler-collected counters for a graph. */
@Serializable
@ExperimentalMetroGraphApi
public data class GraphStatsMetadata(
  val providerFactories: Int = 0,
  val bindsCallables: Int = 0,
  val multibindsCallables: Int = 0,
  val optionalBindings: Int = 0,
  val accessors: Int = 0,
  val injectors: Int = 0,
  val graphExtensionAccessors: Int = 0,
  val graphExtensionFactories: Int = 0,
  val includedGraphs: Int = 0,
  val bindingContainers: Int = 0,
  val dynamicBindings: Int = 0,
  val graphPrivateKeys: Int = 0,
  val publishedBindsKeys: Int = 0,
  val populatedKeys: Int = 0,
  val validatedKeys: Int = 0,
  val reachableKeys: Int = 0,
  val deferredKeys: Int = 0,
  val unusedInputs: Int = 0,
  val providerProperties: Int = 0,
  val scopedProviderProperties: Int = 0,
  val shards: Int = 0,
  val optimizations: GraphOptimizationStatsMetadata = GraphOptimizationStatsMetadata(),
)

/** Compiler-collected counters for graph/codegen optimizations. */
@Serializable
@ExperimentalMetroGraphApi
public data class GraphOptimizationStatsMetadata(
  val bindingsPrunedByShrinking: Int = 0,
  val classConstructorDirectInvocations: Int = 0,
  val classConstructorNewInstanceCalls: Int = 0,
  val providerDirectInvocations: Int = 0,
  val providerNewInstanceCalls: Int = 0,
  val shardsGenerated: Int = 0,
  val shardedSupertypes: Int = 0,
  val shardedInitFunctions: Int = 0,
  val providerInlines: Int = 0,
  /** Known inline candidates that fell back, counted by reason at emitted access sites. */
  val providerInlineFallbacks: Map<String, Int> = emptyMap(),
)

/** Root entry points into the graph. */
@Serializable
@ExperimentalMetroGraphApi
public data class RootsMetadata(
  /** Declared accessors and inherited multibinding root requests. */
  val accessors: List<AccessorMetadata> = emptyList(),
  /** Injector functions that inject dependencies into targets. */
  val injectors: List<InjectorMetadata> = emptyList(),
  /** `@OnGraphInit` and `@OnGraphClose` callbacks and the bindings their parameters request. */
  val lifecycleCallbacks: List<LifecycleCallbackMetadata> = emptyList(),
  /** Assisted factory members and the bindings their targets request. */
  val implicitAssistedFactories: List<ImplicitAssistedFactoryMetadata> = emptyList(),
)

/** A graph member that creates an assisted class with dependencies from the graph. */
@Serializable
@ExperimentalMetroGraphApi
public data class ImplicitAssistedFactoryMetadata(
  val name: String,
  val target: String,
  val renderedTarget: String = target,
  val isProperty: Boolean = false,
  val dependencies: List<DependencyMetadata> = emptyList(),
)

/** A lifecycle entry point and its requests in declaration order. */
@Serializable
@ExperimentalMetroGraphApi
public data class LifecycleCallbackMetadata(
  val phase: LifecyclePhase,
  val declaration: String,
  val isSuspend: Boolean = false,
  val parameters: List<LifecycleParameterMetadata> = emptyList(),
)

/** The stage at which Metro invokes a callback. */
@Serializable
@ExperimentalMetroGraphApi
public enum class LifecyclePhase {
  INIT,
  CLOSE,
}

/** Associates a recorded request with its source parameter. */
@Serializable
@ExperimentalMetroGraphApi
public data class LifecycleParameterMetadata(val name: String, val request: DependencyMetadata)

/** Metadata for an accessor property or function. */
@Serializable
@ExperimentalMetroGraphApi
public data class AccessorMetadata(
  /** Type key of the requested binding, without wrappers or defaults. */
  val key: String,
  val isDeferrable: Boolean = false,
  /** Wrapper type of a deferrable request, such as "Provider" or "Lazy". */
  val wrapperType: String? = null,
  /** Source property or function name. */
  val name: String? = null,
  val isProperty: Boolean = false,
  /** Whether this is an inherited multibinding request resolved in this graph. */
  val isInherited: Boolean = false,
  /** Report identity of the ancestor graph that supplied this request. */
  val declaringGraph: String? = null,
  /** Type that declares the source property or function. */
  val declaringType: String? = null,
  val origin: String? = null,
  /** The compiler's rendering of the full request, for display. Defaults to [key]. */
  val renderedKey: String = key,
  val isSuspend: Boolean = false,
  /** Whether the accessor explicitly declares a `@Multibinds` collection. */
  val isMultibinds: Boolean = false,
)

/** Metadata for an injector function. */
@Serializable
@ExperimentalMetroGraphApi
public data class InjectorMetadata(
  /** Type key of the members-injector binding this injector requests. */
  val key: String,
  val name: String? = null,
  /** The compiler's rendering of [key], for display. Defaults to [key]. */
  val renderedKey: String = key,
)

/** Graph extension information. */
@Serializable
@ExperimentalMetroGraphApi
public data class ExtensionsMetadata(
  /** Extension accessors (non-factory). */
  val accessors: List<ExtensionAccessorMetadata> = emptyList(),
  /** Extension factory accessors. */
  val factoryAccessors: List<ExtensionFactoryAccessorMetadata> = emptyList(),
  /** Factory interfaces implemented by this graph. */
  val factoriesImplemented: List<String> = emptyList(),
)

/** Metadata for an extension accessor. */
@Serializable
@ExperimentalMetroGraphApi
public data class ExtensionAccessorMetadata(
  val key: String,
  val name: String? = null,
  val isProperty: Boolean = false,
  /** The compiler's rendering of [key], for display. Defaults to [key]. */
  val renderedKey: String = key,
)

/** Metadata for an extension factory accessor. */
@Serializable
@ExperimentalMetroGraphApi
public data class ExtensionFactoryAccessorMetadata(
  val key: String,
  val isSAM: Boolean = false,
  val name: String? = null,
  val isProperty: Boolean = false,
  /** The compiler's rendering of [key], for display. Defaults to [key]. */
  val renderedKey: String = key,
)

/** Metadata for a single binding within a graph. */
@Serializable
@ExperimentalMetroGraphApi
public data class BindingMetadata(
  val key: String,
  val bindingKind: String,
  val scope: String? = null,
  val isScoped: Boolean,
  val nameHint: String,
  val dependencies: List<DependencyMetadata>,
  val origin: String? = null,
  val declaration: String? = null,
  val multibinding: MultibindingMetadata? = null,
  val optionalWrapper: OptionalWrapperMetadata? = null,
  val aliasTarget: String? = null,
  /** True if this is a generated/synthetic binding (e.g., alias, contribution). */
  val isSynthetic: Boolean = false,
  /**
   * For Assisted factory bindings, contains metadata about the encapsulated target binding.
   * Assisted-inject targets are not in the main graph; their info is exposed here.
   */
  val assistedTarget: AssistedTargetMetadata? = null,
  /** Whether this instance was supplied to the graph's creator. */
  val isGraphInput: Boolean? = null,
  /** Type key of the graph created by a graph extension factory. */
  val extensionType: String? = null,
  val graphDependency: GraphDependencyMetadata? = null,
  /** The compiler's rendering of [key], for display. Defaults to [key]. */
  val renderedKey: String = key,
  /** The generic provider this binding was derived from. It's null for other bindings. */
  val derivedFrom: DerivedFromMetadata? = null,
  /**
   * Fully qualified name of the ancestor supplying a copied binding or an empty multibinding. It
   * uses the same form as [GraphDependencyMetadata.ownerGraph]. It's null for other bindings,
   * including scoped parent bindings reached through [graphDependency].
   */
  val inheritedFrom: String? = null,
  /**
   * Qualifier constructor parameters in the same order as the arguments in [identity]. Only
   * extension reports include them. A qualifier with no parameters has an empty list.
   */
  val qualifierParameters: List<String>? = null,
  /** Qualifier targets when they restrict the choice of a property or function accessor. */
  val qualifierTargets: Set<AnnotationTarget>? = null,
  /** Whether the extension needs a suspend accessor to resolve the unwrapped value. */
  val requiresSuspend: Boolean = false,
  /** The compiler's structured type and qualifier for a binding in a graph extension. */
  val identity: JsonObject? = null,
)

/**
 * The generic `@Provides` or `@Binds` function a derived binding came from. [typeArguments] maps
 * each of the function's type parameter names to its inferred type, in declaration order.
 */
@Serializable
@ExperimentalMetroGraphApi
public data class DerivedFromMetadata(
  /** The function's fully qualified name. */
  val provider: String,
  val typeArguments: Map<String, String>,
)

/** Source of a binding exposed by an included graph or inherited from a parent graph. */
@Serializable
@ExperimentalMetroGraphApi
public data class GraphDependencyMetadata(
  val ownerKey: String,
  val ownerGraph: String? = null,
  val fromParent: Boolean = false,
)

/**
 * Metadata for an assisted-inject target binding encapsulated within an Assisted factory. Since
 * assisted-inject targets are not in the main binding graph, their information is exposed through
 * this nested structure on the factory binding.
 *
 * This has the same structure as [BindingMetadata] plus [assistedParameters].
 */
@Serializable
@ExperimentalMetroGraphApi
public data class AssistedTargetMetadata(
  val key: String,
  val bindingKind: String,
  val scope: String? = null,
  val isScoped: Boolean = false,
  val nameHint: String,
  /** The target's actual dependencies (not Provider-wrapped). */
  val dependencies: List<DependencyMetadata>,
  val origin: String? = null,
  val declaration: String? = null,
  val multibinding: MultibindingMetadata? = null,
  val optionalWrapper: OptionalWrapperMetadata? = null,
  val isSynthetic: Boolean = false,
  /** Parameters injected at call time (not from the graph). */
  val assistedParameters: List<AssistedParameterMetadata> = emptyList(),
  /** The compiler's rendering of [key], for display. Defaults to [key]. */
  val renderedKey: String = key,
)

/** Metadata for an assisted parameter (injected at call time). */
@Serializable
@ExperimentalMetroGraphApi
public data class AssistedParameterMetadata(val key: String, val name: String)

/** Metadata for a dependency reference. */
@Serializable
@ExperimentalMetroGraphApi
public data class DependencyMetadata(
  /** Type key of the requested binding, without wrappers or defaults. */
  val key: String,
  val hasDefault: Boolean,
  /** Wrapper type if wrapped (e.g., "Provider", "Lazy"). Null if not wrapped. */
  val wrapperType: String? = null,
  /** The compiler's rendering of the full request, for display. Defaults to [key]. */
  val renderedKey: String = key,
) {
  /** True if wrapped in Provider/Lazy (breaks cycles). */
  val isDeferrable: Boolean
    get() = wrapperType != null
}

/** Metadata for multibinding configuration. */
@Serializable
@ExperimentalMetroGraphApi
public data class MultibindingMetadata(
  val type: String, // "MAP" or "SET"
  val allowEmpty: Boolean,
  val sources: List<String>,
)

/** Metadata for optional wrapper bindings. */
@Serializable
@ExperimentalMetroGraphApi
public data class OptionalWrapperMetadata(
  val wrappedType: String,
  val allowsAbsent: Boolean,
  val wrapperKey: String,
)
