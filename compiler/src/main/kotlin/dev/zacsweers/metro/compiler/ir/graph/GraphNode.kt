// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.BitField
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.graph.explanation.BindingExplanationCandidate
import dev.zacsweers.metro.compiler.ir.BindsCallable
import dev.zacsweers.metro.compiler.ir.BindsOptionalOfCallable
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrBindingContainerCallable
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MetroSimpleFunction
import dev.zacsweers.metro.compiler.ir.MultibindsCallable
import dev.zacsweers.metro.compiler.ir.ProviderFactory
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.metroGraphOrNull
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.sourceGraphIfMetroGraph
import dev.zacsweers.metro.compiler.mapNotNullToSet
import dev.zacsweers.metro.compiler.mapToSet
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.irAttribute
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.name.ClassId

/** Represents a dependency graph's structure and relationships. */
internal sealed class GraphNode {
  abstract val sourceGraph: IrClass
  abstract val supertypes: List<IrType>
  abstract val includedGraphNodes: Map<IrTypeKey, GraphNode>
  abstract val scopes: Set<IrAnnotation>
  abstract val aggregationScopes: Set<ClassId>
  abstract val providerFactories: Map<IrTypeKey, List<ProviderFactory>>
  /**
   * Types accessible via this graph (includes inherited). Dagger calls these "provision methods".
   */
  abstract val accessors: List<GraphAccessor>
  abstract val bindsCallables: Map<IrTypeKey, List<BindsCallable>>
  abstract val multibindsCallables: Set<MultibindsCallable>
  abstract val optionalKeys: Map<IrTypeKey, Set<BindsOptionalOfCallable>>
  abstract val parentGraph: GraphNode?
  abstract val typeKey: IrTypeKey
  abstract val graphPrivateKeys: Set<IrTypeKey>

  /**
   * Non-private `@Binds` result type keys whose source is `@GraphPrivate`. These are "published" to
   * child graphs as parent-resolved dependencies, since the child can't inherit and re-resolve the
   * `@Binds` (the private original binding wouldn't be available).
   */
  abstract val publishedBindsKeys: Set<IrTypeKey>

  /**
   * Set of all type keys directly provided by this node's own declarations (not inherited). Used to
   * determine whether an inherited binding should be skipped because the child already has its own
   * binding for the same key. Includes keys from `@Provides` (provider factories) and `@Binds`
   * (binds callables).
   */
  open val directlyProvidedKeys: Set<IrTypeKey> by irLazy {
    buildSet {
      addAll(providerFactories.keys)
      addAll(bindsCallables.keys)
    }
  }

  val publicAccessors: Set<IrTypeKey> by irLazy { accessors.mapToSet { it.contextKey.typeKey } }

  val contextKey: IrContextualTypeKey by irLazy { IrContextualTypeKey(typeKey) }

  // For quick lookups. Keep this lazy: some graph nodes have very large transitive supertype
  // fan-out and most nodes never need to materialize this set.
  val supertypeClassIds: Set<ClassId> by irLazy {
    supertypes.mapNotNullToSet { it.classOrNull?.owner?.classId }
  }

  val metroGraph: IrClass? by irLazy { sourceGraph.metroGraphOrNull }

  val metroGraphOrFail: IrClass by irLazy {
    metroGraph ?: reportCompilerBug("No generated MetroGraph found: ${sourceGraph.kotlinFqName}")
  }

  /** [IrTypeKey] of the contributed graph extension, if any. */
  val contributedGraphTypeKey: IrTypeKey? by irLazy {
    if (sourceGraph.origin == Origins.GeneratedGraphExtension) {
      IrTypeKey(sourceGraph.superTypes.first())
    } else {
      null
    }
  }

  /** [contributedGraphTypeKey] if not null, otherwise [GraphNode.typeKey]. */
  val originalTypeKey: IrTypeKey by irLazy { contributedGraphTypeKey ?: typeKey }

