// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import androidx.collection.MutableScatterMap
import androidx.collection.ScatterMap
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnostic
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnosticId
import dev.zacsweers.metro.compiler.diagnostics.MetroSeverity
import dev.zacsweers.metro.compiler.diagnostics.buildText
import dev.zacsweers.metro.compiler.getAndAdd
import dev.zacsweers.metro.compiler.getOrInit
import dev.zacsweers.metro.compiler.graph.DerivedCandidateSelection
import dev.zacsweers.metro.compiler.graph.MAX_DERIVED_BINDING_DEPTH
import dev.zacsweers.metro.compiler.graph.computeMultibindingId
import dev.zacsweers.metro.compiler.graph.conflictingMultibindsDiagnostic
import dev.zacsweers.metro.compiler.graph.explanation.BindingReason
import dev.zacsweers.metro.compiler.graph.isDivergentDerivation
import dev.zacsweers.metro.compiler.graph.isMultibindingReplacedByDirectBinding
import dev.zacsweers.metro.compiler.graph.selectBinding
import dev.zacsweers.metro.compiler.graph.selectMostSpecificCandidate
import dev.zacsweers.metro.compiler.graph.toText
import dev.zacsweers.metro.compiler.graph.toTraceSection
import dev.zacsweers.metro.compiler.ir.BindsCallable
import dev.zacsweers.metro.compiler.ir.BindsOptionalOfCallable
import dev.zacsweers.metro.compiler.ir.ClassFactory
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrBindingContainerCallable
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MemberInjectClass
import dev.zacsweers.metro.compiler.ir.NOOP_TYPE_REMAPPER
import dev.zacsweers.metro.compiler.ir.ParentContext
import dev.zacsweers.metro.compiler.ir.ParentContextReader
import dev.zacsweers.metro.compiler.ir.ProviderFactory
import dev.zacsweers.metro.compiler.ir.allowEmpty
import dev.zacsweers.metro.compiler.ir.asContextualTypeKey
import dev.zacsweers.metro.compiler.ir.asMemberOf
import dev.zacsweers.metro.compiler.ir.classMapSource
import dev.zacsweers.metro.compiler.ir.createMapBindingId
import dev.zacsweers.metro.compiler.ir.declarationMirrorFunctionOrNull
import dev.zacsweers.metro.compiler.ir.deepRemapperFor
import dev.zacsweers.metro.compiler.ir.graph.expressions.IrOptionalExpressionGenerator
import dev.zacsweers.metro.compiler.ir.graph.expressions.optionalType
import dev.zacsweers.metro.compiler.ir.graph.reporting.BindingDecisionCapture
import dev.zacsweers.metro.compiler.ir.implements
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.kotlinClassMapKey
import dev.zacsweers.metro.compiler.ir.linkDeclarationsInCompilation
import dev.zacsweers.metro.compiler.ir.mapKeyType
import dev.zacsweers.metro.compiler.ir.padForConsole
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import dev.zacsweers.metro.compiler.ir.parameters.wrapInProvider
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.remapTypes
import dev.zacsweers.metro.compiler.ir.render
import dev.zacsweers.metro.compiler.ir.reportCompat
import dev.zacsweers.metro.compiler.ir.requireMapKeyType
import dev.zacsweers.metro.compiler.ir.requireMapValueType
import dev.zacsweers.metro.compiler.ir.requireSetElementType
import dev.zacsweers.metro.compiler.ir.requireSimpleType
import dev.zacsweers.metro.compiler.ir.singleAbstractFunction
import dev.zacsweers.metro.compiler.ir.trackAnnotationDefaults
import dev.zacsweers.metro.compiler.ir.trackCallableLookup
import dev.zacsweers.metro.compiler.ir.trackClassLookup
import dev.zacsweers.metro.compiler.ir.trackFunctionCall
import dev.zacsweers.metro.compiler.ir.wrapInProvider
import dev.zacsweers.metro.compiler.mapToSet
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.proto.SignatureCarrier
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.runIf
import java.util.Collections
import java.util.TreeSet
import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.lazy.AbstractFir2IrLazyDeclaration
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.makeNotNull
import org.jetbrains.kotlin.ir.types.mergeNullability
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.StandardClassIds

internal class BindingLookup(
  private val metroContext: IrMetroContext,
  private val sourceGraph: IrClass,
  private val findClassFactory: (IrClass) -> ClassFactory?,
  private val findMemberInjectors: (IrClass) -> List<MemberInjectClass>,
  internal val parentContext: ParentContextReader?,
  private val bindingLookupCache: BindingLookupCache,
  private val decisionCapture: BindingDecisionCapture? = null,
  /** Keys that a dynamic graph's containers replace. Empty for graphs that aren't dynamic. */
  private val dynamicTypeKeys: Set<IrTypeKey> = emptySet(),
) {

  // The latest binding registered for each key.
  private val bindingsCache = mutableMapOf<IrTypeKey, IrBinding>()
  // Every binding for a key that was registered more than once, kept for duplicate reporting.
  private val duplicateBindings = mutableMapOf<IrTypeKey, MutableSet<IrBinding>>()
  private val classBindingsCache = mutableMapOf<ClassBindingKey, Set<IrBinding>>()
  // The key that holds each qualified scoped class's binding in this graph, by unqualified key.
  private val scopedClassKeys = mutableMapOf<IrTypeKey, IrTypeKey>()

  // Mutable remappers belong to this graph's lookup.
  private val typeRemappers = MutableScatterMap<Pair<IrClass, IrType>, TypeRemapper>()

  /** Reuses substitutions for the same source class and concrete type within this graph. */
  private fun IrClass.cachedDeepRemapperFor(subtype: IrType): TypeRemapper =
    typeRemappers.getOrPut(this to subtype) { deepRemapperFor(subtype) }

  /** Keeps optional misses separate because contextual-key equality ignores default values. */
  private data class ClassBindingKey(
    val contextKey: IrContextualTypeKey,
    val hasDefault: Boolean,
  )

  private data class ParentGraphDepKey(val owner: IrTypeKey, val typeKey: IrTypeKey)

  private val parentGraphDepCache = mutableMapOf<ParentGraphDepKey, IrBinding.GraphDependency>()

  // Lazy parent key bindings - only created when actually accessed
  private val lazyParentKeys = mutableMapOf<IrTypeKey, Lazy<IrBinding>>()

  /** Local and inherited contributions share the ID stored on each @MultibindingElement. */
  private val sourcesByBindingId = mutableMapOf<String, MutableSet<IrTypeKey>>()
  private val sourcesByKey = mutableMapOf<IrTypeKey, MutableSet<IrTypeKey>>()

  /** Includes both the value and provider keys of a declared map. */
  val multibindings: Map<IrTypeKey, IrBinding.Multibinding>
    field: MutableMap<IrTypeKey, IrBinding.Multibinding> = mutableMapOf()

  /** Reports and diagnostics point to the source of an explicit `@Multibinds` declaration. */
  private data class MultibindsDeclaration(
    val sourceDeclaration: IrSimpleFunction,
    val annotation: IrAnnotation,
    val allowEmpty: Boolean,
    /** See [graphDepthOf]. */
    val depth: Int?,
  )

  // Explicit @Multibinds declarations
  private val multibindsDeclarations = mutableMapOf<IrTypeKey, MultibindsDeclaration>()

  /** Validation reports each conflict once if the graph uses the collection. */
  val conflictingMultibinds: Map<IrTypeKey, MetroDiagnostic>
    field: MutableMap<IrTypeKey, MetroDiagnostic> = mutableMapOf()

  // Optional binding declarations (@BindsOptionalOf)
  // Key: Optional<T> type, Value: set of @BindsOptionalOf callables
  private val optionalBindingDeclarations =
    mutableMapOf<IrTypeKey, MutableSet<BindsOptionalOfCallable>>()
  // Cache for created optional bindings
  private val optionalBindingsCache = mutableMapOf<IrTypeKey, IrBinding.CustomWrapper>()
  // Keys explicitly declared in this graph (for unused key reporting)
  private val locallyDeclaredKeys = mutableSetOf<IrTypeKey>()

  // Graph levels for graphDepthOf.
  private var ownKeys: Set<IrTypeKey> = emptySet()
  private var inheritedKeyDepths: Map<IrTypeKey, Int> = emptyMap()

  // Keep the selected declaration for diagnostics, including derived bindings.
  val skippedDirectMapRequests: Map<IrTypeKey, Pair<IrContextualTypeKey, IrBinding>>
    field: MutableMap<IrTypeKey, Pair<IrContextualTypeKey, IrBinding>> = mutableMapOf()

  /** Information about a registered injector function for MembersInjected binding creation. */
  private data class InjectorFunctionInfo(
    val function: IrSimpleFunction,
    val callableId: CallableId,
  )

  // Registered injector functions - binding creation deferred to computeMembersInjectorBindings
  private val registeredInjectorFunctions = mutableMapOf<IrTypeKey, InjectorFunctionInfo>()

  /**
   * Generic providers and binds callables by the raw class and qualifier of the key they provide.
   * Their keys are patterns, so they never enter [bindingsCache]. Each list keeps registration
   * order, which keeps lookups deterministic.
   */
  private val genericBindingIndex =
    mutableMapOf<GenericBindingIndexKey, MutableList<GenericBindingCandidate>>()

  /** True if this graph collected no generic providers or binds callables. */
  val hasNoGenericBindingCandidates: Boolean
    get() = genericBindingIndex.isEmpty()

  /**
   * Returns the generic candidates whose provided key has the raw class [classId] and the
   * [qualifier], in registration order.
   */
  fun genericBindingCandidatesFor(
    classId: ClassId,
    qualifier: IrAnnotation?,
  ): List<GenericBindingCandidate> {
    return genericBindingIndex[GenericBindingIndexKey(classId, qualifier)].orEmpty()
  }

  /**
   * Whether class lookup skips [key] because it names a generic `@Inject` class with a star type
   * argument. A missing-binding report uses this to explain why the class didn't apply.
   */
  fun isStarProjectedClassKey(key: IrTypeKey): Boolean {
    if (!key.hasStarArgument) {
      return false
    }

    // Class factories are cached, so this repeats no work that class lookup already did.
    val irClass = key.type.rawTypeOrNull() ?: return false
    return findClassFactory(irClass) != null
  }

  /**
   * Returns the generic candidates whose return type matches [key] but whose bounds reject the
   * inferred type arguments. A missing-binding report uses them to explain the near miss.
   */
  context(context: IrMetroContext)
  fun genericCandidatesRejectedByBounds(key: IrTypeKey): List<BoundRejectedCandidate> {
    val classId = key.classId ?: return emptyList()

    return genericBindingCandidatesFor(classId, key.qualifier).mapNotNull { candidate ->
      val bound = candidate.unsatisfiedBoundFor(key) ?: return@mapNotNull null
      BoundRejectedCandidate(candidate, bound)
    }
  }

  /** Adds a generic provider or binds callable to the generic binding index. */
  fun registerGenericBindingCandidate(candidate: GenericBindingCandidate) {
    candidate.checkPatternKey()

    val key = GenericBindingIndexKey(candidate.rawClassId, candidate.patternKey.qualifier)
    genericBindingIndex.getAndAdd(key, candidate)

    if (candidate.isDynamic) {
      hasDynamicGenericBindingCandidates = true
    }
  }

  /** True once a dynamic generic candidate is registered. Only dynamic graphs have them. */
  private var hasDynamicGenericBindingCandidates = false

  /**
   * Returns true if a dynamic generic candidate can provide [key]. A dynamic binding replaces the
   * other bindings for its key, so the graph doesn't register those.
   */
  context(context: IrMetroContext)
  fun hasDynamicGenericBindingCandidateFor(key: IrTypeKey): Boolean {
    // Graphs that aren't dynamic stop here.
    if (!hasDynamicGenericBindingCandidates) {
      return false
    }

    val classId = key.classId ?: return false

    return genericBindingCandidatesFor(classId, key.qualifier).any { candidate ->
      candidate.isDynamic && candidate.inferTypeArguments(key) != null
    }
  }

  private data class GenericBindingIndexKey(val classId: ClassId, val qualifier: IrAnnotation?)

  /**
   * Removes generic candidates inherited from parent graphs when this graph declares its own
   * candidate for the same keys.
   *
   * A graph extension sees its parents' generic providers. Say a parent's provider returns
   * `Encoder<List<T>>` and the extension's own provider returns `Encoder<List<E>>`. Both match
   * `Encoder<List<String>>`, so that key would be ambiguous in the extension. Removing the parent's
   * candidate makes the extension's own provider win. An ordinary provider in an extension wins
   * over a parent's provider for the same key in the same way.
   *
   * Two candidates provide the same keys when [GenericBindingCandidate.isAlphaEquivalentTo] holds.
   */
  fun removeInheritedGenericCandidatesRedeclaredLocally() {
    for (candidates in genericBindingIndex.values) {
      // Only a candidate this graph declares can replace an inherited one.
      val local = candidates.filter { it.isLocallyDeclared }
      if (local.isEmpty()) {
        continue
      }

      candidates.removeAll { candidate ->
        // A dynamic candidate replaces this graph's own, so it stays.
        val isReplaceable = !candidate.isLocallyDeclared && !candidate.isDynamic
        isReplaceable && local.any { it.isAlphaEquivalentTo(candidate) }
      }
    }
  }

  /** Each key the derived stage resolved, with the candidate and type arguments it used. */
  val derivedBindings: Map<IrTypeKey, DerivedBinding>
    field: MutableMap<IrTypeKey, DerivedBinding> = mutableMapOf()

  /**
   * The generic candidates the derived stage selected for a key this graph requested. An ambiguous
   * key adds every candidate that matched it. A candidate the graph collected but never matched
   * isn't here.
   */
  val usedGenericBindingCandidates: Set<GenericBindingCandidate>
    field: MutableSet<GenericBindingCandidate> = linkedSetOf()

  /** Keys that several generic candidates matched with no most specific one. */
  val ambiguousDerivedBindings: Map<IrTypeKey, DerivedBindingConflict>
    field: MutableMap<IrTypeKey, DerivedBindingConflict> = mutableMapOf()

  /** Keys that several generic candidates matched where the most specific one won. */
  val overlappingDerivedBindings: Map<IrTypeKey, DerivedBindingConflict>
    field: MutableMap<IrTypeKey, DerivedBindingConflict> = mutableMapOf()

  /**
   * Keys the derived stage rejected because their derivation kept growing or passed the depth
   * limit. The derived stage stops at these keys, and the graph reports them instead of a missing
   * binding.
   */
  val divergentDerivedBindings: Map<IrTypeKey, DivergentDerivedBinding>
    field: MutableMap<IrTypeKey, DivergentDerivedBinding> = mutableMapOf()

  /** Each rejected class request and the class that kept growing below it. */
  val expandingClassBindings: Map<IrTypeKey, ClassId>
    field: MutableMap<IrTypeKey, ClassId> = mutableMapOf()

  /** Check larger specializations and wide first inputs before the next substitution. */
  private val smallestRequest = mutableMapOf<IrTypeKey, Int>()

  /** Class-only lookahead leaves the graph's first requester and provider choices untouched. */
  private val checkedExpansions = mutableSetOf<IrTypeKey>()

  /** Avoid substituting an over-budget request again when no provider can match its next edge. */
  private val providerClasses by irLazy {
    buildSet {
      bindingsCache.keys.mapNotNullTo(this) { it.classId }
      lazyParentKeys.keys.mapNotNullTo(this) { it.classId }
      genericBindingIndex.keys.mapTo(this) { it.classId }
    }
  }

  /** A wide declaration mustn't let a different argument grow arbitrarily deep. */
  private val declaredTypes by irLazy {
    val declared =
      bindingsCache.asSequence().filterNot { [key, binding] ->
        binding is IrBinding.MembersInjected || key in derivedBindings
      }
    val outputs = declared.map { it.key } + lazyParentKeys.keys
    val generic = genericBindingIndex.values.asSequence().flatten()
    val sizes = outputs.map { it.type.classTypeSize() } + generic.map { it.patternSize }
    var nodes = 0
    var depth = 0
    for (size in sizes) {
      nodes = maxOf(nodes, size.nodes)
      depth = maxOf(depth, size.depth)
    }

    ClassTypeSize(nodes, depth)
  }

  /**
   * The key of the binding that first requested each key this lookup resolved. Roots map to null.
   * The binding stack only holds the current request, so the derived stage walks these links to see
   * its whole chain. They're only recorded when the generic index isn't empty.
   */
  private val requesterKeys = mutableMapOf<IrTypeKey, IrTypeKey?>()

  /** Returns how the derived stage resolved [key], or null if it didn't. */
  fun derivedBindingFor(key: IrTypeKey): DerivedBinding? = derivedBindings[key]

  fun getAvailableKeys(): Set<IrTypeKey> {
    return bindingsCache.keys
  }

  /** Returns all bindings for similarity checking. */
  fun getAvailableBindings(): Map<IrTypeKey, IrBinding> = bindingsCache

  /** Returns the first binding for a given type key, or null if none exist. */
  operator fun get(typeKey: IrTypeKey): IrBinding? = bindingsCache[typeKey]

  operator fun contains(typeKey: IrTypeKey): Boolean = typeKey in bindingsCache

  private fun putBindingInner(binding: IrBinding) {
    val previous = bindingsCache.put(binding.typeKey, binding)

    if (previous != null) {
      duplicateBindings.getOrInit(binding.typeKey).run {
        add(previous)
        add(binding)
      }
    }
  }

  /**
   * Adds a binding to the cache. Multiple bindings for the same key are tracked as duplicates.
   *
   * @param isLocallyDeclared If true, this binding is declared in the current graph (not inherited
   *   from parents). Used for unused key reporting.
   */
  context(context: IrMetroContext)
  fun putBinding(binding: IrBinding, isLocallyDeclared: Boolean = false) {
    putBindingInner(binding)

    if (isLocallyDeclared) {
      locallyDeclaredKeys += binding.typeKey
    }

    when (binding) {
      is IrBinding.StaticBinding if binding.annotations.isIntoMultibinding -> {
        registerMultibindingContributionByBindingId(binding.typeKey)
      }

      is IrBinding.MembersInjected -> {
        @Suppress("RETURN_VALUE_NOT_USED") hydrateMemberInjectionAncestors(binding.typeKey)
      }

      else -> {
        // Nothing
      }
    }
  }

  /** Clears all bindings for a given type key. */
  fun clearBindings(typeKey: IrTypeKey) {
    bindingsCache.remove(typeKey)
    duplicateBindings.remove(typeKey)
  }

  // Nukes all the caches and declarations here
  fun clear() {
    bindingsCache.clear()
    duplicateBindings.clear()
    classBindingsCache.clear()
    scopedClassKeys.clear()
    typeRemappers.clear()
    parentGraphDepCache.clear()
    lazyParentKeys.clear()
    multibindings.clear()
    multibindsDeclarations.clear()
    conflictingMultibinds.clear()
    optionalBindingDeclarations.clear()
    optionalBindingsCache.clear()
    locallyDeclaredKeys.clear()
    skippedDirectMapRequests.clear()
    registeredInjectorFunctions.clear()
    genericBindingIndex.clear()
    hasDynamicGenericBindingCandidates = false
    derivedBindings.clear()
    usedGenericBindingCandidates.clear()
    ambiguousDerivedBindings.clear()
    overlappingDerivedBindings.clear()
    divergentDerivedBindings.clear()
    expandingClassBindings.clear()
    smallestRequest.clear()
    checkedExpansions.clear()
    requesterKeys.clear()
  }

  fun addLazyParentKey(typeKey: IrTypeKey, bindingFactory: () -> IrBinding) {
    lazyParentKeys[typeKey] = irLazy(bindingFactory)
  }

  /**
   * Registers an injector function for deferred MembersInjected binding creation. The actual
   * binding will be created in [computeMembersInjectorBindings] when the type is looked up.
   */
  fun registerInjectorFunction(
    typeKey: IrTypeKey,
    function: IrSimpleFunction,
    callableId: CallableId,
  ) {
    registeredInjectorFunctions[typeKey] = InjectorFunctionInfo(function, callableId)
    // Track as locally declared for unused key reporting
    locallyDeclaredKeys += typeKey
  }

  /** Keys explicitly declared in this graph (used for unused key reporting). */
  fun getDeclaredKeys(): Set<IrTypeKey> = locallyDeclaredKeys

  /** Returns this graph's declarations after priority selection, including any duplicates. */
  fun declarationsFor(key: IrTypeKey): List<IrBinding> {
    if (key !in locallyDeclaredKeys) {
      return emptyList()
    }

    return duplicateBindings[key]?.toList() ?: listOfNotNull(bindingsCache[key])
  }

  /** Records the owners of copied bindings before sealing clears the lookup. */
  fun inheritedFromSnapshot(
    node: GraphNode.Local,
    bindings: ScatterMap<IrTypeKey, IrBinding>,
  ): Map<IrTypeKey, IrClass> {
    if (node.parentGraph == null) {
      return emptyMap()
    }

    return buildMap {
      bindings.forEach { key, binding ->
        val owner = inheritedOwner(node, binding) ?: return@forEach
        put(key, owner.sourceGraph)
      }
    }
  }

  private fun inheritedOwner(node: GraphNode.Local, binding: IrBinding): GraphNode? {
    val key = binding.typeKey
    if (binding is IrBinding.Multibinding) {
      // Nonempty collections report an owner for each contribution.
      if (binding.sourceBindings.isNotEmpty()) {
        return null
      }

      val depth = multibindsDeclarations[key]?.depth ?: return null
      return node.allParentGraphs.values.elementAtOrNull(depth - 1)
    }

    if (key in locallyDeclaredKeys) {
      return null
    }

    // A derived binding has a concrete key. Find the original declaration by its pattern.
    val declaration = copiedDeclaration(binding) ?: return null
    node.forEachVisibleAncestor(declaration.typeKey) { ancestor ->
      val candidates =
        when (declaration) {
          is ProviderFactory -> ancestor.providerFactories[declaration.typeKey]
          is BindsCallable -> ancestor.bindsCallables[declaration.typeKey]
          else -> null
        }

      // A dynamic replacement can win over a nearer declaration of the same key.
      if (candidates?.any { it === declaration } == true) {
        return ancestor
      }
    }

    return null
  }

  private fun copiedDeclaration(binding: IrBinding): IrBindingContainerCallable? {
    return when (val candidate = derivedBindingFor(binding.typeKey)?.candidate) {
      is GenericBindingCandidate.Provider -> candidate.providerFactory
      is GenericBindingCandidate.Binds -> candidate.bindsCallable
      null ->
        when (binding) {
          is IrBinding.Provided -> binding.providerFactory
          is IrBinding.Alias -> binding.bindsCallable
          is IrBinding.ConstructorInjected -> binding.explicitBinding
          else -> null
        }
    }
  }

  /** Returns the set of graph-private keys from parent graphs, for missing binding hints. */
  fun getParentGraphPrivateKeys(): Set<IrTypeKey> = parentContext?.graphPrivateKeys() ?: emptySet()

  /** Tracks a key as locally declared without adding a binding to the cache. */
  fun trackDeclaredKey(typeKey: IrTypeKey) {
    locallyDeclaredKeys += typeKey
  }

  /** A generic container's source key already carries its substituted type arguments. */
  context(context: IrMetroContext)
  private fun IrTypeKey.collectionType(data: IrTypeKey.MultibindingKeyData): IrType {
    val builtIns = context.irBuiltIns
    return when {
      data.mapKey != null -> builtIns.mapClass.typeWith(mapKeyType(data.mapKey), type)
      data.isElementsIntoSet -> builtIns.setClass.typeWith(requireSetElementType())
      else -> builtIns.setClass.typeWith(type)
    }
  }

  private inline fun registerMultibindingContribution(
    sourceBindingKey: IrTypeKey,
    collectionKey: () -> IrTypeKey,
  ) {
    val bindingId = sourceBindingKey.multibindingBindingId ?: return

    val sources =
      sourcesByBindingId.getOrPut(bindingId) {
        // A generic container's ID still names T after substitution. Its entry can join a local
        // contribution to the same concrete collection.
        val key = collectionKey()

        // Keep the same contribution order across graphs.
        sourcesByKey.getOrPut(key) { TreeSet() }
      }

    if (!sources.add(sourceBindingKey)) {
      reportCompilerBug("Duplicate multibinding source: $sourceBindingKey")
    }
  }

  /** Local and inherited contributions keep their declared qualifier after type substitution. */
  context(context: IrMetroContext)
  fun registerMultibindingContributionByBindingId(sourceBindingKey: IrTypeKey) {
    val data = sourceBindingKey.multibindingKeyData ?: return
    val declaredKey = data.multibindingTypeKey ?: return

    registerMultibindingContribution(sourceBindingKey) {
      IrTypeKey(sourceBindingKey.collectionType(data), declaredKey.qualifier)
    }
  }

  /**
   * Registers an explicit @Multibinds declaration.
   *
   * @param typeKey The multibinding type key (Set<T> or Map<K, V>)
   * @param sourceDeclaration The function or getter the user annotated with @Multibinds
   * @param annotation The @Multibinds annotation
   */
  context(context: IrMetroContext)
  fun registerMultibindsDeclaration(
    typeKey: IrTypeKey,
    sourceDeclaration: IrSimpleFunction,
    annotation: IrAnnotation,
    depth: Int?,
  ) {
    val existing = multibindsDeclarations[typeKey]
    val allowEmpty = annotation.allowEmpty()
    val current = MultibindsDeclaration(sourceDeclaration, annotation, allowEmpty, depth)

    if (existing != null && existing.allowEmpty != allowEmpty) {
      conflictingMultibinds.getOrPut(typeKey) {
        val [allowsEmpty, requiresEntries] =
          if (allowEmpty) {
            current to existing
          } else {
            existing to current
          }

        conflictingMultibindsDiagnostic(
          typeKey,
          createMultibinding(typeKey, allowsEmpty).renderLocationDiagnostic(short = true),
          createMultibinding(typeKey, requiresEntries).renderLocationDiagnostic(short = true),
        )
      }
    }

    // Inherited declarations arrive in order from the nearest parent to the root.
    if (existing != null && closerDepth(existing.depth, depth) == existing.depth) {
      return
    }

    multibindsDeclarations[typeKey] = current
  }

  /**
   * Scoped parent contributions arrive after local providers and `@Multibinds` declarations. Build
   * each collection once they have all registered. Only the binding keeps its sorted keys.
   */
  context(context: IrMetroContext)
  fun finishMultibindings() {
    for ([key, declaration] in multibindsDeclarations) {
      // Nullable and non-null collections need separate bindings for the same contributions.
      val sourceKey = key.runIf(key.type.isMarkedNullable()) { copy(type = type.makeNotNull()) }
      val isSet = key.type.implements(StandardClassIds.Set)
      val sources = sourcesByKey[sourceKey] ?: sourcesByBindingId[key.contributorId(isSet)]
      val binding = createMultibinding(key, declaration, sources, isSet)
      multibindings[key] = binding

      if (binding.isMap) {
        val provider = key.requireMapValueType().wrapInProvider(context.metroSymbols.metroProvider)
        val providerMap =
          context.irBuiltIns.mapClass
            .typeWith(key.requireMapKeyType(), provider)
            .mergeNullability(key.type)
        multibindings[key.copy(type = providerMap)] = binding
      }
    }

    // Contributions without a declaration still supply a collection.
    for ([key, sources] in sourcesByKey) {
      if (key !in multibindings) {
        multibindings[key] = createMultibinding(key, declaration = null, sources = sources)
      }
    }

    sourcesByKey.clear()
    sourcesByBindingId.clear()
  }

  private fun IrTypeKey.contributorId(isSet: Boolean): String {
    if (isSet) {
      // Set<T> and Set<Set<T>> have different element keys.
      return copy(type = requireSetElementType()).computeMultibindingId()
    }

    return createMapBindingId(requireMapKeyType(), copy(type = requireMapValueType()))
  }

  context(context: IrMetroContext)
  private fun createMultibinding(
    key: IrTypeKey,
    declaration: MultibindsDeclaration?,
    sources: Set<IrTypeKey>? = null,
    isSet: Boolean = key.type.implements(StandardClassIds.Set),
  ): IrBinding.Multibinding {
    val source = declaration?.sourceDeclaration
    val contextKey =
      key.type.asContextualTypeKey(
        qualifierAnnotation = key.qualifier,
        hasDefault = false,
        patchMutableCollections = false,
        declaration = source,
      )

    return IrBinding.Multibinding(
      contextualTypeKey = contextKey,
      declaration = source,
      multibindsAnnotation = declaration?.annotation,
      isSet = isSet,
      allowEmpty = declaration?.allowEmpty == true,
      sourceBindings = sources?.let { Collections.unmodifiableSet(it) }.orEmpty(),
    )
  }

  /** Records the keys this graph declares and the parent level that declares each other key. */
  fun registerGraphLevels(ownKeys: Set<IrTypeKey>, inheritedKeyDepths: Map<IrTypeKey, Int>) {
    this.ownKeys = ownKeys
    this.inheritedKeyDepths = inheritedKeyDepths
  }

  /**
   * Returns how many graph levels up [key] is declared. This graph is 0 and its parent is 1.
   * Returns null for an unknown level, like an included graph's accessor in a parent graph.
   */
  private fun graphDepthOf(key: IrTypeKey): Int? {
    val isOwnKey = key in ownKeys || key in locallyDeclaredKeys
    if (isOwnKey) {
      return 0
    }

    return inheritedKeyDepths[key]
  }

  /**
   * Registers a @BindsOptionalOf declaration.
   *
   * @param typeKey The Optional<T> type key
   * @param callable The @BindsOptionalOf callable
   */
  fun registerOptionalBinding(typeKey: IrTypeKey, callable: BindsOptionalOfCallable) {
    optionalBindingDeclarations.getAndAdd(typeKey, callable)
  }

  /**
   * Lazily creates an optional binding for the given type key if it has a @BindsOptionalOf
   * declaration. Returns null if there is no declaration for this type key.
   */
  context(context: IrMetroContext)
  private fun getOrCreateOptionalBindingIfNeeded(typeKey: IrTypeKey): IrBinding.CustomWrapper? {
    // Check cache first
    optionalBindingsCache[typeKey]?.let {
      return it
    }

    // Check if we have a @BindsOptionalOf declaration
    val callables = optionalBindingDeclarations[typeKey] ?: return null

    // Get the first callable for metadata
    val callable = callables.first()
    val declaration = callable.function

    // Extract the wrapped type from Optional<T>
    val wrappedType =
      typeKey.type.optionalType(declaration)
        ?: reportCompilerBug(
          "Optional type not supported: ${typeKey.type.rawType().classIdOrFail.asSingleFqName()}",
        )

    // Create the context key with hasDefault=true to allow absence
    val contextKey =
      wrappedType.asContextualTypeKey(
        qualifierAnnotation = typeKey.qualifier,
        hasDefault = true,
        patchMutableCollections = true,
        declaration = null,
      )

    val binding =
      IrBinding.CustomWrapper(
        typeKey = typeKey,
        wrapperKey = IrOptionalExpressionGenerator.key,
        allowsAbsent = true,
        declaration = declaration,
        wrappedType = wrappedType,
        wrappedContextKey = contextKey,
      )

    // Cache and return
    optionalBindingsCache[typeKey] = binding
    return binding
  }

  context(context: IrMetroContext)
  private fun IrClass.computeMembersInjectorBindings(
    remapper: TypeRemapper,
  ): LinkedHashSet<IrBinding.MembersInjected> {
    val bindings = LinkedHashSet<IrBinding.MembersInjected>()

    // Track supertype injector keys as we iterate. The list from findMemberInjectors is in
    // base-to-derived order, so we accumulate previous entries as supertypes for later ones.
    val supertypeInjectorKeys = mutableListOf<IrContextualTypeKey>()

    // Accumulate parameters and dependencies from all ancestors as we iterate, base to derived.
    var accumulatedParameters = Parameters.empty()
    var accumulatedDeps = emptySet<IrContextualTypeKey>()

    for (generatedInjector in findMemberInjectors(this)) {
      val mappedTypeKey = generatedInjector.typeKey.remapTypes(remapper)

      // Get this injector's parameters and compute its dependencies
      val remappedParameters = generatedInjector.mergedParameters(remapper)
      val thisDeps =
        remappedParameters.nonDispatchParameters
          .filterNot { it.isAssisted }
          .mapToSet { it.contextualTypeKey }

      // Save the deps accumulated so far as this binding's supertype deps, then add this level's.
      val supertypeDeps = accumulatedDeps
      accumulatedDeps = accumulatedDeps + thisDeps

      // Accumulate parameters
      accumulatedParameters = accumulatedParameters.mergeValueParametersWith(remappedParameters)

      bindingsCache[mappedTypeKey]?.let { cached ->
        if (cached is IrBinding.MembersInjected) {
          bindings += cached
        } else {
          reportCompilerBug(
            "Found cached binding for $mappedTypeKey but wasn't a member injector! $cached",
          )
        }
        supertypeInjectorKeys += IrContextualTypeKey(mappedTypeKey)
        continue
      }

      val contextKey = IrContextualTypeKey(mappedTypeKey)

      // Copy the current supertype keys before adding this one
      val currentSupertypeKeys = supertypeInjectorKeys.toList()

      // Check if there's a registered injector function for this type
      val injectorInfo = registeredInjectorFunctions[mappedTypeKey]

      val binding =
        IrBinding.MembersInjected(
          contextKey,
          // Use accumulated parameters from all ancestors
          parameters =
            if (injectorInfo != null) {
              accumulatedParameters.withCallableId(injectorInfo.callableId)
            } else {
              accumulatedParameters
            },
          reportableDeclaration = injectorInfo?.function ?: this,
          function = injectorInfo?.function,
          isFromInjectorFunction = injectorInfo != null,
          // Unpack the target class from the type
          targetClassId =
            mappedTypeKey.type
              .requireSimpleType(this)
              .arguments[0]
              .typeOrFail
              .rawType()
              .classIdOrFail,
          supertypeMembersInjectorKeys = currentSupertypeKeys,
          supertypeDependencies = supertypeDeps,
        )

      bindings += binding

      // Add this injector's key as a supertype for subsequent iterations
      supertypeInjectorKeys += contextKey

      putBindingInner(binding)
    }
    return bindings
  }

  /**
   * Looks up bindings for the given [contextKey] or returns an empty set. If multiple bindings
   * exist for the same key, reports a duplicate binding error.
   *
   * Each fallback runs only after earlier lookups miss. Caches and parent marks belong to this
   * graph.
   */
  internal fun lookup(
    contextKey: IrContextualTypeKey,
    currentBindings: ScatterMap<IrTypeKey, IrBinding>,
    stack: IrBindingStack,
    onMultibindingConflict: (MultibindingConflict) -> Unit = {},
    onDuplicateBindings: (IrTypeKey, List<IrBinding>) -> Unit,
  ): Set<IrBinding> =
    context(metroContext) {
      val key = contextKey.typeKey

      val selected =
        selectBinding<Set<IrBinding>>(
          registered = {
            lookupRegisteredOrDynamic(
              contextKey,
              stack,
              onMultibindingConflict,
              onDuplicateBindings,
            )
          },
          multibinding = { lookupMultibinding(contextKey, stack) },
          optional = { lookupOptionalBinding(contextKey, stack) },
          derived = { deriveBinding(contextKey, stack, onlyDynamic = false) },
          implicit = {
            lookupClassMapAdapter(
              contextKey,
              currentBindings,
              stack,
              onMultibindingConflict,
              onDuplicateBindings,
            ) ?: lookupImplicitBinding(contextKey, currentBindings, stack)
          },
        )

      val resolved = selected ?: emptySet()

      // Only the derived stage reads requester links, so skip them when it can't run.
      if (!hasNoGenericBindingCandidates) {
        recordRequester(key, stack, resolved)
      }

      resolved
    }

  /** Only adapt a Kotlin class map after lookup exhausts the exact Java class key. */
  context(context: IrMetroContext)
  private fun lookupClassMapAdapter(
    requested: IrContextualTypeKey,
    currentBindings: ScatterMap<IrTypeKey, IrBinding>,
    stack: IrBindingStack,
    onMultibindingConflict: (MultibindingConflict) -> Unit,
    onDuplicateBindings: (IrTypeKey, List<IrBinding>) -> Unit,
  ): Set<IrBinding>? {
    val sourceKey = requested.typeKey.kotlinClassMapKey() ?: return null
    val source = requested.classMapSource(sourceKey)
    val matches =
      lookup(source, currentBindings, stack, onMultibindingConflict, onDuplicateBindings)
    if (matches.none { !it.isTransient }) {
      return null
    }

    val adapter =
      IrBinding.Alias(
        typeKey = requested.typeKey,
        aliasedType = sourceKey,
        bindsCallable = null,
        parameters = Parameters.empty(),
        kotlinClassMap = source,
      )
    return setOf(adapter)
  }

  /**
   * Returns the binding registered for [contextKey]'s key. Without one, a dynamic generic candidate
   * that matches the key derives it here. A dynamic binding replaces every other kind of binding
   * for its key, so it can't wait for the derived stage, which runs after multibindings and
   * optional bindings.
   */
  context(context: IrMetroContext)
  private fun lookupRegisteredOrDynamic(
    contextKey: IrContextualTypeKey,
    stack: IrBindingStack,
    onMultibindingConflict: (MultibindingConflict) -> Unit,
    onDuplicateBindings: (IrTypeKey, List<IrBinding>) -> Unit,
  ): Set<IrBinding>? {
    val registered = lookupRegisteredBinding(contextKey, stack, onDuplicateBindings)
    if (registered != null) {
      // The registered binding still wins so the rest of the graph can be validated.
      findMultibindingConflict(contextKey.typeKey, registered)?.let(onMultibindingConflict)
      return registered
    }

    // Graphs that aren't dynamic stop here.
    if (!hasDynamicGenericBindingCandidates) {
      return null
    }

    return deriveBinding(contextKey, stack, onlyDynamic = true)
  }

  /**
   * Returns the binding already registered for [contextKey]'s key. Returns null if there isn't one
   * that can satisfy this request.
   */
  private fun lookupRegisteredBinding(
    contextKey: IrContextualTypeKey,
    stack: IrBindingStack,
    onDuplicateBindings: (IrTypeKey, List<IrBinding>) -> Unit,
  ): Set<IrBinding>? {
    val key = contextKey.typeKey
    val cached = bindingsCache[key]

    if (cached != null) {
      val binding = resolveCachedBinding(contextKey, stack, cached, onDuplicateBindings)
      if (binding != null) {
        return setOf(binding)
      }
    }

    // Parent keys create their bindings on first use.
    val lazyParentBinding = lazyParentKeys[key]?.value
    if (lazyParentBinding != null) {
      decisionCapture?.selected(contextKey, stack, lazyParentBinding)
      return setOf(lazyParentBinding)
    }

    return null
  }

  /**
   * Returns what a request for [contextKey] gets when [binding] is cached for its key. Returns null
   * when [binding] can't satisfy the request.
   */
  private fun resolveCachedBinding(
    contextKey: IrContextualTypeKey,
    stack: IrBindingStack,
    binding: IrBinding,
    onDuplicateBindings: (IrTypeKey, List<IrBinding>) -> Unit,
  ): IrBinding? {
    val key = contextKey.typeKey

    if (rejectsDirectMapRequest(contextKey, binding)) {
      decisionCapture?.rejected(contextKey, stack, binding, BindingReason.INCOMPATIBLE_MAP_VALUE)

      return null
    }

    // Report duplicates if there are multiple bindings
    duplicateBindings[key]?.let { onDuplicateBindings(key, it.toList()) }

    val parentToken = parentTokenForScopedBinding(key, binding)
    if (parentToken != null) {
      // A parent owns this scoped binding, so this graph depends on the parent for it.
      val parentBinding = createParentGraphDependency(key, parentToken)

      decisionCapture?.selected(
        contextKey,
        stack,
        binding,
        conflicts = duplicateBindings[key],
        ownerGraph = parentToken.ownerGraphKey,
        resolvedBinding = parentBinding,
      )

      return parentBinding
    }

    decisionCapture?.selected(contextKey, stack, binding, duplicateBindings[key])
    return binding
  }

  /**
   * Returns true if a direct map's declared value wrappers differ from those in [contextKey].
   *
   * A direct binding can supply `Map<K, Provider<V>>` if it already returns that type. Only a map
   * multibinding can wrap each contributed `V` in a `Provider`, `Lazy`, or `SuspendProvider` on
   * request.
   */
  fun rejectsDirectMapRequest(
    contextKey: IrContextualTypeKey,
    binding: IrBinding,
  ): Boolean {
    if (!binding.isDirectMap) {
      return false
    }

    // A parent token stores a canonical key. Inspect the declaration when we have it.
    val source =
      if (binding is IrBinding.GraphDependency && binding.token != null) {
        bindingsCache[binding.typeKey] ?: return false
      } else {
        binding
      }
    val declared = context(metroContext) { source.declaredMapType() }
    val requestedValue = contextKey.wrappedType.findMapValueType()
    if (requestedValue == declared.wrappedType.findMapValueType()) {
      return false
    }

    skippedDirectMapRequests[contextKey.typeKey] = contextKey to source
    return true
  }

  /**
   * Returns the parent's token for [key] when a parent graph owns the scoped [binding]. Returns
   * null when this graph uses [binding] itself.
   *
   * A binding this graph declares stays here, even if a parent has the same key under a different
   * scope. If graph A provides `Logger` and graph B overrides it with its own `Logger`, graph C
   * must get B's.
   */
  private fun parentTokenForScopedBinding(
    key: IrTypeKey,
    binding: IrBinding,
  ): ParentContext.Token? {
    val scope = binding.scope ?: return null

    if (key in locallyDeclaredKeys) {
      return null
    }

    val parentContext = parentContext ?: return null
    if (key !in parentContext) {
      return null
    }

    return parentContext.mark(key, scope)
      ?: reportCompilerBug("Parent context has no owner for scoped key $key")
  }

  /** Returns the multibinding for [contextKey] if it has contributions or a declaration. */
  private fun lookupMultibinding(
    contextKey: IrContextualTypeKey,
    stack: IrBindingStack,
  ): Set<IrBinding>? {
    val multibinding = multibindings[contextKey.typeKey] ?: return null
    decisionCapture?.selected(contextKey, stack, multibinding)
    return setOf(multibinding)
  }

  /**
   * Returns the conflict when [registered], a whole `Set` or `Map` binding, would hide [key]'s
   * contributions or `@Multibinds` declaration. Dynamic replacements and contributions don't
   * conflict. Contributions from farther graphs are replaced, as decided by
   * [isMultibindingReplacedByDirectBinding].
   */
  private fun findMultibindingConflict(
    key: IrTypeKey,
    registered: Set<IrBinding>,
  ): MultibindingConflict? {
    if (key in dynamicTypeKeys) {
      return null
    }

    val multibinding = multibindings[key] ?: return null
    val registeredDeclaration = multibindsDeclarations[key]

    // Keep only the contributions and declaration that the whole binding doesn't replace.
    val directDepth = graphDepthOf(key)
    val contributionKeys =
      multibinding.sourceBindings.filter { contributionKey ->
        val isDynamic = contributionKey in dynamicTypeKeys
        val isReplaced =
          isMultibindingReplacedByDirectBinding(graphDepthOf(contributionKey), directDepth)
        !isDynamic && !isReplaced
      }

    val hasDeclaration =
      registeredDeclaration != null &&
        !isMultibindingReplacedByDirectBinding(registeredDeclaration.depth, directDepth)
    if (contributionKeys.isEmpty() && !hasDeclaration) {
      return null
    }

    // Duplicates are reported on their own, but list them all here too.
    val duplicates = duplicateBindings[key]
    val cached = bindingsCache[key]
    val directBindings =
      when {
        duplicates != null -> duplicates.toList()
        cached != null -> listOf(cached)
        else -> registered.toList()
      }

    // Scoped contributions from a parent graph are only reachable through the parent's instance.
    val contributions = contributionKeys.mapNotNull { bindingsCache[it] }

    return MultibindingConflict(
      key = key,
      directBindings = directBindings,
      contributions = contributions,
      parentContributionCount = contributionKeys.size - contributions.size,
      declaration =
        if (hasDeclaration) {
          multibinding
        } else {
          null
        },
    )
  }

  /**
   * Returns the conflicts for registered keys, requested or not, for full binding graph validation.
   * Unrequested parent bindings aren't checked because creating them marks them as used.
   */
  fun findRegisteredMultibindingConflicts(): List<MultibindingConflict> {
    return multibindings.keys.mapNotNull { key ->
      val binding = bindingsCache[key] ?: return@mapNotNull null
      findMultibindingConflict(key, setOf(binding))
    }
  }

  /** Returns the optional binding for [contextKey] if it has a `@BindsOptionalOf` declaration. */
  context(context: IrMetroContext)
  private fun lookupOptionalBinding(
    contextKey: IrContextualTypeKey,
    stack: IrBindingStack,
  ): Set<IrBinding>? {
    val optionalBinding = getOrCreateOptionalBindingIfNeeded(contextKey.typeKey) ?: return null
    decisionCapture?.selected(contextKey, stack, optionalBinding)
    return setOf(optionalBinding)
  }

  /**
   * Falls back to a binding the requested class provides itself, like an `@Inject` constructor.
   * Returns an empty set when the class can't satisfy [contextKey].
   */
  context(context: IrMetroContext)
  private fun lookupImplicitBinding(
    contextKey: IrContextualTypeKey,
    currentBindings: ScatterMap<IrTypeKey, IrBinding>,
    stack: IrBindingStack,
  ): Set<IrBinding> {
    val key = contextKey.typeKey

    if (key.type.isNullable()) {
      // An injected class never implicitly satisfies a nullable request for it.
      decisionCapture?.missing(contextKey, stack)
      return emptySet()
    }

    if (key.hasTypeArgs) {
      val growing = checkClassExpansion(key, currentBindings, stack)
      if (growing != null) {
        expandingClassBindings[key] = growing
        decisionCapture?.missing(contextKey, stack)
        return emptySet()
      }
    }

    // Finally, fall back to the class-based lookup, which caches its result.
    val classBindings: Set<IrBinding> =
      lookupClassBinding(contextKey, currentBindings, stack)
        // A member injector can't satisfy a request for the class. Constructors and injectors
        // already list the other injectors they need as dependencies.
        .filterTo(mutableSetOf()) { it.typeKey == key }

    if (parentContext == null) {
      decisionCapture?.selected(contextKey, stack, classBindings)
      return classBindings
    }

    // A scoped class binding lives in the parent graph that owns its scope.
    val remappedBindings = mutableSetOf<IrBinding>()

    for (binding in classBindings) {
      val scope = binding.scope

      if (scope != null) {
        val parentBinding = parentGraphDependencyForScope(key, scope)
        if (parentBinding != null) {
          remappedBindings += parentBinding
          continue
        }
      }

      remappedBindings += binding
    }

    decisionCapture?.selected(contextKey, stack, remappedBindings, classBindings)
    return remappedBindings
  }

  /** An exact binding or a matching provider ends the class-only path. */
  context(context: IrMetroContext)
  private fun IrTypeKey.hasProvider(): Boolean {
    val registered = bindingsCache[this]
    if (registered != null) {
      return registered !is IrBinding.MembersInjected
    }

    if (this in lazyParentKeys) {
      return true
    }

    val id = classId ?: return false
    return genericBindingCandidatesFor(id, qualifier).any { it.inferTypeArguments(this) != null }
  }

  /**
   * Check a growing specialization before a full factory remap can duplicate its arguments. Use
   * private lookup caches so the real graph still selects providers and aliases in breadth-first
   * order.
   */
  context(context: IrMetroContext)
  private fun checkClassExpansion(
    root: IrTypeKey,
    currentBindings: ScatterMap<IrTypeKey, IrBinding>,
    stack: IrBindingStack,
  ): ClassId? {
    if (root in checkedExpansions || root.hasStarArgument) {
      return null
    }

    expandingClassBindings[root]?.let {
      return it
    }

    val request = root.classRequest() ?: return null
    val size = root.type.classTypeSize().nodes
    val previous = smallestRequest[request.template]
    if (previous == null || size <= previous) {
      smallestRequest[request.template] = size
      if (size <= EXTRA_TYPE_NODES) {
        return null
      }
    }

    val probe =
      BindingLookup(
        metroContext,
        sourceGraph,
        findClassFactory,
        findMemberInjectors,
        null,
        bindingLookupCache,
      )
    val path = ClassExpansionPath(declaredTypes)

    /** Resolve the declaration once for all its specializations in this walk. */
    fun descend(request: ClassRequest) {
      val template = IrContextualTypeKey(request.template)
      val candidates = probe.lookupClassBinding(template, currentBindings, stack)
      val binding = candidates.singleOrNull { it.typeKey == request.template } ?: return
      if (binding !is IrBinding.InjectedClassBinding<*> && binding !is IrBinding.MembersInjected) {
        return
      }

      val scope = binding.scope
      if (scope != null && parentContext?.containsScope(scope) == true) {
        return
      }

      path.push(request, binding)
    }

    descend(request)
    while (true) {
      val key = path.next() ?: break
      if (key in currentBindings || key in checkedExpansions) {
        continue
      }

      if (key.hasProvider() || key.hasStarArgument) {
        continue
      }

      val child = key.classRequest() ?: continue
      val grows =
        path.grows(child) { dependency ->
          // A provider can stop the next trip just after the key crosses the limit.
          dependency.classId in providerClasses && child.substitute(dependency).hasProvider()
        }
      if (grows) {
        return child.type.rawType().classId
      }

      descend(child)
    }

    // A failed probe may leave siblings unchecked. Cache only complete walks.
    checkedExpansions += path.visited
    return null
  }

  /**
   * Records which binding first requested [key] once [resolved] has a binding for it. Population is
   * breadth-first, so the first requester is the discovery path.
   */
  private fun recordRequester(key: IrTypeKey, stack: IrBindingStack, resolved: Set<IrBinding>) {
    if (resolved.isEmpty()) {
      return
    }

    if (key in requesterKeys) {
      return
    }

    requesterKeys[key] = stack.requestingKeyFor(key)
  }

  /**
   * Returns a dependency on the ancestor graph that owns [scope], or null if no ancestor owns it. A
   * scoped binding lives in the graph that owns its scope. Marking the key there makes that graph
   * resolve and keep it.
   */
  private fun parentGraphDependencyForScope(
    key: IrTypeKey,
    scope: IrAnnotation,
  ): IrBinding.GraphDependency? {
    val parentContext = parentContext ?: return null

    val scopeInParent =
      key in parentContext ||
        // Discovered here but unused in the parents, mark it anyway so they include it
        parentContext.containsScope(scope)
    if (!scopeInParent) {
      return null
    }

    val token =
      parentContext.mark(key, scope)
        ?: reportCompilerBug("Parent context has no owner for scoped key $key")

    return createParentGraphDependency(key, token)
  }

  /**
   * Resolves [contextKey] through the generic candidates indexed under its raw class and qualifier.
   * Returns null when none match, so class lookup runs next.
   *
   * The most specific match wins. When none is most specific, the key is recorded as ambiguous and
   * the first match is used, so the graph doesn't also report a missing binding for it. The result
   * is an ordinary binding registered under the requested key, so later lookups reuse it.
   *
   * An inherited scoped candidate whose scope an ancestor owns resolves to a dependency on that
   * ancestor. The ancestor derives the binding itself, like it does for a scoped `@Inject` class.
   *
   * A derivation that keeps growing the key or passes [MAX_DERIVED_BINDING_DEPTH] is recorded in
   * [divergentDerivedBindings]. The result is then empty, so class lookup doesn't run for the key.
   *
   * Dynamic candidates that match replace the other matches. With [onlyDynamic], this returns null
   * unless a dynamic candidate matches.
   */
  context(context: IrMetroContext)
  private fun deriveBinding(
    contextKey: IrContextualTypeKey,
    stack: IrBindingStack,
    onlyDynamic: Boolean,
  ): Set<IrBinding>? {
    // Most graphs have no generic candidates, so they skip everything below.
    if (hasNoGenericBindingCandidates) {
      return null
    }

    val key = contextKey.typeKey

    // A key whose derivation was already rejected stays rejected.
    if (key in divergentDerivedBindings) {
      return emptySet()
    }

    // A skipped direct map binding falls through to here, but its key is already taken.
    if (key in bindingsCache) {
      return null
    }

    // Candidates are indexed by raw class, so a key without a class can't match one.
    val classId = key.classId ?: return null
    val candidates = genericBindingCandidatesFor(classId, key.qualifier)
    if (candidates.isEmpty()) {
      return null
    }

    // Keep the candidates whose return type matches the key and whose bounds hold.
    val allMatches = candidates.mapNotNull { candidate ->
      val typeArguments = candidate.inferTypeArguments(key) ?: return@mapNotNull null
      DerivedBinding(key, candidate, typeArguments)
    }

    // Only dynamic graphs have dynamic candidates, so other graphs skip this filter.
    val dynamicMatches =
      if (hasDynamicGenericBindingCandidates) {
        allMatches.filter { it.candidate.isDynamic }
      } else {
        emptyList()
      }

    if (onlyDynamic && dynamicMatches.isEmpty()) {
      return null
    }

    // Dynamic matches replace the others, so only they compete.
    val matches = dynamicMatches.ifEmpty { allMatches }
    captureDynamicallyReplacedCandidates(contextKey, stack, allMatches, dynamicMatches)

    val selection =
      selectMostSpecificCandidate(
        candidates = matches,
        patternOf = { it.candidate.patternIdentity },
        isVariableOf = { match, typeParameter -> match.candidate.isVariable(typeParameter) },
      )

    val selected =
      when (selection) {
        // Nothing matched, so the class lookup runs next.
        DerivedCandidateSelection.None -> return null

        is DerivedCandidateSelection.Single -> selection.candidate

        is DerivedCandidateSelection.MostSpecific -> {
          // Record the overlap for the report that `derivedBindingOverlapSeverity` turns on.
          overlappingDerivedBindings[key] =
            DerivedBindingConflict(selection.winner.candidate, matches.map { it.candidate })

          selection.winner
        }

        is DerivedCandidateSelection.Ambiguous -> {
          // Use the first match so the graph reports the ambiguity without a missing binding too.
          val first = selection.candidates.first()
          val matchedCandidates = matches.map { it.candidate }

          ambiguousDerivedBindings[key] = DerivedBindingConflict(first.candidate, matchedCandidates)
          usedGenericBindingCandidates += matchedCandidates

          first
        }
      }

    // Remember the candidate so a graph with derived bindings disabled can name what it used.
    usedGenericBindingCandidates += selected.candidate

    // Apply the inferred type arguments to get an ordinary binding with a concrete key.
    val binding = selected.candidate.bindingFor(selected.typeArguments)
    if (binding.typeKey != key) {
      reportCompilerBug(
        "Derived binding from ${selected.candidate.function.name} has key ${binding.typeKey} " +
          "but was requested as $key",
      )
    }

    val conflicts =
      captureDerivedCandidateDecisions(contextKey, stack, selection, selected, binding)

    // An inherited scoped binding lives in the ancestor that owns its scope.
    val scope = binding.scope
    val isInheritedScoped = scope != null && !selected.candidate.isLocallyDeclared

    if (isInheritedScoped) {
      val parentBinding = parentGraphDependencyForScope(key, scope)

      if (parentBinding != null) {
        decisionCapture?.selected(
          contextKey,
          stack,
          binding,
          conflicts = conflicts,
          ownerGraph = parentBinding.token?.ownerGraphKey,
          resolvedBinding = parentBinding,
        )

        return setOf(parentBinding)
      }
    }

    // Stop here if this derivation keeps growing its key or its chain is too deep.
    val rejection = checkDerivationChain(key, selected, stack)

    if (rejection != null) {
      divergentDerivedBindings[key] = rejection
      decisionCapture?.missing(contextKey, stack)

      return emptySet()
    }

    // Register the binding under its key so later lookups find it as a registered binding.
    putBinding(binding, isLocallyDeclared = selected.candidate.isLocallyDeclared)
    derivedBindings[key] = selected
    decisionCapture?.selected(contextKey, stack, binding, conflicts)

    return setOf(binding)
  }

  /**
   * Records each match that a dynamic match replaced in the explanation report. Does nothing when
   * no match is dynamic or nothing captures decisions.
   */
  private fun captureDynamicallyReplacedCandidates(
    contextKey: IrContextualTypeKey,
    stack: IrBindingStack,
    allMatches: List<DerivedBinding>,
    dynamicMatches: List<DerivedBinding>,
  ) {
    val capture = decisionCapture ?: return

    if (dynamicMatches.isEmpty()) {
      return
    }

    val dynamicFunctions = dynamicMatches.map { it.candidate.function }

    for (match in allMatches) {
      if (match.candidate.isDynamic) {
        continue
      }

      capture.rejected(
        request = contextKey,
        stack = stack,
        key = contextKey.typeKey,
        declaration = match.candidate.function,
        reason = BindingReason.DYNAMIC_REPLACEMENT,
        relatedDeclarations = dynamicFunctions,
      )
    }
  }

  /**
   * Records the other generic candidates that matched [contextKey] in the explanation report. When
   * one candidate was most specific, each other match is rejected as less specific. When none was,
   * every match is returned as a conflict, like duplicate exact bindings. Returns null when there
   * are no conflicts or nothing captures decisions.
   */
  context(context: IrMetroContext)
  private fun captureDerivedCandidateDecisions(
    contextKey: IrContextualTypeKey,
    stack: IrBindingStack,
    selection: DerivedCandidateSelection<DerivedBinding>,
    selected: DerivedBinding,
    binding: IrBinding,
  ): List<IrBinding>? {
    val capture = decisionCapture ?: return null

    return when (selection) {
      // With one match or none, there's no other candidate to record.
      DerivedCandidateSelection.None,
      is DerivedCandidateSelection.Single -> null

      is DerivedCandidateSelection.MostSpecific -> {
        // Each other match lost to the winner.
        for (match in selection.others) {
          capture.rejected(
            request = contextKey,
            stack = stack,
            key = contextKey.typeKey,
            declaration = match.candidate.function,
            reason = BindingReason.LESS_SPECIFIC,
            relatedDeclarations = listOf(selected.candidate.function),
          )
        }

        null
      }

      is DerivedCandidateSelection.Ambiguous -> {
        // Build each other match's binding so the report can list them all as conflicts.
        selection.candidates.map { match ->
          if (match === selected) {
            binding
          } else {
            match.candidate.bindingFor(match.typeArguments)
          }
        }
      }
    }
  }

  /**
   * Walks the requester links up from [key] and returns why deriving [key] through [selected] must
   * stop, or null if it can go ahead.
   *
   * It diverges when an earlier key on the chain came from the same generic function and
   * [isDivergentDerivation] says [key] grew from it. It passes the depth limit when the chain would
   * hold more than [MAX_DERIVED_BINDING_DEPTH] derived bindings.
   */
  private fun checkDerivationChain(
    key: IrTypeKey,
    selected: DerivedBinding,
    stack: IrBindingStack,
  ): DivergentDerivedBinding? {
    // Derived bindings on the chain, nearest requester first.
    val derivedOnChain = mutableListOf<DerivedBinding>()
    val visited = mutableSetOf(key)

    // Start at this key's requester and follow the recorded links up to a root.
    var requester = stack.requestingKeyFor(key)

    while (requester != null) {
      if (!visited.add(requester)) {
        reportCompilerBug("Requester links loop at $requester while deriving $key")
      }

      derivedBindings[requester]?.let(derivedOnChain::add)
      requester = requesterKeys[requester]
    }

    // Only keys the same function derived can show that it keeps growing its key.
    val function = selected.candidate.function
    val earlierFromSameFunction =
      derivedOnChain.filter { it.candidate.function == function }.asReversed()

    val isDivergent =
      isDivergentDerivation(
        newKey = key.identity.type,
        earlierKeysFromSameProvider = earlierFromSameFunction.map { it.key.identity.type },
      )

    if (isDivergent) {
      return DivergentDerivedBinding(
        key = key,
        candidate = selected.candidate,
        chain = earlierFromSameFunction.map { it.key } + key,
        reason = DivergentDerivedBinding.Reason.GROWING_KEY,
      )
    }

    // The new binding counts toward the chain's depth too.
    val depth = derivedOnChain.size + 1
    if (depth > MAX_DERIVED_BINDING_DEPTH) {
      return DivergentDerivedBinding(
        key = key,
        candidate = selected.candidate,
        chain = derivedOnChain.asReversed().map { it.key } + key,
        reason = DivergentDerivedBinding.Reason.DEPTH_LIMIT,
      )
    }

    return null
  }

  internal fun createExplicitConstructorInjectedBinding(
    bindsCallable: BindsCallable,
  ): IrBinding.ConstructorInjected =
    context(metroContext) {
      val key = bindsCallable.typeKey
      val irClass = key.type.rawType()
      val classFactory =
        findClassFactory(irClass)
          ?: reportCompilerBug(
            "Parameter-less @Binds target ${key.render(short = false)} was not validated before binding graph generation.",
          )

      trackFunctionCall(sourceGraph, classFactory.function)
      trackClassLookup(sourceGraph, classFactory.factoryClass)

      val remapper = irClass.cachedDeepRemapperFor(key.type)
      val injectedMembers =
        irClass.computeMembersInjectorBindings(remapper).mapToSet { binding ->
          binding.contextualTypeKey
        }

      IrBinding.ConstructorInjected(
        type = irClass,
        classFactory = classFactory.remapTypes(remapper),
        annotations = irClass.metroAnnotations(metroContext.metroSymbols.classIds),
        typeKey = key,
        injectedMembers = injectedMembers,
        explicitBinding = bindsCallable,
      )
    }

  /**
   * Returns an alias from [binding]'s key to the key that already holds its class in this graph.
   * Returns null when [binding] holds the class itself.
   *
   * A scoped class has one instance in a graph. A class with a qualifier resolves requests with and
   * without it, so two keys can reach the class. The first key keeps the binding. The second key
   * reads it.
   */
  private fun aliasToScopedClassKey(binding: IrBinding.ConstructorInjected): IrBinding.Alias? {
    // A class without a qualifier resolves one key.
    val hasOneKey = binding.annotations.qualifier == null
    if (binding.scope == null || hasOneKey) {
      return null
    }

    val key = binding.typeKey
    val unqualifiedKey = key.copy(qualifier = null)
    val firstKey =
      scopedClassKeys.getOrPut(unqualifiedKey) {
        // A parameter-less `@Binds` already registered the class under its unqualified key.
        val declared = bindingsCache[unqualifiedKey] as? IrBinding.ConstructorInjected
        if (declared?.type == binding.type) {
          unqualifiedKey
        } else {
          key
        }
      }
    if (firstKey == key) {
      return null
    }

    return IrBinding.Alias(
      typeKey = key,
      aliasedType = firstKey,
      bindsCallable = null,
      parameters = Parameters.empty(),
    )
  }

  private fun createParentGraphDependency(
    key: IrTypeKey,
    token: ParentContext.Token,
  ): IrBinding.GraphDependency {
    // The token already identifies the owning ancestor, including its generic graph arguments.
    val cacheKey = ParentGraphDepKey(token.ownerGraphKey, key)
    return parentGraphDepCache.getOrPut(cacheKey) {
      IrBinding.GraphDependency(
        ownerKey = token.ownerGraphKey,
        graph = sourceGraph,
        token = token,
        typeKey = key,
      )
    }
  }

  context(context: IrMetroContext)
  private fun hydrateMemberInjectionAncestors(key: IrTypeKey): Set<IrBinding.MembersInjected> {
    // A MembersInjector<*> needs an explicit binding because there's no target class to inject.
    val targetType = key.type.requireSimpleType().arguments.first().typeOrNull ?: return emptySet()
    val targetClass = targetType.rawType()
    val remapper = targetClass.cachedDeepRemapperFor(targetType)
    val bindings = targetClass.computeMembersInjectorBindings(remapper)

    // Check if we have a binding for this exact key (cached by computeMembersInjectorBindings)
    if (key in bindingsCache) {
      return bindings
    }

    // No exact match - this happens with wildcard types like Base<*>
    // Check if there's a registered injector function for this key
    val injectorInfo = registeredInjectorFunctions[key] ?: return bindings

    if (bindings.isEmpty()) {
      // No member injectors exist, create a minimal binding for the injector function
      val binding =
        IrBinding.MembersInjected(
          IrContextualTypeKey(key),
          parameters = Parameters.empty().withCallableId(injectorInfo.callableId),
          reportableDeclaration = injectorInfo.function,
          function = injectorInfo.function,
          isFromInjectorFunction = true,
          targetClassId = targetClass.classIdOrFail,
          supertypeMembersInjectorKeys = emptyList(),
          supertypeDependencies = emptySet(),
        )

      putBindingInner(binding)
      return bindings + binding
    }

    // Use the most derived binding's data but with the wildcard lookup key
    val mostDerivedBinding = bindings.removeLast()
    val supertypeKeys = bindings.map { it.contextualTypeKey }

    val binding =
      IrBinding.MembersInjected(
        IrContextualTypeKey(key),
        parameters = mostDerivedBinding.parameters.withCallableId(injectorInfo.callableId),
        reportableDeclaration = injectorInfo.function,
        function = injectorInfo.function,
        isFromInjectorFunction = true,
        targetClassId = targetClass.classIdOrFail,
        supertypeMembersInjectorKeys = supertypeKeys,
        supertypeDependencies = mostDerivedBinding.supertypeDependencies,
      )
    putBindingInner(binding)
    return bindings + binding
  }

  context(context: IrMetroContext)
  private fun lookupClassBinding(
    contextKey: IrContextualTypeKey,
    currentBindings: ScatterMap<IrTypeKey, IrBinding>,
    stack: IrBindingStack,
  ): Set<IrBinding> {
    val cacheKey = ClassBindingKey(contextKey, contextKey.hasDefault)
    return classBindingsCache.getOrPut(cacheKey) {
      val key = contextKey.typeKey
      val irClass = key.type.rawType()

      // A `MembersInjector<T>` request resolves through the member injectors of `T`.
      if (irClass.classId == context.metroSymbols.metroMembersInjector.owner.classId) {
        return@getOrPut hydrateMemberInjectionAncestors(key)
      }

      val classAnnotations = irClass.metroAnnotations(context.metroSymbols.classIds)

      val requestQualifier = key.qualifier
      val isQualifiedRequest = requestQualifier != null

      // The class can gain or lose a binding even when the graph currently uses the default.
      // An object can also become a class, invalidating the graph's reference to its instance.
      if (contextKey.hasDefault || irClass.isObject) {
        irClass.classId?.let { trackClassLookup(sourceGraph, it) }
      }

      if (contextKey.hasDefault && requestQualifier != null) {
        trackAnnotationDefaults(sourceGraph, requestQualifier)
        classAnnotations.qualifier?.let { trackAnnotationDefaults(sourceGraph, it) }

        // Keep the file link when a class lookup could miss a change to @Named's value.
        if (irClass.classId == null || !context.icCapabilities.canTrackJvmClassAnnotations) {
          linkDeclarationsInCompilation(irClass, sourceGraph)
        }
      }

      // A class only satisfies a qualified key when it carries that same qualifier.
      val qualifierMatches = requestQualifier == classAnnotations.qualifier
      if (isQualifiedRequest && !qualifierMatches) {
        if (contextKey.hasDefault) {
          return@getOrPut setOf(IrBinding.Absent(key))
        }
        return@getOrPut emptySet()
      }

      if (irClass.isObject) {
        irClass.declarationMirrorFunctionOrNull()?.let {
          // We don't actually call this function but it stores information about qualifier/scope
          // annotations, so reference it here so IC triggers
          trackFunctionCall(sourceGraph, it)
        }
        return@getOrPut setOf(IrBinding.ObjectClass(irClass, classAnnotations, key))
      }

      val bindings = mutableSetOf<IrBinding>()
      val remapper by irLazy { irClass.cachedDeepRemapperFor(key.type) }

      // Compute all member injector bindings (needed for injectedMembers field)
      // Only add new bindings (not in currentBindings) to the graph to avoid duplicates
      val membersInjectBindings = irLazy {
        irClass.computeMembersInjectorBindings(remapper).also { allBindings ->
          bindings += allBindings.filterNot { it.typeKey in currentBindings }
        }
      }

      val classFactory = findClassFactory(irClass)
      if (classFactory != null) {
        // We don't actually call this function but it stores information about qualifier/scope
        // annotations, so reference it here so IC triggers
        trackFunctionCall(sourceGraph, classFactory.function)

        // A star has no type to substitute for the class's type parameter, so Metro can't call
        // the constructor. The missing binding report explains this.
        if (key.hasStarArgument) {
          if (contextKey.hasDefault) {
            return@getOrPut setOf(IrBinding.Absent(key))
          }
          return@getOrPut emptySet()
        }

        val mappedFactory = classFactory.remapTypes(remapper)

        // Not sure this can ever happen but report a detailed error in case.
        if (
          irClass.typeParameters.isNotEmpty() &&
            (key.type as? IrSimpleType)?.arguments.isNullOrEmpty()
        ) {
          val diagnostic =
            MetroDiagnostic(
              id = MetroDiagnosticId.GENERIC,
              severity = MetroSeverity.ERROR,
              title =
                buildText {
                  append("Class factory for type ")
                  append(key.toText())
                  append(" has type parameters but no type arguments provided at calling site")
                },
              sections = listOfNotNull(stack.toTraceSection()),
            )
          context.reportCompat(
            irClass,
            context.metroDiagnostics.METRO_ERROR,
            context.render(diagnostic).padForConsole(),
          )
          return@getOrPut emptySet()
        }

        // The cache only holds bindings with no type substitution.
        val binding =
          bindingLookupCache.getOrPutConstructorInjected(
            key.takeIf { remapper == NOOP_TYPE_REMAPPER },
          ) {
            IrBinding.ConstructorInjected(
              type = irClass,
              classFactory = mappedFactory,
              annotations = classAnnotations,
              typeKey = key,
              injectedMembers =
                membersInjectBindings.value.mapToSet { binding -> binding.contextualTypeKey },
            )
          }

        // A scoped class requested under a second key reads the first key's binding.
        val scopedClassAlias = aliasToScopedClassKey(binding)
        if (scopedClassAlias != null) {
          bindings += scopedClassAlias
        } else {
          bindings += binding
        }

        // Older Kotlin versions can miss annotation changes on the factory mirror.
        if (!contextKey.hasDefault) {
          trackClassLookup(sourceGraph, irClass)
        }

        if (binding.hasStableLocalFactory()) {
          // Keep the factory in the classpath snapshot in case its owner moves to a dependency.
          // Name it explicitly because resolving a fake override can lead to Provider.invoke.
          val invoke = CallableId(classFactory.factoryClass.classIdOrFail, MetroIds.Names.invoke)
          trackCallableLookup(sourceGraph, invoke)
        } else {
          // A factory from another compilation can change between an object and a class.
          trackClassLookup(sourceGraph, classFactory.factoryClass)
        }
      } else if (classAnnotations.isAssistedFactory) {
        val function = irClass.singleAbstractFunction().asMemberOf(key.type)

        // Get the target assisted-inject class from the function's return type
        val targetType = function.returnType
        val targetClass = targetType.rawType()
        val targetClassFactory =
          findClassFactory(targetClass)
            ?: run {
              val message =
                "AssistedFactory ${irClass.classId} targets ${targetClass.classId} but no " +
                  "@AssistedInject constructor was found"
              context.reportCompat(irClass, context.metroDiagnostics.METRO_ERROR, message)
              return@getOrPut emptySet()
            }

        // Record lookups of the target's generated factory class and function in case its
        // constructor params change.
        trackClassLookup(sourceGraph, targetClassFactory.factoryClass)
        trackFunctionCall(sourceGraph, targetClassFactory.function)

        val targetKey = IrTypeKey(targetType)
        val targetAnnotations = targetClass.metroAnnotations(context.metroSymbols.classIds)
        val targetRemapper = targetClass.cachedDeepRemapperFor(targetType)

        // Create the target's ConstructorInjected binding (NOT added to graph). Its @Inject members
        // are tracked so the assisted factory depends on them: the generated factory injects them
        // after construction, and graph validation can reject suspend member deps (which cannot be
        // awaited during member injection).
        val targetBinding =
          bindingLookupCache.getOrPutConstructorInjected(
            targetKey.takeIf { targetRemapper == NOOP_TYPE_REMAPPER },
          ) {
            IrBinding.ConstructorInjected(
              type = targetClass,
              classFactory = targetClassFactory.remapTypes(targetRemapper),
              annotations = targetAnnotations,
              typeKey = targetKey,
              injectedMembers =
                targetClass.computeMembersInjectorBindings(targetRemapper).mapToSet {
                  it.contextualTypeKey
                },
            )
          }

        // Wrap target's dependencies in Provider for proper cycle detection
        val wrappedDependencies = targetBinding.dependencies.map { dep -> dep.wrapInProvider() }

        bindings +=
          bindingLookupCache.getOrPutAssistedFactory(
            key.takeIf { remapper == NOOP_TYPE_REMAPPER },
          ) {
            IrBinding.AssistedFactory(
              type = irClass,
              targetBinding = targetBinding,
              function = function,
              annotations = classAnnotations,
              typeKey = key,
              parameters = function.parameters(),
              dependencies = wrappedDependencies,
            )
          }
      } else if (contextKey.hasDefault) {
        // The requesting parameter has a default value, so it can go without a binding.
        bindings += IrBinding.Absent(key)
      } else {
        // A regular class that's neither injected nor assisted still gets its member injections
        // initialized, just in case.
        @Suppress("RETURN_VALUE_NOT_USED") membersInjectBindings.value
      }
      bindings
    }
  }

  // Kotlin can mark a nested class dirty before comparing signatures.
  // Ordinary local IR factories always use a class.
  // The type and creator lookups already cover changes to injection and the constructor.
  private fun IrBinding.ConstructorInjected.hasStableLocalFactory(): Boolean {
    if (!metroContext.icCapabilities.canTrackJvmClassAnnotations) {
      return false
    }

    val factory = classFactory as? ClassFactory.MetroFactory ?: return false
    if (factory.signatureCarrier != SignatureCarrier.CREATOR_FUNCTION) {
      return false
    }

    if (!canBypassFactory() || factory.factoryClass.isObject) {
      return false
    }

    if (type.fileOrNull != null) {
      return type.origin == Origins.FirstParty.DEFINED
    }

    // Both previous output and dependencies appear as external IR stubs.
    // Check the FIR origin and module for the injected class and its nested factory.
    val module = (sourceGraph.metadata as? FirMetadataSource.Class)?.fir?.moduleData ?: return false

    fun IrClass.isPreviousOutput(): Boolean {
      val fir = (this as? AbstractFir2IrLazyDeclaration<*>)?.fir ?: return false
      return fir.origin == FirDeclarationOrigin.Precompiled && fir.moduleData === module
    }

    val bothLocal = type.isPreviousOutput() && factory.factoryClass.isPreviousOutput()
    if (!bothLocal) {
      return false
    }

    // Injected function classes can have FIR-generated factories even in IR mode.
    return !type.hasAnnotation(MetroIds.ClassIds.metroInjectedFunctionClass)
  }
}