  val reportableSourceGraphDeclaration: IrElement by irLazy {
    if (metroGraph?.origin == Origins.GeneratedDynamicGraph) {
      val source = metroGraph?.generatedDynamicGraphData?.sourceExpression
      if (source != null) {
        return@irLazy source
      }
    }
    return@irLazy generateSequence(sourceGraph) { it.graphParentOrOuterClass }
      .firstOrNull {
        // Skip impl graphs
        it.sourceGraphIfMetroGraph == it && it.fileOrNull != null
      }
      ?: reportCompilerBug(
        "Could not find a reportable source graph declaration for ${sourceGraph.kotlinFqName}",
      )
  }

  val allIncludedNodes: Set<GraphNode> by irLazy {
    buildMap(::recurseIncludedNodes).values.toSet()
  }

  val allParentGraphs: Map<IrTypeKey, GraphNode> by irLazy { buildMap(::recurseParents) }

  private fun recurseIncludedNodes(builder: MutableMap<IrTypeKey, GraphNode>) {
    for ([key, includedNode] in includedGraphNodes) {
      if (key !in builder) {
        builder[key] = includedNode
        includedNode.recurseIncludedNodes(builder)
      }
    }
    // Propagate included nodes from parent graph
    parentGraph?.let { parent ->
      for (includedFromParent in parent.allIncludedNodes) {
        builder[includedFromParent.typeKey] = includedFromParent
      }
    }
  }

  private fun recurseParents(builder: MutableMap<IrTypeKey, GraphNode>) {
    parentGraph?.let { parent ->
      builder[parent.typeKey] = parent
      parent.recurseParents(builder)
    }
  }

  final override fun toString(): String = typeKey.render(short = true)

  /** A graph node for a precompiled/external dependency graph. */
  data class External(
    override val sourceGraph: IrClass,
    override val supertypes: List<IrType>,
    override val includedGraphNodes: Map<IrTypeKey, GraphNode>,
    override val scopes: Set<IrAnnotation>,
    override val aggregationScopes: Set<ClassId>,
    override val providerFactories: Map<IrTypeKey, List<ProviderFactory>>,
    override val accessors: List<GraphAccessor>,
    override val bindsCallables: Map<IrTypeKey, List<BindsCallable>>,
    override val multibindsCallables: Set<MultibindsCallable>,
    override val optionalKeys: Map<IrTypeKey, Set<BindsOptionalOfCallable>>,
    override val parentGraph: GraphNode?,
    override val typeKey: IrTypeKey = IrTypeKey(sourceGraph.typeWith()),
    override val graphPrivateKeys: Set<IrTypeKey> = emptySet(),
    override val publishedBindsKeys: Set<IrTypeKey> = emptySet(),
  ) : GraphNode()