/**
 * Reuses [IrBinding.ConstructorInjected] and [IrBinding.AssistedFactory] bindings by [IrTypeKey].
 * Lookups stay on the main compiler thread. Class bindings live for the compilation. Inherited
 * graph data lives until the initial binding graphs for one root and its extensions are built.
 *
 * A binding keeps the key it was built for. A class with a qualifier resolves requests with and
 * without that qualifier, so each key gets its own binding.
 */
internal class BindingLookupCache {
  private val constructorInjectedBindings =
    MutableScatterMap<IrTypeKey, IrBinding.ConstructorInjected>()
  private val assistedFactoryBindings = MutableScatterMap<IrTypeKey, IrBinding.AssistedFactory>()
  private val rawInheritedGraphData = MutableScatterMap<IrClass, Any>()

  /** Releases inherited data before the next root starts collecting its parent bindings. */
  fun clearGraphTree() {
    rawInheritedGraphData.clear()
  }

  /** Returns the binding cached for [key] or computes and caches it. If null, just computes. */
  fun getOrPutConstructorInjected(
    key: IrTypeKey?,
    compute: () -> IrBinding.ConstructorInjected,
  ): IrBinding.ConstructorInjected =
    if (key != null) {
      constructorInjectedBindings.getOrPut(key, compute)
    } else {
      compute()
    }

  /** Returns the binding cached for [key] or computes and caches it. If null, just computes. */
  fun getOrPutAssistedFactory(
    key: IrTypeKey?,
    compute: () -> IrBinding.AssistedFactory,
  ): IrBinding.AssistedFactory =
    if (key != null) {
      assistedFactoryBindings.getOrPut(key, compute)
    } else {
      compute()
    }

  /**
   * Cached unfiltered parent-aggregated graph data for child graphs sharing a parent. The opaque
   * `Any` value is materialised by [BindingGraphGenerator] to avoid leaking that internal type.
   */
  fun <T : Any> getOrPutRawInheritedGraphData(parentSourceGraph: IrClass, compute: () -> T): T {
    @Suppress("UNCHECKED_CAST")
    return rawInheritedGraphData.getOrPut(parentSourceGraph, compute) as T
  }
}

/**
 * How the derived stage resolved [key]. [typeArguments] were inferred for [candidate]'s function
 * type parameters, in declaration order.
 */
internal class DerivedBinding(
  val key: IrTypeKey,
  val candidate: GenericBindingCandidate,
  val typeArguments: List<IrType>,
)

/**
 * A key the derived stage rejected. [candidate] is the generic candidate it selected for [key].
 * [chain] ends with [key]. For [Reason.GROWING_KEY] it lists the keys [candidate] derived on the
 * chain, oldest first. For [Reason.DEPTH_LIMIT] it lists every derived key on the chain, oldest
 * first.
 */