  /** A graph node for a graph being compiled in the current compilation unit. */
  data class Local(
    override val sourceGraph: IrClass,
    override val supertypes: List<IrType>,
    override val includedGraphNodes: Map<IrTypeKey, GraphNode>,
    val graphExtensions: Map<IrTypeKey, List<GraphExtensionAccessor>>,
    /** Init and close callbacks in declaration order. */
    val lifecycleCallbacks: List<LifecycleCallback>,
    /** The `close()` that Metro implements. Null when the graph isn't closeable. */
    val lifecycleClose: IrSimpleFunction?,
    override val scopes: Set<IrAnnotation>,
    override val aggregationScopes: Set<ClassId>,
    override val providerFactories: Map<IrTypeKey, List<ProviderFactory>>,
    override val accessors: List<GraphAccessor>,
    override val bindsCallables: Map<IrTypeKey, List<BindsCallable>>,
    override val multibindsCallables: Set<MultibindsCallable>,
    override val optionalKeys: Map<IrTypeKey, Set<BindsOptionalOfCallable>>,
    /** Binding containers that need a managed instance. */
    val bindingContainers: Set<IrClass>,
    val annotationDeclaredBindingContainers: Map<IrTypeKey, IrElement>,
    /**
     * Set of all dynamic callables for each type key (allows tracking multiple dynamic bindings).
     */
    val dynamicTypeKeys: Map<IrTypeKey, Set<IrBindingContainerCallable>>,
    /** Fake overrides of binds functions that need stubbing. */
    val bindsFunctions: List<MetroSimpleFunction>,
    /** TypeKey key is the injected type wrapped in MembersInjector. */
    val injectors: List<InjectorFunction>,
    /** Abstract members that create an `@AssistedInject` class from their parameters. */
    val implicitAssistedFactories: List<ImplicitAssistedFactoryMember> = emptyList(),
    val creator: Creator?,
    /**
     * For synthetic graph extensions, this references the function that creates the extension. It's
     * either the original factory interface's SAM method or a parent graph function with parameters
     * that returns the extension directly. Its parameters are used for reporting unused inputs.
     */
    val originalCreator: Creator.Factory? = null,
    override val parentGraph: GraphNode?,
    override val typeKey: IrTypeKey = IrTypeKey(sourceGraph.typeWith()),
    override val graphPrivateKeys: Set<IrTypeKey> = emptySet(),
    override val publishedBindsKeys: Set<IrTypeKey> = emptySet(),
    /** Actual contribution removals retained for this graph's optional report. */
    val contributionDecisions: List<BindingExplanationCandidate> = emptyList(),
  ) : GraphNode() {
    val hasExtensions = graphExtensions.isNotEmpty()

    override val directlyProvidedKeys: Set<IrTypeKey> by irLazy {
      buildSet {
        addAll(providerFactories.keys)
        addAll(bindsCallables.keys)
        creator?.parameters?.regularParameters?.forEach { param ->
          if (param.isBindsInstance) {
            add(param.typeKey)
          }
        }
      }
    }
  }

  sealed class Creator {
    abstract val type: IrClass
    abstract val function: IrFunction
    abstract val parameters: Parameters
    abstract val bindingContainersParameterIndices: BitField

    val parametersByTypeKey by irLazy { parameters.regularParameters.associateBy { it.typeKey } }

    val typeKey by irLazy { IrTypeKey(type.typeWith()) }

    data class Constructor(
      override val type: IrClass,
      override val function: IrConstructor,
      override val parameters: Parameters,
      override val bindingContainersParameterIndices: BitField,
    ) : Creator()

    data class Factory(
      override val type: IrClass,
      override val function: IrSimpleFunction,
      override val parameters: Parameters,
      override val bindingContainersParameterIndices: BitField,
    ) : Creator()
  }
}

/**
 * A parent graph member that creates or exposes a graph extension.
 *
 * [isFactory] members return the extension's `@GraphExtension.Factory`. [isFactorySAM] members
 * implement that factory's create function. [isImplicitFactory] members are abstract functions with
 * parameters that return a factory-less extension directly. Their parameters become the extension's
 * inputs, so like SAMs they don't add a binding for the extension to the parent graph.
 */
internal data class GraphExtensionAccessor(
  val accessor: MetroSimpleFunction,
  val key: IrContextualTypeKey,
  /** The factory's creation method. Null for a direct child accessor. */
  val factoryFunction: IrSimpleFunction?,
  /** True when the accessor returns the factory itself. */
  val isFactory: Boolean,
  val isImplicitFactory: Boolean = false,
) {
  val isFactorySAM: Boolean
    get() = factoryFunction != null && !isFactory

  val isSimpleAccessor: Boolean
    get() = factoryFunction == null && !isImplicitFactory
}

/** Cached [GraphNode.Creator.Factory] for this graph extension factory's SAM function. */
internal var IrClass.cachedFactoryCreator: GraphNode.Creator.Factory? by
  irAttribute(copyByDefault = false)