internal class DivergentDerivedBinding(
  val key: IrTypeKey,
  val candidate: GenericBindingCandidate,
  val chain: List<IrTypeKey>,
  val reason: Reason,
) {
  enum class Reason {
    /** The same generic function kept requesting a larger key. */
    GROWING_KEY,
    /** The chain would hold more than [MAX_DERIVED_BINDING_DEPTH] derived bindings. */
    DEPTH_LIMIT,
  }
}

/** A generic [candidate] whose return type matches a key but whose [bound] rejects the match. */
internal class BoundRejectedCandidate(
  val candidate: GenericBindingCandidate,
  val bound: GenericBindingCandidate.UnsatisfiedBound,
)

/**
 * Several generic candidates matched one key. [selected] is the one the graph uses. [candidates]
 * are all the matches, including [selected], in registration order.
 */
internal class DerivedBindingConflict(
  val selected: GenericBindingCandidate,
  val candidates: List<GenericBindingCandidate>,
)

/**
 * A `Set` or `Map` [key] with a whole-collection binding and contributions or a `@Multibinds`
 * [declaration]. [parentContributionCount] counts scoped contributions only a parent can locate.
 */
internal class MultibindingConflict(
  val key: IrTypeKey,
  val directBindings: List<IrBinding>,
  val contributions: List<IrBinding>,
  val parentContributionCount: Int,
  val declaration: IrBinding.Multibinding?,
)

/** Returns the closer of two graph levels. An unknown level wins, so it's never replaced. */
private fun closerDepth(first: Int?, second: Int?): Int? {
  if (first == null || second == null) {
    return null
  }

  return minOf(first, second)
}
