// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import androidx.collection.ScatterMap
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.diagnostics.DiagnosticBatch
import dev.zacsweers.metro.compiler.diagnostics.DiagnosticSection
import dev.zacsweers.metro.compiler.diagnostics.LocatedItem
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnostic
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnosticId
import dev.zacsweers.metro.compiler.diagnostics.MetroSeverity
import dev.zacsweers.metro.compiler.diagnostics.Note
import dev.zacsweers.metro.compiler.diagnostics.SimilarBindingItem
import dev.zacsweers.metro.compiler.diagnostics.Style
import dev.zacsweers.metro.compiler.diagnostics.buildText
import dev.zacsweers.metro.compiler.diagnostics.factoryFor
import dev.zacsweers.metro.compiler.diagnostics.invalidAssistedBindingDiagnostic
import dev.zacsweers.metro.compiler.diagnostics.textOf
import dev.zacsweers.metro.compiler.exitProcessing
import dev.zacsweers.metro.compiler.filterToSet
import dev.zacsweers.metro.compiler.flatMapToSet
import dev.zacsweers.metro.compiler.getValue
import dev.zacsweers.metro.compiler.graph.AnalysisInput
import dev.zacsweers.metro.compiler.graph.AnalysisOutput
import dev.zacsweers.metro.compiler.graph.AssistedBindingKind
import dev.zacsweers.metro.compiler.graph.BindingGraphValidator
import dev.zacsweers.metro.compiler.graph.DerivedBindingDiagnosticMessages
import dev.zacsweers.metro.compiler.graph.DiagnosticRoutes
import dev.zacsweers.metro.compiler.graph.ErrorReporter
import dev.zacsweers.metro.compiler.graph.FinishResult
import dev.zacsweers.metro.compiler.graph.GraphAdjacency
import dev.zacsweers.metro.compiler.graph.GraphLifecyclePhase
import dev.zacsweers.metro.compiler.graph.GraphTopology
import dev.zacsweers.metro.compiler.graph.GraphValidationIssue
import dev.zacsweers.metro.compiler.graph.LocationDiagnostic
import dev.zacsweers.metro.compiler.graph.MAX_DERIVED_BINDING_DEPTH
import dev.zacsweers.metro.compiler.graph.MissingBindingHints
import dev.zacsweers.metro.compiler.graph.MultibindingKind
import dev.zacsweers.metro.compiler.graph.MutableBindingGraph
import dev.zacsweers.metro.compiler.graph.PreparedGraphSeal
import dev.zacsweers.metro.compiler.graph.SuspendDiagnosticMessages
import dev.zacsweers.metro.compiler.graph.disambiguateIncompatibleScopes
import dev.zacsweers.metro.compiler.graph.duplicateMapKeysDiagnostic
import dev.zacsweers.metro.compiler.graph.emptyMultibindingDiagnostic
import dev.zacsweers.metro.compiler.graph.incompatibleScopeDiagnostic
import dev.zacsweers.metro.compiler.graph.partitionBySCCs
import dev.zacsweers.metro.compiler.graph.putGraphRoot
import dev.zacsweers.metro.compiler.graph.toText
import dev.zacsweers.metro.compiler.graph.toTraceSection
import dev.zacsweers.metro.compiler.graph.unwrappedMapKeysNote
import dev.zacsweers.metro.compiler.graph.withEntry
import dev.zacsweers.metro.compiler.ir.DiagnosticBatcher
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrBoundTypeResolver
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrContributionData
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.ParentContext
import dev.zacsweers.metro.compiler.ir.ParentContextReader
import dev.zacsweers.metro.compiler.ir.annotationArgumentOrDefault
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.getAnnotation
import dev.zacsweers.metro.compiler.ir.graph.reporting.BindingDecisionCapture
import dev.zacsweers.metro.compiler.ir.hasErrorTypes
import dev.zacsweers.metro.compiler.ir.implements
import dev.zacsweers.metro.compiler.ir.injectedFunctionOrNull
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.ir.isImplicitClassKeySentinel
import dev.zacsweers.metro.compiler.ir.locationOrNull
import dev.zacsweers.metro.compiler.ir.originContextOrNull
import dev.zacsweers.metro.compiler.ir.originOrNull
import dev.zacsweers.metro.compiler.ir.overriddenSymbolsSequence
import dev.zacsweers.metro.compiler.ir.padForConsole
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.render
import dev.zacsweers.metro.compiler.ir.renderSourceLocation
import dev.zacsweers.metro.compiler.ir.reportCompat
import dev.zacsweers.metro.compiler.ir.requireMapKeyType
import dev.zacsweers.metro.compiler.ir.requireMapValueType
import dev.zacsweers.metro.compiler.ir.requireSetElementType
import dev.zacsweers.metro.compiler.ir.requireSimpleType
import dev.zacsweers.metro.compiler.ir.resolveImplicitClassKeyType
import dev.zacsweers.metro.compiler.ir.shouldUnwrapMapKeyValues
import dev.zacsweers.metro.compiler.ir.sourceGraphIfMetroGraph
import dev.zacsweers.metro.compiler.ir.toDiagnosticSpan
import dev.zacsweers.metro.compiler.ir.trackAnnotationDefaults
import dev.zacsweers.metro.compiler.ir.withPopulatedImplicitClassKey
import dev.zacsweers.metro.compiler.ir.wrapInProvider
import dev.zacsweers.metro.compiler.ir.writeDiagnostic
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.safePathString
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.isAny
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.makeNotNull
import org.jetbrains.kotlin.ir.types.makeNullable
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import org.jetbrains.kotlin.ir.util.isSubtypeOf
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.parentClassOrNull
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.StandardClassIds
import org.jetbrains.kotlin.platform.jvm.isJvm

private const val MAX_SUSPICIOUS_UNUSED_MULTIBINDINGS_TO_REPORT = 3

private typealias IrMutableBindingGraph =
  MutableBindingGraph<
    IrType,
    IrTypeKey,
    IrContextualTypeKey,
    IrBinding,
    IrBindingStack.Entry,
    IrBindingStack,
  >

private typealias IrDiagnosticRoutes =
  DiagnosticRoutes<IrType, IrTypeKey, IrContextualTypeKey, IrBindingStack.Entry>

/** Groups map contributions by the keys emitted in generated code. */
private class EffectiveMapKey(private val identity: Any) {
  override fun equals(other: Any?): Boolean = other is EffectiveMapKey && identity == other.identity

  override fun hashCode(): Int = identity.hashCode()
}

/** Class literals erase generic arguments. JVM array classes retain their component classes. */
private data class MapClassKey(val classId: ClassId, val arrayComponent: MapClassKey? = null)

internal data class ChildGraphScopeInfo(
  val graphName: String,
  val directlyProvidedKeys: Set<IrTypeKey>,
  val reachableKeys: Set<IrTypeKey>,
  val scopeNames: Set<ClassId>,
)

internal class IrBindingGraph(
  metroContext: IrMetroContext,
  private val node: GraphNode.Local,
  private val newBindingStack: () -> IrBindingStack,
  bindingLookup: BindingLookup,
  private val contributionData: IrContributionData,
  private val boundTypeResolver: IrBoundTypeResolver,
  /** Report data outlives the lookup caches released after sealing. */
  internal val decisionCapture: BindingDecisionCapture? = null,
) : IrMetroContext by metroContext, ErrorReporter<IrBinding, IrBindingStack> {
  private var hasErrors = false

  /**
   * Type keys whose bindings transitively require a suspend context. Populated during
   * [validateSuspendBindings]. Consumed by codegen to pick suspend-flavored shapes (SuspendProvider
   * fields, nested SuspendFactory classes, SuspendDoubleCheck, SuspendDelegateFactory).
   */
  private var transitivelySuspendKeys: Set<IrTypeKey> = emptySet()

  /** Whether reachable codegen needs APIs from the optional runtime-coroutines artifact. */
  private var requiresRuntimeCoroutines = false

  /** Empty multibindings are identified during sealing and reported after topology is available. */
  private val pendingEmptyMultibindings = mutableListOf<IrBinding.Multibinding>()

  /** Incremented whenever [realGraph] gains a binding before it is sealed. */
  private var graphGeneration = 0

  /** Caches this graph's suspend bindings for child lookups on the main compiler thread. */
  private var parentSuspendBindingAnalysis: SuspendBindingAnalysis? = null

  /** Returns true if the binding for [typeKey] transitively requires a suspend context. */
  internal fun isTransitivelySuspend(typeKey: IrTypeKey): Boolean =
    typeKey in transitivelySuspendKeys

  /**
   * Determines whether generating a binding needs a suspend context. This controls provider fields,
   * scoping with SuspendDoubleCheck and cycle breaking with SuspendDelegateFactory.
   */
  internal fun isSuspend(binding: IrBinding, key: IrContextualTypeKey): Boolean {
    // Building a map of suspend providers doesn't invoke its contributions.
    if (binding is IrBinding.Multibinding && key.isMapSuspendProvider) {
      return false
    }

    return binding.isSuspend || isTransitivelySuspend(binding.typeKey)
  }

  /** A nested implementation awaits suspend inputs directly instead of using the target factory. */
  internal fun needsSuspendImpl(factory: IrBinding.AssistedFactory): Boolean =
    factory.targetBinding.parameters.nonDispatchParameters.any { parameter ->
      !parameter.isAssisted && dependencyRequiresSuspend(parameter.contextualTypeKey)
    }

  internal fun dependencyRequiresSuspend(contextKey: IrContextualTypeKey): Boolean {
    if (!isTransitivelySuspend(contextKey.typeKey) || contextKey.isDeferrable) return false
    val binding = realGraph.bindings[contextKey.typeKey] as? IrBinding.GraphDependency
    return binding?.canPassThrough(contextKey) != true
  }

  private fun recordRuntimeCoroutinesUse(contextKey: IrContextualTypeKey) {
    if (
      metroContext.options.enableSuspendProviders && contextKey.wrappedType.containsSuspendLazy()
    ) {
      requiresRuntimeCoroutines = true
    }
  }

  /**
   * Resolves whether [typeKey] requires a suspend context before this graph is sealed. Child graph
   * extensions are validated first, so they cannot use [transitivelySuspendKeys] yet.
   */
  internal fun isTransitivelySuspendForChild(typeKey: IrTypeKey): Boolean {
    if (!metroContext.options.enableSuspendProviders) {
      return false
    }
    if (_bindingLookup == null) {
      return isTransitivelySuspend(typeKey)
    }
    val analysis =
      parentSuspendBindingAnalysis
        ?: SuspendBindingAnalysis(
            findBinding = { key, requester ->
              findBinding(key, allowLookup = true, requestingKey = requester)
            },
            currentGraphGeneration = { graphGeneration },
          )
          .also { parentSuspendBindingAnalysis = it }
    return analysis.isSuspend(typeKey)
  }

  /**
   * Returns true when each request for [typeKey] gets a new instance from this graph.
   *
   * A child graph reads some bindings from this graph's instance, like a `@Binds` type whose source
   * is `@GraphPrivate`. The child can't see how this graph creates that value. When a child's
   * lifecycle callback requests one of these bindings, the child asks the graph that owns it
   * through [parentCreatesFreshInstances] and [ParentContext]. A true answer means the callback can
   * get an instance that nothing else uses, so the child reports UnscopedLifecycleParameter.
   *
   * Children are validated before this graph seals, so this can still look up bindings.
   */
  internal fun createsFreshInstancesForChild(typeKey: IrTypeKey): Boolean {
    val canLookUp = _bindingLookup != null
    val binding = findAliasTarget(typeKey, allowLookup = canLookUp) ?: return false
    return freshInstanceBindings(binding, allowLookup = canLookUp).isNotEmpty()
  }

  /** Asks the parent graph that owns [typeKey] whether each request gets a new instance. */
  internal fun parentCreatesFreshInstances(typeKey: IrTypeKey): Boolean =
    parentReader?.ownerCreatesFreshInstances(typeKey) == true

  private sealed interface PendingDiagnostic {
    val factory: KtDiagnosticFactory1<String>
    val declaration: IrDeclaration

    data class Structured(
      override val factory: KtDiagnosticFactory1<String>,
      override val declaration: IrDeclaration,
      val diagnostic: MetroDiagnostic,
    ) : PendingDiagnostic
  }

  private val pendingDiagnostics = mutableListOf<PendingDiagnostic>()

  private fun collectDiagnostic(diagnostic: MetroDiagnostic, declaration: IrDeclaration) {
    hasErrors = true
    pendingDiagnostics +=
      PendingDiagnostic.Structured(
        metroDiagnostics.factoryFor(diagnostic.id),
        declaration,
        diagnostic,
      )
  }

  override fun report(
    diagnostic: MetroDiagnostic,
    stack: IrBindingStack,
    relatedBindings: List<IrBinding>,
  ) {
    // A cycle belongs to the graph even when its trace includes navigable injection sites.
    val element =
      if (diagnostic.id == MetroDiagnosticId.DEPENDENCY_CYCLE) {
        node.reportableSourceGraphDeclaration
      } else {
        stack.lastEntryOrGraph ?: node.reportableSourceGraphDeclaration
      }
    hasErrors = true
    if (element is IrDeclaration) {
      // For missing bindings the anchor is the interesting injection/request site — carry its
      // source span so rich console mode draws a frame for it. Other codes anchor at the graph
      // declaration, where a frame adds noise rather than signal.
      val enriched =
        if (diagnostic.primarySpan == null && diagnostic.id == MetroDiagnosticId.MISSING_BINDING) {
          diagnostic.copy(primarySpan = element.toDiagnosticSpan())
        } else {
          diagnostic
        }
      pendingDiagnostics +=
        PendingDiagnostic.Structured(metroDiagnostics.factoryFor(enriched.id), element, enriched)
    } else {
      // Rare non-declaration anchor — report immediately (no batch passes to share with).
      val prepared = DiagnosticBatch.prepare(listOf(diagnostic)).single()
      with(compatContext) {
        diagnosticReporter.reportAt(
          element,
          node.metroGraphOrFail.file,
          metroDiagnostics.factoryFor(diagnostic.id),
          diagnosticRenderer.render(prepared.diagnostic, prepared.renderContext).padForConsole(),
        )
      }
    }
  }

  /**
   * Flushes collected diagnostics through a [DiagnosticBatcher], one report per factory and
   * declaration.
   *
   * Structured diagnostics first run through [DiagnosticBatch] passes (type-name disambiguation,
   * trace dedup) before rendering with the context's configured console mode.
   */
  private fun flush() {
    if (pendingDiagnostics.isEmpty()) return
    val structured = pendingDiagnostics.filterIsInstance<PendingDiagnostic.Structured>()
    val prepared = DiagnosticBatch.prepare(structured.map { it.diagnostic })
    val renderedStructured =
      structured
        .zip(prepared)
        .associateBy(
          keySelector = { [pending, _] -> pending },
          valueTransform = { [_, prep] ->
            metroContext.diagnosticRenderer.render(prep.diagnostic, prep.renderContext)
          },
        )

    val batcher = DiagnosticBatcher()
    for (pending in pendingDiagnostics) {
      val rendered =
        when (pending) {
          is PendingDiagnostic.Structured -> renderedStructured.getValue(pending)
        }
      batcher.add(pending.factory, sequenceOf(pending.declaration), rendered)
    }
    batcher.flush()
    pendingDiagnostics.clear()
  }

  private var _bindingLookup: BindingLookup? = bindingLookup
    set(value) {
      if (value != null) {
        field = value
        return
      }
      field?.clear()
      parentSuspendBindingAnalysis = null
      field = null
    }

  private val bindingLookup
    get() =
      _bindingLookup ?: reportCompilerBug("Tried to access bindingLookup after it's been cleared!")

  /** The parent graph's context, or null for a root graph. */
  private val parentReader: ParentContextReader? = bindingLookup.parentContext

  private val realGraph =
    IrMutableBindingGraph(
      newBindingStack = newBindingStack,
      newBindingStackEntry = { contextKey, callingBinding, roots ->
        if (callingBinding == null) {
          roots.getValue(contextKey)
        } else {
          val entry = bindingStackEntryForDependency(callingBinding, contextKey, contextKey.typeKey)

          // Derived bindings walk requester links, so only graphs with generic candidates need
          // them.
          val hasGenericCandidates = _bindingLookup?.hasNoGenericBindingCandidates == false
          if (hasGenericCandidates) {
            entry.withRequestingKey(callingBinding.typeKey)
          } else {
            entry
          }
        }
      },
      computeBindings = { contextKey, currentBindings, stack ->
        this.bindingLookup.lookup(
          contextKey,
          currentBindings,
          stack,
          onMultibindingConflict = { conflict -> reportMultibindingConflict(conflict, stack) },
        ) { key, bindings ->
          reportDuplicateBindings(key, bindings, stack)
        }
      },
      errorReporter = this,
      missingBindingDiagnosticDetails = ::missingBindingHints,
      findSuspendCycleKey = ::findSuspendCycleKey,
      bindingLocationDiagnostic = { it.renderLocationDiagnostic(short = true) },
      onExistingBinding = decisionCapture?.let { capture -> capture::reused },
      onDependencyResolved = if (parentReader != null) ::recordParentReadCandidate else null,
      onSortedKey = if (parentReader != null) ::recordAncestorBuild else null,
      // Rejected derivations get their own report in validateBindings.
      reportsMissingKeyElsewhere = { key ->
        _bindingLookup?.divergentDerivedBindings?.containsKey(key) == true ||
          _bindingLookup?.expandingClassBindings?.containsKey(key) == true
      },
    )

  /** This graph's reads grouped by dependency and the bindings that consume it. */
  private val parentReadCandidates = mutableMapOf<IrContextualTypeKey, MutableSet<IrTypeKey?>>()

  // A child can reuse a run of parent contributions even when the complete collection differs.
  private val collectionRequests = mutableSetOf<IrContextualTypeKey>()

  fun requestsCollection(key: IrContextualTypeKey): Boolean = key in collectionRequests

  /** How many ancestors in a row declare each binding the same way, cached by key. */
  private val sharedDepths = mutableMapOf<IrTypeKey, Int>()

  /**
   * Bindings at least the nearest parent could build the same way, including their dependencies.
   */
  private val ancestorBuilds = mutableMapOf<IrTypeKey, AncestorBuild>()

  /** True when the parent can supply this binding with the same dependencies. */
  fun canBuildInParent(key: IrTypeKey): Boolean = key in ancestorBuilds

  // TODO hoist accessors up and visit in seal?
  private val accessors = mutableMapOf<IrContextualTypeKey, IrBindingStack.Entry>()
  private val lifecycleRoots = mutableMapOf<IrContextualTypeKey, IrBindingStack.Entry>()
  private val inheritedAccessorRoots = mutableListOf<GraphAccessor>()
  private val injectors = mutableMapOf<IrContextualTypeKey, IrBindingStack.Entry>()
  /** Provider-wrapped target dependencies requested by implicit assisted factory members. */
  private val implicitAssistedFactoryRoots =
    mutableMapOf<IrContextualTypeKey, IrBindingStack.Entry>()
  /** Implicit assisted factory members and their targets, in registration order. */
  private val implicitAssistedFactoryTargets =
    mutableMapOf<ImplicitAssistedFactoryMember, IrBinding.ConstructorInjected>()
  private val extraKeeps = mutableMapOf<IrContextualTypeKey, IrBindingStack.Entry>()
  /**
   * Context keys that child graphs need from this parent. Used to ensure these bindings are
   * reachable during seal() and to inform BindingPropertyCollector about child usage.
   */
  private val reservedContextKeys = mutableSetOf<IrContextualTypeKey>()

  /** Each direct child records its consumers once per binding. */
  private val sharedReads = mutableMapOf<IrTypeKey, ChildBindingReads>()

  // Thin immutable view over the internal bindings
  fun bindingsSnapshot(): ScatterMap<IrTypeKey, IrBinding> = realGraph.bindings

  fun keeps(): Set<IrContextualTypeKey> = buildSet {
    addAll(extraKeeps.keys)
    for ([key, reads] in sharedReads) {
      if (reads.childCount > 1) {
        add(IrContextualTypeKey(key))
      }
    }
  }

  fun inheritedAccessors(): List<GraphAccessor> = inheritedAccessorRoots

  fun addAccessor(accessor: GraphAccessor, entry: IrBindingStack.Entry) {
    val key = accessor.contextKey
    recordRuntimeCoroutinesUse(key)
    accessors.putGraphRoot(key, entry)
    if (accessor.declaringGraph != null) {
      inheritedAccessorRoots.add(accessor)
    }
  }

  /**
   * Adds a callback parameter as a graph root. Errors point at the parameter. Callbacks that
   * request the same key share one root.
   */
  fun addLifecycleRoot(callback: LifecycleCallback, parameter: LifecycleParameter) {
    recordRuntimeCoroutinesUse(parameter.key)
    lifecycleRoots.putGraphRoot(
      parameter.key,
      IrBindingStack.Entry.lifecycleParameterAt(callback, parameter),
    )
  }

  /** Keys requested outside graph close. Keeps include the keys child graphs read from here. */
  internal fun rootsOutsideClose(): List<IrTypeKey> = buildList {
    accessors.keys.mapTo(this) { it.typeKey }
    injectors.keys.mapTo(this) { it.typeKey }
    implicitAssistedFactoryRoots.keys.mapTo(this) { it.typeKey }
    keeps().mapTo(this) { it.typeKey }
    for (callback in node.lifecycleCallbacks) {
      if (callback.phase == GraphLifecyclePhase.INIT) {
        callback.parameters.mapTo(this) { it.key.typeKey }
      }
    }
  }

  fun addInjector(key: IrContextualTypeKey, entry: IrBindingStack.Entry) {
    recordRuntimeCoroutinesUse(key)
    injectors.putGraphRoot(key, entry)
  }

  /**
   * Registers an implicit assisted factory [member] that creates [targetBinding]. The target stays
   * out of the graph, like an `@AssistedFactory` target. Each of its non-assisted dependencies
   * becomes a Provider-wrapped root, which matches what the target's factory takes.
   */
  fun addImplicitAssistedFactory(
    member: ImplicitAssistedFactoryMember,
    targetBinding: IrBinding.ConstructorInjected,
  ) {
    implicitAssistedFactoryTargets[member] = targetBinding
    val parameters = targetBinding.parameters.nonDispatchParameters.filterNot { it.isAssisted }
    for (parameter in parameters) {
      val key = parameter.contextualTypeKey.wrapInProvider()
      recordRuntimeCoroutinesUse(key)
      implicitAssistedFactoryRoots.putGraphRoot(
        key,
        IrBindingStack.Entry.implicitAssistedFactoryParameterAt(key, member, parameter.ir),
      )
    }

    for (memberKey in targetBinding.injectedMembers) {
      val key = memberKey.wrapInProvider()
      recordRuntimeCoroutinesUse(key)
      implicitAssistedFactoryRoots.putGraphRoot(
        key,
        IrBindingStack.Entry.implicitAssistedFactoryParameterAt(key, member, parameter = null),
      )
    }
  }

  /** Returns the target binding that [member] creates. */
  fun implicitAssistedFactoryTarget(
    member: ImplicitAssistedFactoryMember,
  ): IrBinding.ConstructorInjected =
    implicitAssistedFactoryTargets[member]
      ?: reportCompilerBug("No target binding registered for ${member.metroFunction}")

  /** Dependency keys of every implicit assisted factory member, wrapped in Provider. */
  fun implicitAssistedFactoryRootKeys(): Set<IrContextualTypeKey> =
    implicitAssistedFactoryRoots.keys

  fun addBinding(key: IrTypeKey, binding: IrBinding, bindingStack: IrBindingStack) {
    val previousSize = realGraph.bindings.size
    realGraph.tryPut(binding, bindingStack, key)
    if (realGraph.bindings.size != previousSize) {
      graphGeneration++
      decisionCapture?.registered(binding)
    }
  }

  /**
   * Returns true if this graph would select the same binding as [childBinding].
   *
   * A child can inherit a binding and override one of its dependencies. Reuse requires those
   * dependencies to match too.
   */
  fun declaresSameBindingAs(childBinding: IrBinding): Boolean {
    val key = childBinding.typeKey
    val registered = bindingLookup[key]
    val selected =
      when (childBinding) {
        // Constructor-injected classes and objects resolve implicitly unless a graph overrides
        // them.
        is IrBinding.ConstructorInjected -> return registered == null && !childBinding.isAssisted
        is IrBinding.ObjectClass -> return registered == null
        is IrBinding.Absent -> return findBinding(key, allowLookup = true) == null
        is IrBinding.CustomWrapper -> findBinding(key, allowLookup = true)
        is IrBinding.Multibinding -> bindingLookup.multibindings[key]
        else -> registered
      }

    val signature = selected?.signature() ?: return false
    return signature == childBinding.signature()
  }

  fun keep(key: IrContextualTypeKey, entry: IrBindingStack.Entry) {
    recordRuntimeCoroutinesUse(key)
    extraKeeps[key] = entry
  }

  /**
   * Tracks a context key as requested by a child graph. This ensures the binding is kept during
   * seal() and informs BindingPropertyCollector about child usage.
   */
  fun reserveContextKey(contextKey: IrContextualTypeKey) {
    recordRuntimeCoroutinesUse(contextKey)
    reservedContextKeys.add(contextKey)
  }

  /** Records one child's reads of a binding and the bindings that consume it. */
  fun reserveSharedRead(key: IrTypeKey, consumers: Set<IrTypeKey?>) {
    val reads = sharedReads.getOrPut(key) { ChildBindingReads() }
    reads.childCount++
    reads.consumers.addAll(consumers)
  }

  /** A child can reuse its consumer's getter if this graph builds that consumer too. */
  private fun reserveUncoveredSharedReads(reachableKeys: Set<IrTypeKey>) {
    sharedReads.entries.removeAll { [_, reads] ->
      reads.consumers.all { consumer -> consumer != null && consumer in reachableKeys }
    }
    for (key in sharedReads.keys) {
      reserveContextKey(IrContextualTypeKey(key))
    }
  }

  /** Returns all context keys reserved by child graphs. */
  fun reservedContextKeys(): Set<IrContextualTypeKey> = reservedContextKeys

  /** Checks if a specific context key is reserved by child graphs. */
  fun isContextKeyReserved(contextKey: IrContextualTypeKey): Boolean =
    contextKey in reservedContextKeys

  /**
   * Checks if any variant (provider or instance) of this type key is reserved by child graphs.
   * Provider variant is checked first since scoped bindings need Provider fields.
   */
  fun hasReservedKey(key: IrTypeKey): Boolean {
    // Check provider key first
    val providerType = metroContext.metroSymbols.metroProvider.typeWith(key.type)
    val providerKey =
      IrContextualTypeKey.create(key, isWrappedInProvider = true, rawType = providerType)
    if (providerKey in reservedContextKeys) return true

    // Check instance key
    // TODO cache these in metrocontext. Just IrTypekey -> IrContextualTypeKey
    val instanceKey = IrContextualTypeKey.create(key)
    return instanceKey in reservedContextKeys
  }

  /**
   * A child can check suspend dependencies before this graph is populated. Generic providers need
   * the same requester link here as during normal graph discovery.
   */
  fun findBinding(
    key: IrTypeKey,
    allowLookup: Boolean = false,
    requestingKey: IrTypeKey? = null,
  ): IrBinding? {
    realGraph[key]?.let {
      return it
    }
    if (!allowLookup) {
      return null
    }

    val request = IrContextualTypeKey(key)
    val stack =
      if (requestingKey != null && !bindingLookup.hasNoGenericBindingCandidates) {
        val entry = IrBindingStack.Entry.simpleTypeRef(request).withRequestingKey(requestingKey)
        newBindingStack().apply { push(entry) }
      } else {
        IrBindingStack.empty()
      }

    return bindingLookup
      .lookup(request, realGraph.bindings, stack) { _, _ ->
        // Duplicates are reported when this graph is sealed.
      }
      .firstOrNull()
  }

  /**
   * The last key of each `@Binds` alias chain, stored for every key along a resolved chain. Child
   * graphs resolve keys in this graph while they're analyzed. Those reads happen when a graph is
   * prepared or finished, and both steps run on the main compiler thread.
   */
  private val aliasTargetKeys = mutableMapOf<IrTypeKey, IrTypeKey>()

  /**
   * Returns the binding at the end of [key]'s `@Binds` alias chain. That's [key]'s own binding when
   * it isn't an alias or when it aliases itself, like a multibinding declaration does. Returns null
   * when a key in the chain has no binding.
   */
  fun findAliasTarget(key: IrTypeKey, allowLookup: Boolean = false): IrBinding? {
    val targetKey = aliasTargetKey(key, allowLookup) ?: return null
    return findBinding(targetKey, allowLookup)
  }

  private fun aliasTargetKey(key: IrTypeKey, allowLookup: Boolean): IrTypeKey? {
    aliasTargetKeys[key]?.let {
      return it
    }
    val binding = findBinding(key, allowLookup) ?: return null
    val alias = binding as? IrBinding.Alias
    val target =
      if (alias == null || alias.aliasedType == key) {
        key
      } else {
        aliasTargetKey(alias.aliasedType, allowLookup) ?: return null
      }
    aliasTargetKeys[key] = target
    return target
  }

  // For bindings we expect to already be cached
  fun requireBinding(key: IrTypeKey): IrBinding {
    return requireBinding(IrContextualTypeKey.create(key))
  }

  fun requireBinding(contextKey: IrContextualTypeKey): IrBinding {
    return realGraph[contextKey.typeKey]
      ?: if (contextKey.hasDefault) {
        IrBinding.Absent(contextKey.typeKey)
      } else {
        reportCompilerBug("No expected binding found for key $contextKey")
      }
  }

  operator fun contains(key: IrTypeKey): Boolean = key in realGraph

  /**
   * Resolves the class that [binding]'s implicit class key puts in its map.
   *
   * An inherited entry resolves from its owner's binding, which [mapKeySourceOf] finds. Anything
   * that needs an inherited entry's class must ask here, so every caller gets the same one.
   */
  fun implicitClassKeyType(binding: IrBinding): IrType {
    val source = mapKeySourceOf(binding)
    if (source == null) {
      reportCompilerBug(
        "Cannot resolve the implicit class key of inherited map entry ${binding.typeKey}. " +
          "Its declaration wasn't found in an ancestor graph.",
      )
    }

    return resolveImplicitClassKeyType(source)
  }

  /**
   * Returns the binding that declares [binding]'s map key.
   *
   * That's [binding] itself for an entry this graph declares or copies. A scoped parent entry stays
   * on its owner and is only a [IrBinding.GraphDependency] here. This returns the owner's binding
   * for it, or null when the owner's declaration can't be found.
   */
  private fun mapKeySourceOf(binding: IrBinding): IrBinding? {
    if (binding !is IrBinding.GraphDependency) {
      return binding
    }

    return inheritedElementDeclaration(node, binding.ownerKey, binding.typeKey)
  }

  /** Defaulted requests can't use [BindingPropertyContext.reusableBinding]. */
  private fun recordParentReadCandidate(
    callingBinding: IrBinding?,
    contextKey: IrContextualTypeKey,
    binding: IrBinding,
  ) {
    if (contextKey.hasDefault) {
      return
    }
    val isWorthSharing = binding.dependencies.isNotEmpty() && sharedDepth(binding) > 0
    val mayReuseChunk = binding is IrBinding.Multibinding && binding.needsChunks(options)
    if (isWorthSharing || mayReuseChunk) {
      parentReadCandidates.getOrPut(contextKey) { mutableSetOf() }.add(callingBinding?.typeKey)
    }
  }

  /** Reports reachable reads that an ancestor can build. */
  private fun recordSharedParentReads(topology: GraphTopology<IrTypeKey>) {
    if (parentReadCandidates.isEmpty()) {
      return
    }

    val rootKeys = buildRootKeys()
    // An inherited map can make its entries reachable for validation alone.
    val reachableKeys =
      if (inheritedAccessorRoots.isEmpty()) {
        topology.reachableKeys
      } else {
        keysReachableFrom(rootKeys.map { it.typeKey }, topology.adjacency.forward)
      }

    for ([contextKey, consumers] in parentReadCandidates) {
      val build = ancestorBuilds[contextKey.typeKey]
      val binding = realGraph.bindings[contextKey.typeKey]
      val mayReuseChunk = binding is IrBinding.Multibinding && binding.needsChunks(options)
      for (consumer in consumers) {
        // Dropped hoists aren't roots when reporting reads to the next ancestor.
        val isReachableRead =
          if (consumer == null) {
            contextKey in rootKeys
          } else {
            consumer in reachableKeys
          }
        if (!isReachableRead) {
          continue
        }
        if (mayReuseChunk) {
          collectionRequests.add(contextKey.canonicalize())
        }

        if (build == null) {
          continue
        }

        val consumerBuild = ancestorBuilds[consumer]
        parentReader!!.markShared(
          build.target,
          build.depth,
          consumerBuild?.target,
          consumerBuild?.depth ?: 0,
        )
      }
    }
  }

  /** Inherited multibinding accessors validate child graphs but don't generate child code. */
  private fun buildRootKeys(): Set<IrContextualTypeKey> = buildSet {
    for (accessor in node.accessors) {
      add(accessor.contextKey)
    }
    addAll(injectors.keys)
    addAll(implicitAssistedFactoryRoots.keys)
    addAll(lifecycleRoots.keys)
    addAll(keeps())
  }

  private fun sharedDepth(binding: IrBinding): Int =
    sharedDepths.getOrPut(binding.typeKey) {
      // Scoped and parent-owned bindings are already shared through tokens.
      val isAlreadyShared = binding.isParentOwned || binding.isScoped()
      val canShare = !isAlreadyShared && !binding.isSuspend
      if (canShare) {
        parentReader!!.sharedDepth(binding)
      } else {
        0
      }
    }

  /**
   * Runs for each key in sorted order, so dependencies are resolved first. An ancestor can only
   * build a binding if it can build every dependency too. Otherwise building it there could fail.
   *
   * Aliases use the target binding's key so its reads are counted together.
   */
  private fun recordAncestorBuild(key: IrTypeKey) {
    val binding = realGraph.bindings[key] ?: return
    val depth = ancestorBuildDepth(binding)
    if (depth == 0) return
    val target =
      if (binding is IrBinding.Alias) {
        ancestorBuilds.getValue(binding.aliasedType).target
      } else {
        key
      }
    ancestorBuilds[key] = AncestorBuild(target, depth)
  }

  /**
   * Returns how many ancestors in a row could build [binding], starting with the nearest parent.
   */
  private fun ancestorBuildDepth(binding: IrBinding): Int {
    val token = binding.parentToken
    if (token != null) {
      // Only the owner and the graphs below it can reach a parent-owned binding.
      return parentReader!!.ancestorDepth(token.ownerGraphKey)
    }
    val ownDepth = sharedDepth(binding)
    if (ownDepth == 0) return 0
    val dependencyDepth = binding.dependencies.minOfOrNull(::dependencyBuildDepth) ?: ownDepth
    return minOf(ownDepth, dependencyDepth)
  }

  private fun dependencyBuildDepth(dependency: IrContextualTypeKey): Int {
    val binding = realGraph.bindings[dependency.typeKey]
    val isAbsent = binding == null || binding is IrBinding.Absent
    if (dependency.hasDefault && isAbsent) {
      return parentReader!!.sharedDepth(IrBinding.Absent(dependency.typeKey))
    }
    // Dependencies sorted later, like ones that break a cycle, aren't recorded yet.
    return ancestorBuilds[dependency.typeKey]?.depth ?: 0
  }

  private fun findSuspendCycleKey(
    cycleKeys: List<IrTypeKey>,
    bindings: ScatterMap<IrTypeKey, IrBinding>,
  ): IrTypeKey? {
    if (!metroContext.options.enableSuspendProviders) return null
    val suspendKeys = SuspendBindingAnalysis({ key, _ -> bindings[key] }).analyze(cycleKeys)
    return cycleKeys.firstOrNull { it in suspendKeys }
  }

  data class BindingGraphResult(
    val sortedKeys: List<IrTypeKey>,
    val deferredTypes: Set<IrTypeKey>,
    val reachableKeys: Set<IrTypeKey>,
    val componentGroups: List<List<IrTypeKey>>?,
    // Map of unused keys to graph inputs, if available
    val unusedKeys: Map<IrTypeKey, IrBinding.BoundInstance?>,
    val hasErrors: Boolean,
  ) {
    companion object {
      val ERROR =
        BindingGraphResult(
          sortedKeys = emptyList(),
          deferredTypes = emptySet(),
          reachableKeys = emptySet(),
          componentGroups = null,
          unusedKeys = emptyMap(),
          hasErrors = true,
        )
    }
  }

  data class GraphError(
    val declaration: IrDeclaration?,
    val message: String,
    val factory: KtDiagnosticFactory1<String>,
  )

  /** A prepared graph. Workers receive only [analysisInput]. Finish runs on the main thread. */
  class PreparedSeal(
    private val graph: PreparedGraphSeal<IrTypeKey, IrBindingStack.Entry>,
    private val finishGraph: (FinishResult<IrTypeKey, IrBindingStack.Entry>) -> BindingGraphResult,
  ) {
    /** Primitive graph data with no compiler objects. Analyze it with [analyzePreparedGraph]. */
    val analysisInput: AnalysisInput
      get() = graph.analysisInput

    /** Maps the [AnalysisOutput] for [analysisInput] back to keys and finishes the graph. */
    context(traceScope: TraceScope)
    fun finish(output: AnalysisOutput): BindingGraphResult = finishGraph(graph.finish(output))
  }

  private var childGraphScopes: List<ChildGraphScopeInfo> = emptyList()

  /** Resolves bindings and captures the callbacks that must run on the main compiler thread. */
  context(traceScope: TraceScope)
  fun prepareSeal(
    childGraphScopes: List<ChildGraphScopeInfo> = emptyList(),
    onError: (List<GraphError>) -> Unit,
  ): PreparedSeal {
    this.childGraphScopes = childGraphScopes

    // Full validation reports conflicts for keys that nothing requests too, like duplicates.
    if (metroContext.options.enableFullBindingGraphValidation) {
      for (conflict in bindingLookup.findRegisteredMultibindingConflicts()) {
        reportMultibindingConflict(conflict, newBindingStack())
      }
    }

    val prepared =
      trace("prepare graph seal") {
        // An accessor and a callback parameter can request the same key. Merging them like any
        // other root keeps a required request from being weakened by an optional one.
        val roots = LinkedHashMap(accessors)
        for ([key, entry] in injectors) {
          roots.putGraphRoot(key, entry)
        }
        for ([key, entry] in implicitAssistedFactoryRoots) {
          roots.putGraphRoot(key, entry)
        }
        for ([key, entry] in lifecycleRoots) {
          roots.putGraphRoot(key, entry)
        }

        realGraph.prepareSeal(
          roots = roots,
          keep =
            buildMap {
              for (key in keeps()) {
                put(key, extraKeeps[key] ?: IrBindingStack.Entry.simpleTypeRef(key))
              }
            },
          shrinkUnusedBindings = metroContext.options.shrinkUnusedBindings,
          onPopulated = {
            writeDiagnostic(
              "keys-populated",
              "${node.metroGraphOrFail.classIdOrFail.safePathString}.txt",
            ) {
              val keys = mutableListOf<IrTypeKey>()
              realGraph.bindings.forEachKey(keys::add)
              keys.sorted().joinToString("\n")
            }
          },
          onSortedCycle = { elementsInCycle ->
            writeDiagnostic(
              "cycle",
              "${node.metroGraphOrFail.classIdOrFail.safePathString}-${elementsInCycle[0].render(short = true, includeQualifier = false)}.txt",
            ) {
              elementsInCycle.plus(elementsInCycle[0]).joinToString("\n")
            }
          },
          validateBindings = ::validateBindings,
        )
      }

    return PreparedSeal(prepared) { result ->
      when (result) {
        is GraphTopology -> finishSeal(result, onError)
        is FinishResult.HardCycle -> {
          flush()
          _bindingLookup = null
          exitProcessing()
        }
      }
    }
  }

  /** Finishes IR validation and releases lookup state after graph analysis has joined. */
  context(traceScope: TraceScope)
  private fun finishSeal(
    topologyResult: GraphTopology<IrTypeKey>,
    onError: (List<GraphError>) -> Unit,
  ): BindingGraphResult {
    val sortedKeys = topologyResult.sortedKeys
    val deferredTypes = topologyResult.deferredTypes
    val reachableKeys = topologyResult.reachableKeys

    validateRuntimeCoroutinesAvailability()

    if (hasErrors) {
      // Flush any collected errors before returning
      flush()
      // Clear out the binding lookup now that we're done
      _bindingLookup = null
      return BindingGraphResult.ERROR
    }

    reserveUncoveredSharedReads(reachableKeys)
    recordSharedParentReads(topologyResult)

    writeDiagnostic("keys-validated", "${node.metroGraphOrFail.classIdOrFail.safePathString}.txt") {
      sortedKeys.joinToString(separator = "\n")
    }

    writeDiagnostic("keys-deferred", "${node.metroGraphOrFail.classIdOrFail.safePathString}.txt") {
      deferredTypes.joinToString(separator = "\n")
    }

    trace("report empty multibindings") { reportEmptyMultibindings(onError) }
    trace("report lifecycle warnings") {
      reportLifecycleWarnings(node, this@IrBindingGraph, topologyResult.adjacency.forward)
    }
    trace("check for absent bindings") {
      check(!realGraph.bindings.any { _, v -> v is IrBinding.Absent }) {
        "Found absent bindings in the binding graph: ${dumpGraph("Absent bindings", short = true)}"
      }
    }

    // Only report unused keys that were explicitly declared in this graph
    // Only relevant if shrinkUnusedBindings is enabled
    val unusedKeys: Map<IrTypeKey, IrBinding.BoundInstance?>
    if (options.shrinkUnusedBindings) {
      val declaredKeys = bindingLookup.getDeclaredKeys()
      val unused = declaredKeys - reachableKeys
      if (unused.isNotEmpty()) {
        val unusedMultibindingElements = unused.filterToSet {
          it.multibindingBindingElementId != null
        }
        if (unusedMultibindingElements.isNotEmpty()) {
          val allMultibindings by irLazy {
            buildList {
              realGraph.bindings.forEachValue { b ->
                if (b is IrBinding.Multibinding) {
                  add(b)
                }
              }
              addAll(bindingLookup.multibindings.values)
            }
              .distinctBy { it.typeKey }
          }
          val suspiciousDiagnostics = mutableListOf<MetroDiagnostic>()
          for ([key, binding] in bindingLookup.multibindings) {
            if (binding.declaration != null) {
              continue // Skip explicitly declared
            }
            val unusedSources = binding.sourceBindings.intersect(unusedMultibindingElements)
            if (unusedSources.isEmpty()) {
              continue
            }

            // Report the first few bindings
            val examples =
              unusedSources
                .mapNotNull { source -> bindingLookup[source]?.renderContributionLocation() }
                // Stable sort
                .sortedBy { it.location }
            val locationItems = buildList {
              for (example in examples.take(MAX_SUSPICIOUS_UNUSED_MULTIBINDINGS_TO_REPORT)) {
                add(
                  example.toLocatedItem(
                    preferSourceSnippet = true,
                    includeLeadingAnnotations = false,
                  ),
                )
              }
              if (unusedSources.size > MAX_SUSPICIOUS_UNUSED_MULTIBINDINGS_TO_REPORT) {
                val remaining = unusedSources.size - MAX_SUSPICIOUS_UNUSED_MULTIBINDINGS_TO_REPORT
                add(
                  LocatedItem(
                    location = null,
                    code = null,
                    description = textOf("...and $remaining more"),
                  ),
                )
              }
            }

            val notes = buildList {
              add(
                Note.help(
                  "did you possibly bind them to the wrong type or contribute them to the wrong scope?",
                ),
              )
              similarMultibindingsNote(binding, allMultibindings)?.let(::add)
              addAll(examples.flatMap { it.notes }.distinct())

              // Check if this multibinding type is used in any child graph extension
              val childScopesUsingThis =
                childGraphScopes.filter { key in it.reachableKeys }.flatMapToSet { it.scopeNames }
              if (childScopesUsingThis.isNotEmpty()) {
                add(
                  Note.note(
                    buildText {
                      append(key.toText())
                      append(" is used in the following child graph scope(s): ")
                      append(childScopesUsingThis.joinToString(", ") { it.asFqNameString() })
                      append(
                        ". These bindings may need to be contributed to one of those scopes instead.",
                      )
                    },
                  ),
                )
              }
            }

            suspiciousDiagnostics +=
              MetroDiagnostic(
                id = MetroDiagnosticId.SUSPICIOUS_UNUSED_MULTIBINDING,
                severity = MetroSeverity.WARNING,
                title =
                  buildText {
                    append("Synthetic multibinding ")
                    append(key.toText())
                    append(" is unused but has ${binding.sourceBindings.size} source binding(s)")
                  },
                sections =
                  listOf(DiagnosticSection.Locations(header = null, items = locationItems)),
                notes = notes,
              )
          }
          if (suspiciousDiagnostics.isNotEmpty()) {
            val combinedMessage =
              suspiciousDiagnostics.joinToString(separator = "\n\n") { render(it) }.padForConsole()
            reportCompat(
              node.sourceGraph,
              metroDiagnostics.SUSPICIOUS_UNUSED_MULTIBINDING,
              combinedMessage,
            )
          }
        }
        writeDiagnostic(
          "keys-unused",
          "${node.metroGraphOrFail.classIdOrFail.safePathString}.txt",
        ) {
          unused.sorted().joinToString(separator = "\n")
        }
      }

      unusedKeys = unused.associateWith { key ->
        val binding = bindingLookup[key]
        if (binding is IrBinding.BoundInstance && binding.isGraphInput) {
          binding
        } else {
          null
        }
      }
    } else {
      unusedKeys = emptyMap()
    }

    // Keep cycles together. Shard sizing depends on how many properties each key needs.
    val componentGroups =
      if (options.enableGraphSharding && topologyResult.components.any { it.vertices.size > 1 }) {
        topologyResult.partitionBySCCs(keysPerGraphShard = 1)
      } else {
        null
      }

    // Flush any remaining collected errors
    flush()

    // Clear out the binding lookup now that we're done
    _bindingLookup = null

    return BindingGraphResult(
      sortedKeys = sortedKeys,
      deferredTypes = deferredTypes,
      reachableKeys = reachableKeys,
      componentGroups = componentGroups,
      unusedKeys = unusedKeys,
      hasErrors = hasErrors,
    )
  }

  fun reportDuplicateBindings(
    key: IrTypeKey,
    bindings: List<IrBinding>,
    bindingStack: IrBindingStack,
  ) {
    realGraph.reportDuplicateBindings(key, bindings, bindingStack)
  }

  /** Keys that already have a multibinding conflict error. Lookup can see a key more than once. */
  private val reportedMultibindingConflicts = mutableSetOf<IrTypeKey>()

  private fun reportMultibindingConflict(conflict: MultibindingConflict, stack: IrBindingStack) {
    if (!reportedMultibindingConflicts.add(conflict.key)) {
      return
    }

    val contributions = buildList {
      conflict.declaration?.let(::add)
      addAll(conflict.contributions)
    }
    realGraph.reportMultibindingConflict(
      key = conflict.key,
      directBindings = conflict.directBindings,
      contributions = contributions,
      unlocatedContributionCount = conflict.parentContributionCount,
      isMap = conflict.key.classId == StandardClassIds.Map,
      bindingStack = stack,
    )
  }

  private fun reportEmptyMultibindings(onError: (List<GraphError>) -> Unit) {
    if (pendingEmptyMultibindings.isEmpty()) return

    val graphMultibindings = buildList {
      realGraph.bindings.forEachValue { binding ->
        if (binding is IrBinding.Multibinding) {
          add(binding)
        }
      }
    }
    // Get all registered multibindings for similarity checking
    val allMultibindings by irLazy {
      (graphMultibindings + bindingLookup.multibindings.values).distinctBy {
        it.typeKey
      }
    }
    val errors = mutableListOf<GraphError>()
    for (multibinding in pendingEmptyMultibindings) {
      val extraNotes = buildList {
        similarMultibindingsNote(multibinding, allMultibindings)?.let(::add)

        val elementType =
          if (multibinding.isMap) {
            multibinding.typeKey.requireMapValueType()
          } else {
            multibinding.typeKey.requireSetElementType()
          }
        functionProviderMigrationHint(elementType)?.let { add(Note.help(it)) }
      }
      val diagnostic = emptyMultibindingDiagnostic(multibinding.typeKey, extraNotes)
      val declarationToReport =
        if (multibinding.declaration?.isFakeOverride == true) {
          multibinding.declaration
            .overriddenSymbolsSequence()
            .firstOrNull { !it.owner.isFakeOverride }
            ?.owner
        } else {
          multibinding.declaration
        }
      errors +=
        GraphError(declarationToReport, render(diagnostic), metroDiagnostics.EMPTY_MULTIBINDING)
    }
    if (errors.isNotEmpty()) {
      onError(errors)
    }
  }

  private fun findSimilarMultibindings(
    multibinding: IrBinding.Multibinding,
    multibindings: List<IrBinding.Multibinding>,
  ): Sequence<IrTypeKey> = sequence {
    if (multibinding.isMap) {
      val keyType = multibinding.typeKey.requireMapKeyType()
      val valueType = multibinding.typeKey.requireMapValueType()
      val similarKeys =
        multibindings
          .filter { it.isMap && it != multibinding && it.typeKey.requireMapKeyType() == keyType }
          .map { it.typeKey }

      yieldAll(similarKeys)

      val similarValues =
        multibindings
          .filter {
            if (!it.isMap) return@filter false
            if (it == multibinding) return@filter false
            val otherValueType = it.typeKey.requireMapValueType()
            if (valueType == otherValueType) return@filter true
            if (valueType.isSubtypeOf(otherValueType, metroContext.irTypeSystemContext))
              return@filter true
            if (otherValueType.isSubtypeOf(valueType, metroContext.irTypeSystemContext))
              return@filter true
            false
          }
          .map { it.typeKey }

      yieldAll(similarValues)
    } else {
      // Set binding
      val elementType = multibinding.typeKey.requireSetElementType()

      val similar =
        multibindings
          .filter {
            if (!it.isSet) return@filter false
            if (it == multibinding) return@filter false
            val otherElementType = it.typeKey.requireSetElementType()
            if (elementType == otherElementType) return@filter true
            if (elementType.isSubtypeOf(otherElementType, metroContext.irTypeSystemContext))
              return@filter true
            if (otherElementType.isSubtypeOf(elementType, metroContext.irTypeSystemContext))
              return@filter true
            false
          }
          .map { it.typeKey }

      yieldAll(similar)
    }
  }

  /** Returns a note listing similar multibinding keys, or null if there are none. */
  private fun similarMultibindingsNote(
    multibinding: IrBinding.Multibinding,
    allMultibindings: List<IrBinding.Multibinding>,
  ): Note? {
    val similarKeys = findSimilarMultibindings(multibinding, allMultibindings).toList().distinct()
    if (similarKeys.isEmpty()) return null
    return Note.note(
      buildText {
        append("similar multibindings: ")
        similarKeys.forEachIndexed { index, key ->
          if (index > 0) append(", ")
          append(key.toText())
        }
      },
    )
  }

  // When function-provider mode is enabled, `() -> T` and `suspend () -> T` are treated as
  // (suspend) provider wrappers for `T` rather than bindable value types. An empty multibinding
  // or a missing binding for a `Function0<T>` / `SuspendFunction0<T>` key often means either
  // (a) contributors weren't migrated from `Provider<T>` / `SuspendProvider<T>`, or
  // (b) the author intended the function itself to be the bound value, which is no longer
  // supported at the top level under this mode. Returns null when the mode is off or the type
  // isn't a zero-arg (suspend) function.
  private fun functionProviderMigrationHint(type: IrType): String? {
    if (!metroContext.options.enableFunctionProviders) return null
    val rawClassId = type.rawTypeOrNull()?.classId
    val isSuspend = rawClassId == MetroIds.ClassIds.suspendFunction0
    if (rawClassId != MetroIds.ClassIds.function0 && !isSuspend) {
      return null
    }
    val targetType =
      type.requireSimpleType().arguments[0].typeOrNull?.render(short = true) ?: return null
    val suspendPrefix = if (isSuspend) "suspend " else ""
    val providerName = if (isSuspend) "SuspendProvider" else "Provider"
    return "`$suspendPrefix() -> $targetType` is treated as a provider for `$targetType` when `enableFunctionProviders` is enabled " +
      "(desugared: `$providerName<$targetType>`). As a result, Metro treats them as an intrinsic and unwraps them when " +
      "resolving bindings. If the binding itself was meant to be the literal `$suspendPrefix() -> $targetType` function type, you " +
      "need to migrate it to a named type. For example: " +
      "`fun interface SomeType : $suspendPrefix() -> $targetType`".trimIndent()
  }

  // For missing-binding diagnostics, [key] is the unwrapped inner type (e.g. `T` for a
  // `() -> T` or `suspend () -> T` request under function-provider mode). Scan the graph's
  // root contextual keys to recover whether any entry point was originally such a wrapper,
  // and if so emit the migration hint using the wrapper's raw type so `$targetType` renders
  // correctly.
  private fun functionProviderMigrationHintForMissing(key: IrTypeKey): String? {
    if (!metroContext.options.enableFunctionProviders) return null
    val functionRawType =
      sequenceOf(accessors, injectors, implicitAssistedFactoryRoots, extraKeeps)
        .flatMap { it.keys.asSequence() }
        .firstOrNull { ctx ->
          val rawClassId = ctx.rawType?.rawTypeOrNull()?.classId
          ctx.typeKey == key &&
            with(metroContext.metroSymbols.classIds) { rawClassId.isFunction0Like }
        }
        ?.rawType ?: return null
    return functionProviderMigrationHint(functionRawType)
  }

  private fun missingBindingHints(key: IrTypeKey, requester: IrTypeKey?): MissingBindingHints {
    if (key.type.hasErrorTypes()) {
      return MissingBindingHints(
        notes =
          listOf(
            Note.note(
              "binding '${key.renderDiagnostic(short = false)}' is an error type and appears to be missing from the compile classpath",
            ),
          ),
      )
    }

    val notes = buildList {
      if (bindingLookup.isStarProjectedClassKey(key)) {
        val className = key.type.rawTypeOrNull()?.name?.asString()
        add(
          Note.note(
            "'$className' has an @Inject constructor, but Metro can't construct it when a type " +
              "argument is '*'",
          ),
        )
      }

      if (key.hasStarArgument) {
        add(
          Note.help("replace '*' with a concrete type argument so Metro can resolve this binding"),
        )
      }

      functionProviderMigrationHintForMissing(key)?.let { add(Note.help(it)) }

      if (key in bindingLookup.getParentGraphPrivateKeys()) {
        add(
          Note.note(
            "a binding for '${key.renderDeclaredKey(short = true)}' exists in a parent graph but is marked " +
              "@GraphPrivate and cannot be accessed from this graph",
          ),
        )
      }

      val matches = childGraphScopes.filter { key in it.directlyProvidedKeys }
      if (matches.isNotEmpty()) {
        val extensions =
          if (matches.size == 1) {
            "graph extension '${matches.single().graphName}'"
          } else {
            val names = matches.dropLast(1).joinToString { "'${it.graphName}'" }
            val comma =
              if (matches.size > 2) {
                ","
              } else {
                ""
              }

            "graph extensions $names$comma and '${matches.last().graphName}'"
          }

        val target =
          if (requester == null) {
            "the request"
          } else {
            "the binding for '${requester.renderDeclaredKey(short = true)}'"
          }

        add(
          Note.help(
            "a binding for '${key.renderDeclaredKey(short = true)}' exists in $extensions. " +
              "However, the parent graph can't access it. To use it, move $target into the relevant extension.",
          ),
        )
      }

      // A generic provider that matched except for a bound is a likely cause, so name it.
      val boundRejections =
        context(metroContext) { bindingLookup.genericCandidatesRejectedByBounds(key) }
      for (rejection in boundRejections) {
        add(Note.note(rejection.unsatisfiedBoundNoteFor(key)))
      }
    }

    var locationNotes = emptyList<Note>()
    val sections = buildList {
      bindingLookup.skippedDirectMapRequests[key]?.let { [requestedContextKey, directBinding] ->
        // Prefer rawType to show the declared wrapper. WrappedType renders all provider types
        // as Provider, including function types. The trace already shows the full binding key.
        val declared = context(metroContext) { directBinding.declaredMapType() }
        val declaredType =
          declared.rawType?.render(short = true)
            ?: declared.render(short = true, includeQualifier = false)
        val requestedType =
          requestedContextKey.rawType?.render(short = true)
            ?: requestedContextKey.render(short = true, includeQualifier = false)
        val locationDiagnostic = directBinding.renderLocationDiagnostic(underlineTypeKey = true)
        locationNotes = locationDiagnostic.notes
        add(
          DiagnosticSection.Locations(
            header =
              textOf(
                "The directly provided '$declaredType' has a different value type from " +
                  "'$requestedType'. Only a map multibinding created with `@IntoMap` or " +
                  "`@Multibinds` can adapt its value wrappers.",
              ),
            items = listOf(locationDiagnostic.toLocatedItem()),
          ),
        )
      }
    }

    return MissingBindingHints(
      notes = notes + locationNotes,
      sections = sections,
      similarBindings = findSimilarBindings(key).values.map { it.toItem() },
    )
  }

  /** Says which bound kept this generic provider from providing [key]. */
  private fun BoundRejectedCandidate.unsatisfiedBoundNoteFor(key: IrTypeKey): String {
    return DerivedBindingDiagnosticMessages.unsatisfiedBoundNote(
      key = key.renderDiagnostic(short = true),
      provider = candidate.function.kotlinFqName.asString(),
      typeParameter = bound.typeParameter.name.asString(),
      typeArgument = bound.argument.render(short = true),
      bound = bound.bound.render(short = true),
    )
  }

  private fun findSimilarBindings(key: IrTypeKey): Map<IrTypeKey, SimilarBinding> {
    // Use a map to avoid reporting duplicates
    val similarBindings = mutableMapOf<IrTypeKey, SimilarBinding>()

    // Error types we can't do anything with
    if (key.type.hasErrorTypes()) {
      return similarBindings
    }

    // Same type with different qualifier
    if (key.qualifier != null) {
      findBinding(key.copy(qualifier = null), allowLookup = true)?.let {
        similarBindings.putIfAbsent(
          it.typeKey,
          SimilarBinding(it.typeKey, it, "Different qualifier"),
        )
      }
    }

    // Check for nullable/non-nullable equivalent
    val isNullable = key.type.isMarkedNullable()
    val equivalentType =
      if (isNullable) {
        key.type.makeNotNull()
      } else {
        key.type.makeNullable()
      }
    val equivalentKey = key.copy(type = equivalentType)
    findBinding(equivalentKey, allowLookup = true)?.let { similarBinding ->
      val nullabilityDescription = buildString {
        if (isNullable) {
          append("Non-nullable equivalent")
        } else {
          append("Nullable equivalent")
        }

        if (isNullable && similarBinding is IrBinding.ConstructorInjected) {
          append(
            ". Constructor-injected classes cannot implicitly satisfy nullable versions. Explicitly bind this type with `@Binds` separately if you want to use it for nullable bindings",
          )
        }
      }
      similarBindings.putIfAbsent(
        similarBinding.typeKey,
        SimilarBinding(similarBinding.typeKey, similarBinding, nullabilityDescription),
      )
    }

    // Merge graph bindings and cached bindings from BindingLookup
    val allBindings = buildMap {
      realGraph.bindings.forEach { key, value -> put(key, value) }
      // Add cached bindings that aren't already in the graph
      for ([bindingKey, binding] in bindingLookup.getAvailableBindings()) {
        @Suppress("RETURN_VALUE_NOT_USED") putIfAbsent(bindingKey, binding)
      }
      // Add multibindings that have been registered
      for ([bindingKey, binding] in bindingLookup.multibindings) {
        @Suppress("RETURN_VALUE_NOT_USED") putIfAbsent(bindingKey, binding)
      }
    }

    // Iterate through all bindings to find similar ones
    for ([bindingKey, binding] in allBindings) {
      if (bindingKey.type.hasErrorTypes()) {
        // Error-typed keys can't be compared, so skip them and still report the missing binding.
        continue
      } else if (bindingKey.multibindingKeyData != null) {
        // Multibinding entry, don't look at this at all
        continue
      }

      when {
        bindingKey.type == key.type && key.qualifier != bindingKey.qualifier -> {
          @Suppress("RETURN_VALUE_NOT_USED")
          similarBindings.putIfAbsent(
            bindingKey,
            SimilarBinding(bindingKey, binding, "Different qualifier"),
          )
        }

        binding is IrBinding.Multibinding -> {
          val valueType =
            if (binding.isSet) {
              (bindingKey.type.type as IrSimpleType).arguments[0].typeOrFail
            } else {
              // Map binding
              (bindingKey.type.type as IrSimpleType).arguments[1].typeOrFail
            }
          if (valueType == key.type) {
            @Suppress("RETURN_VALUE_NOT_USED")
            similarBindings.putIfAbsent(
              bindingKey,
              SimilarBinding(bindingKey, binding, "Multibinding"),
            )
          }
        }

        bindingKey.type == key.type -> {
          // Already covered above but here to avoid falling through to the subtype checks
          // below as they would always return true for this
        }

        bindingKey.type.isSubtypeOf(key.type, metroContext.irTypeSystemContext) -> {
          @Suppress("RETURN_VALUE_NOT_USED")
          similarBindings.putIfAbsent(bindingKey, SimilarBinding(bindingKey, binding, "Subtype"))
        }

        !bindingKey.type.isAny() &&
          key.type.type.isSubtypeOf(bindingKey.type, metroContext.irTypeSystemContext) -> {
          @Suppress("RETURN_VALUE_NOT_USED")
          similarBindings.putIfAbsent(bindingKey, SimilarBinding(bindingKey, binding, "Supertype"))
        }
      }
    }

    // Does the class exist but is internal with a @Contributes annotation?
    key.type.rawTypeOrNull()?.let { klass ->
      // Ask contribution data if it's there but not visible
      val contributingClass =
        node.aggregationScopes
          .flatMap { scope ->
            contributionData.findNonFriendInternalContributionClassesForScopeInHints(
              scope,
              callingDeclaration = node.sourceGraph,
            )
          }
          .find { contribution ->
            val implementsKey = contribution.implements(klass.classId!!)
            val bindsKey =
              contribution
                .annotationsIn(metroContext.metroSymbols.classIds.allContributesAnnotations)
                .any { annotation ->
                  val result = boundTypeResolver.resolveBoundType(contribution, annotation)
                  result == null || result.typeKey.type.rawTypeOrNull()?.classId == klass.classId
                }
            implementsKey && bindsKey
          }

      if (contributingClass != null) {
        @Suppress("RETURN_VALUE_NOT_USED")
        similarBindings.putIfAbsent(
          key,
          SimilarBinding(
            typeKey = key,
            binding = null,
            description =
              "Contributed by '${contributingClass.kotlinFqName.asString()}' but that class is internal to its module and its module is not a friend module to this one.",
          ),
        )
      }
    }

    return similarBindings.filterNot {
      (it.value.binding as? IrBinding.BindingWithAnnotations)?.annotations?.isIntoMultibinding ==
        true
    }
  }

  internal fun dumpGraph(name: String, short: Boolean): String {
    if (realGraph.bindings.isEmpty()) return "Empty binding graph"

    return buildString {
      append("Binding Graph: ")
      appendLine(name)
      // Sort by type key for consistent output
      realGraph.bindings
        .asMap()
        .entries
        .sortedBy { it.key.toString() }
        .forEach { [_, binding] ->
          appendLine("─".repeat(50))
          appendBinding(binding, short, isNested = false)
        }
    }
  }

  /**
   * Matches the unwrapping and implicit class resolution used when generating map keys. An
   * inherited entry computes its key from its owner's binding, like the owner's own graph does.
   */
  private fun effectiveMapKey(binding: IrBinding): EffectiveMapKey? {
    val source = mapKeySourceOf(binding) ?: binding
    val annotation = declaredMapKey(source) ?: return null

    val emittedAnnotation = source.typeKey.multibindingKeyData?.mapKey ?: annotation
    trackAnnotationDefaults(node.sourceGraph, emittedAnnotation)
    val mapKey = emittedAnnotation.ir
    val identity =
      if (!shouldUnwrapMapKeyValues(mapKey)) {
        emittedAnnotation
      } else if (isImplicitClassKeySentinel(mapKey)) {
        mapClassKey(resolveImplicitClassKeyType(source))
      } else {
        when (val value = mapKey.annotationArgumentOrDefault(0)) {
          is IrConst -> checkNotNull(value.value)
          is IrClassReference -> mapClassKey(value.classType)
          is IrGetEnumValue ->
            value.symbol.owner.parentAsClass.classIdOrFail to value.symbol.owner.name
          is IrConstructorCall -> IrAnnotation(value)
          else -> reportCompilerBug("Unsupported map key value: $value in $annotation")
        }
      }
    return EffectiveMapKey(identity)
  }

  /** Uses the referenced class for both KClass and Class map accessors. */
  private fun mapClassKey(type: IrType): MapClassKey {
    val classId = type.rawType().classIdOrFail
    if (classId != StandardClassIds.Array) {
      return MapClassKey(classId)
    }
    // Other backends erase the element type and dimensions to a single Array class literal.
    if (!pluginContext.platform.isJvm()) {
      return MapClassKey(classId)
    }
    val componentType = type.requireSimpleType().arguments.single().typeOrNull
    val component =
      if (componentType == null) {
        MapClassKey(StandardClassIds.Any)
      } else {
        mapClassKey(componentType)
      }
    return MapClassKey(classId, component)
  }

  /** Requests sharing a canonical key can bypass lookup after the first request resolves it. */
  private fun validateDirectMapRequests(
    directMaps: Map<IrTypeKey, IrBinding>,
    roots: Map<IrContextualTypeKey, IrBindingStack.Entry>,
    adjacency: GraphAdjacency<IrTypeKey>,
    diagnosticRoutes: IrDiagnosticRoutes,
  ) {
    fun rejects(request: IrContextualTypeKey): Boolean {
      val source = directMaps[request.typeKey] ?: return false
      return bindingLookup.rejectsDirectMapRequest(request, source)
    }

    for ([request, entry] in roots) {
      if (rejects(request)) {
        val stack = newBindingStack()
        stack.withEntry(entry) { realGraph.reportMissingBinding(request.typeKey, stack) }
      }
    }

    // Only inspect reachable consumers of direct maps. Each can request several map shapes.
    val consumers = mutableSetOf<IrTypeKey>()
    for (key in directMaps.keys) {
      consumers.addAll(adjacency.reverse[key].orEmpty())
    }

    for (key in consumers) {
      val consumer = realGraph.bindings.getValue(key)
      for (request in consumer.dependencies) {
        if (rejects(request)) {
          val stack = realGraph.buildStackToRoot(key, diagnosticRoutes)
          val entry = bindingStackEntryForDependency(consumer, request, request.typeKey)
          stack.withEntry(entry) { realGraph.reportMissingBinding(request.typeKey, stack) }
        }
      }
    }
  }

  private fun validateBindings(
    bindings: ScatterMap<IrTypeKey, IrBinding>,
    stack: IrBindingStack,
    roots: Map<IrContextualTypeKey, IrBindingStack.Entry>,
    adjacency: GraphAdjacency<IrTypeKey>,
  ) {
    val validateAll = metroContext.options.enableFullBindingGraphValidation
    for ([key, diagnostic] in bindingLookup.conflictingMultibinds) {
      if (validateAll || bindings[key] is IrBinding.Multibinding) {
        report(diagnostic, newBindingStack())
      }
    }

    val rootsByTypeKey = roots.mapKeys { it.key.typeKey }
    val diagnosticRoutes = DiagnosticRoutes(roots, adjacency.forward)
    val structuralValidator =
      BindingGraphValidator(
        bindings = bindings,
        graphScopes = node.scopes,
        scopeOf = { it.scope },
        assistedKindOf = { binding ->
          when {
            binding is IrBinding.ConstructorInjected && binding.isAssisted ->
              AssistedBindingKind.TARGET
            binding is IrBinding.AssistedFactory -> AssistedBindingKind.FACTORY
            else -> null
          }
        },
        multibindingKindOf = { binding ->
          val multibinding = binding as? IrBinding.Multibinding
          if (multibinding == null) {
            null
          } else if (multibinding.isMap) {
            MultibindingKind.MAP
          } else {
            MultibindingKind.SET
          }
        },
        multibindingAllowsEmpty = { (it as IrBinding.Multibinding).allowEmpty },
        multibindingSourceKeys = { (it as IrBinding.Multibinding).sourceBindings },
        // Don't group entries with unreadable keys as duplicates.
        isMapContribution = { declaredMapKey(it) != null },
        mapKeyOf = ::effectiveMapKey,
        rootKeys = rootsByTypeKey.keys,
        reverseAdjacency = adjacency.reverse,
      )
    val reportIssue: (GraphValidationIssue<IrBinding, IrAnnotation, EffectiveMapKey>) -> Unit =
      { issue ->
        reportStructuralIssue(issue, stack, diagnosticRoutes, rootsByTypeKey)
      }

    if (!metroContext.options.enableDerivedBindings) {
      reportDerivedBindingsNotEnabled()
    }

    reportAmbiguousDerivedBindings()
    reportDerivedBindingOverlaps()
    reportDivergentDerivedBindings()

    // Siblings can reach the same growing class. Report it once.
    for (id in
      bindingLookup.expandingClassBindings.values.toSortedSet(compareBy { it.asString() })) {
      val message =
        "[${MetroDiagnosticId.GENERIC.fullId}] Resolving `${id.relativeClassName}` keeps requesting larger types. " +
          "Check the injected dependencies or provide an explicit binding to end the chain."

      reportError(node.sourceGraph, message, metroDiagnostics.METRO_ERROR)
    }

    val suspendProvidersEnabled = metroContext.options.enableSuspendProviders
    var hasDirectSuspendBinding = false
    var hasDisabledSuspendProviderUse = false
    val directMaps = mutableMapOf<IrTypeKey, IrBinding>()
    bindings.forEachValue { binding ->
      // A class map adapter preserves the source map's value wrappers.
      val source =
        if (binding is IrBinding.Alias && binding.kotlinClassMap != null) {
          bindings[binding.aliasedType]
        } else {
          binding
        }
      if (source?.isDirectMap == true) {
        // Check child requests against the declaration behind a parent token.
        directMaps[binding.typeKey] =
          if (source is IrBinding.GraphDependency && source.token != null) {
            mapKeySourceOf(source) ?: source
          } else {
            source
          }
      }

      if (suspendProvidersEnabled) {
        if (binding.isSuspend) {
          hasDirectSuspendBinding = true
        }
      } else {
        // Injected functions use provider-shaped constructor parameters as generated storage. Their
        // source parameters are checked by containsSuspendWrapperUse() below.
        val hasSyntheticInjectedFunctionDependencies =
          binding is IrBinding.ConstructorInjected && binding.type.injectedFunctionOrNull() != null
        val bindingUsesSuspendWrapper =
          binding.containsSuspendWrapperUse() ||
            binding.contextualTypeKey.wrappedType.containsSuspendWrapper()
        val dependencyUsesSuspendWrapper =
          !hasSyntheticInjectedFunctionDependencies &&
            binding.dependencies.any { it.wrappedType.containsSuspendWrapper() }
        if (binding.isSuspend || bindingUsesSuspendWrapper || dependencyUsesSuspendWrapper) {
          hasDisabledSuspendProviderUse = true
        }
      }
      // Once one binding requires runtime-coroutines the answer can't change, so skip the
      // per-binding SuspendLazy scan (injectedFunctionUsesSuspendLazy does symbol lookups).
      if (
        !requiresRuntimeCoroutines &&
          suspendProvidersEnabled &&
          binding.typeKey in adjacency.forward
      ) {
        val hasSuspendLazyDependency =
          binding.contextualTypeKey.wrappedType.containsSuspendLazy() ||
            binding.dependencies.any { it.wrappedType.containsSuspendLazy() } ||
            binding.injectedFunctionUsesSuspendLazy() ||
            (binding is IrBinding.AssistedFactory &&
              binding.targetBinding.dependencies.any { it.wrappedType.containsSuspendLazy() })
        if (hasSuspendLazyDependency) {
          requiresRuntimeCoroutines = true
        }
      }
      structuralValidator.validate(binding, onIssue = reportIssue)
    }

    if (directMaps.isNotEmpty()) {
      validateDirectMapRequests(directMaps, roots, adjacency, diagnosticRoutes)
    }

    if (!suspendProvidersEnabled) {
      for ((contextKey, metroFunction) in node.accessors) {
        if (metroFunction.ir.isSuspend || contextKey.wrappedType.containsSuspendWrapper()) {
          hasDisabledSuspendProviderUse = true
        }
      }
      if (hasDisabledSuspendProviderUse) reportSuspendProvidersNotEnabled()
      return
    }
    if (hasDirectSuspendBinding) {
      validateSuspendBindings(bindings, roots, adjacency)
      validateImplicitAssistedFactorySuspendUse()
    }
  }

  /**
   * Rejects implicit assisted factory members whose targets depend on suspend bindings. The member
   * calls the target's generated factory, which can't await them. A suspend `@AssistedFactory`
   * function can. Dependencies that are already deferred as suspend forms stay valid.
   */
  private fun validateImplicitAssistedFactorySuspendUse() {
    for ([member, targetBinding] in implicitAssistedFactoryTargets) {
      val suspendDependency =
        targetBinding.dependencies.firstOrNull { dependency ->
          val isSuspend = isTransitivelySuspend(dependency.typeKey)
          val isDeferredAsSuspend = dependency.wrappedType.containsSuspendWrapper()
          isSuspend && !isDeferredAsSuspend
        } ?: continue

      val function = member.metroFunction.ir
      val memberDeclaration =
        (function.correspondingPropertySymbol?.owner ?: function).originalDeclarationIfOverride()
      val tag = "[${MetroDiagnosticId.ASSISTED_FACTORY_SUSPEND_REQUIRED.fullId}]"
      val message =
        SuspendDiagnosticMessages.implicitAssistedFactory(
          member.metroFunction.callableId.callableName.asString(),
          targetBinding.type.kotlinFqName.asString(),
          suspendDependency.typeKey.render(short = true),
        )
      reportError(
        sequenceOf(memberDeclaration, node.sourceGraph),
        "$tag $message",
        metroDiagnostics.ASSISTED_FACTORY_SUSPEND_REQUIRED,
      )
    }
  }

  private fun reportStructuralIssue(
    issue: GraphValidationIssue<IrBinding, IrAnnotation, EffectiveMapKey>,
    stack: IrBindingStack,
    diagnosticRoutes: IrDiagnosticRoutes,
    roots: Map<IrTypeKey, IrBindingStack.Entry>,
  ) {
    when (issue) {
      is GraphValidationIssue.IncompatibleScope ->
        reportIncompatibleScope(issue.binding, issue.bindingScope, stack, diagnosticRoutes)
      is GraphValidationIssue.EmptyMultibinding ->
        pendingEmptyMultibindings +=
          checkNotNull(issue.binding as? IrBinding.Multibinding) {
            "Only multibindings can produce empty multibinding issues"
          }
      is GraphValidationIssue.DuplicateMapKey ->
        reportDuplicateMapKey(
          checkNotNull(issue.multibinding as? IrBinding.Multibinding) {
            "Only multibindings can produce duplicate map key issues"
          },
          issue.contributions,
          diagnosticRoutes,
        )
      is GraphValidationIssue.InvalidAssistedInjection ->
        reportInvalidAssistedInjection(
          checkNotNull(issue.binding as? IrBinding.ConstructorInjected) {
            "Only assisted constructor bindings can produce invalid assisted injection issues"
          },
          issue.requestingBinding,
          roots,
        )
    }
  }

  private fun reportSuspendProvidersNotEnabled() {
    // FIR handles declarations in this source module. Uses discovered here generally come from
    // binary dependency metadata, so report the consuming graph where the option can be enabled
    // rather than a source-less upstream parameter.
    reportError(
      node.sourceGraph,
      "[${MetroDiagnosticId.SUSPEND_PROVIDERS_NOT_ENABLED.fullId}] ${SuspendDiagnosticMessages.SUSPEND_PROVIDERS_NOT_ENABLED}",
      metroDiagnostics.factoryFor(MetroDiagnosticId.SUSPEND_PROVIDERS_NOT_ENABLED),
    )
  }

  /**
   * Reports the generic providers and binds functions this graph uses while derived bindings are
   * disabled. FIR reports declarations in this module, so these come from dependencies. A generic
   * provider the graph includes but never uses isn't reported. The graph gets one report because
   * that's where the option can be enabled.
   */
  private fun reportDerivedBindingsNotEnabled() {
    val functionNames = bindingLookup.usedGenericBindingCandidates.toList().renderedFunctionNames()
    if (functionNames.isEmpty()) {
      return
    }

    val message =
      DerivedBindingDiagnosticMessages.derivedBindingsNotEnabledForDependencies(functionNames)

    reportError(
      node.sourceGraph,
      "[${MetroDiagnosticId.DERIVED_BINDINGS_NOT_ENABLED.fullId}] $message",
      metroDiagnostics.factoryFor(MetroDiagnosticId.DERIVED_BINDINGS_NOT_ENABLED),
    )
  }

  /**
   * Reports keys that several generic providers matched with no most specific one. Each key gets
   * one message. All of them go in one report on the graph, sorted by key.
   */
  private fun reportAmbiguousDerivedBindings() {
    val conflicts = bindingLookup.ambiguousDerivedBindings
    if (conflicts.isEmpty()) {
      return
    }

    val id = MetroDiagnosticId.AMBIGUOUS_DERIVED_BINDING
    val message =
      conflicts.entries
        .sortedBy { it.key }
        .joinToString("\n\n") { [key, conflict] ->
          val text =
            DerivedBindingDiagnosticMessages.ambiguousDerivedBinding(
              key = key.renderDiagnostic(short = true),
              providerNames = conflict.candidates.renderedFunctionNames(),
            )
          "[${id.fullId}] $text"
        }

    reportError(node.sourceGraph, message, metroDiagnostics.factoryFor(id))
  }

  /**
   * Reports keys where several generic providers matched and the most specific one won. The
   * configured severity picks the warning or error factory. Errors stop code generation.
   */
  private fun reportDerivedBindingOverlaps() {
    val conflicts = bindingLookup.overlappingDerivedBindings
    if (conflicts.isEmpty()) {
      return
    }

    // IR runs in CLI-only contexts, so IDE-only severities resolve to NONE here.
    val severity = metroContext.options.derivedBindingOverlapSeverity.resolve(isIde = false)
    val factory =
      when (severity) {
        MetroOptions.DiagnosticSeverity.WARN -> metroDiagnostics.DERIVED_BINDING_OVERLAP_WARNING
        MetroOptions.DiagnosticSeverity.ERROR -> metroDiagnostics.DERIVED_BINDING_OVERLAP_ERROR
        else -> return
      }

    val id = MetroDiagnosticId.DERIVED_BINDING_OVERLAP
    val message =
      conflicts.entries
        .sortedBy { it.key }
        .joinToString("\n\n") { [key, conflict] ->
          val text =
            DerivedBindingDiagnosticMessages.derivedBindingOverlap(
              key = key.renderDiagnostic(short = true),
              selectedProvider = conflict.selected.function.kotlinFqName.asString(),
              providerNames = conflict.candidates.renderedFunctionNames(),
            )
          "[${id.fullId}] $text"
        }

    if (severity == MetroOptions.DiagnosticSeverity.ERROR) {
      reportError(node.sourceGraph, message, factory)
    } else {
      metroContext.reportCompat(node.sourceGraph, factory, message)
    }
  }

  /**
   * Reports each override of an inherited binding on the child's declaration. Errors stop code
   * generation like other graph validation errors.
   */
  fun reportParentBindingOverrides(
    severity: MetroOptions.DiagnosticSeverity,
    graphs: Map<IrTypeKey, IrBindingGraph>,
  ) {
    val overrides =
      ParentBindingOverrideResolver(metroContext, node, bindingLookup) { ancestor ->
          graphs.getValue(ancestor.typeKey).bindingLookup
        }
        .resolve()
    if (overrides.isEmpty()) {
      return
    }

    val isError = severity == MetroOptions.DiagnosticSeverity.ERROR
    val [factory, diagnosticSeverity] =
      if (isError) {
        metroDiagnostics.PARENT_BINDING_OVERRIDE_ERROR to MetroSeverity.ERROR
      } else {
        metroDiagnostics.PARENT_BINDING_OVERRIDE_WARNING to MetroSeverity.WARNING
      }

    if (isError) {
      hasErrors = true
    }

    // A generated extension's reportable declaration is its parent graph, so prefer the
    // extension's own interface.
    val graphDeclaration = node.originalTypeKey.type.rawTypeOrNull()

    // Overrides from declarations without a source all fall back to the graph. The batcher joins
    // their messages so each one is still reported.
    val batcher = DiagnosticBatcher()
    for (override in overrides) {
      val targets =
        sequenceOf(
          override.reportTarget,
          graphDeclaration,
          node.reportableSourceGraphDeclaration as? IrDeclaration,
          node.sourceGraph,
        )
      val diagnostic = override.toDiagnostic(node, diagnosticSeverity)
      batcher.add(factory, targets, metroContext.render(diagnostic))
    }

    batcher.flush()
  }

  /**
   * Reports keys whose derivation kept growing or passed the depth limit. Each key gets one
   * message. All of them go in one report on the graph, sorted by key. The graph skips its plain
   * missing-binding report for these keys.
   */
  private fun reportDivergentDerivedBindings() {
    val rejections = bindingLookup.divergentDerivedBindings
    if (rejections.isEmpty()) {
      return
    }

    val id = MetroDiagnosticId.DIVERGENT_DERIVED_BINDING
    val message =
      rejections.entries
        .sortedBy { it.key }
        .joinToString("\n\n") { [key, rejection] ->
          val text =
            when (rejection.reason) {
              DivergentDerivedBinding.Reason.GROWING_KEY ->
                DerivedBindingDiagnosticMessages.divergentDerivedBinding(
                  provider = rejection.candidate.function.kotlinFqName.asString(),
                  chain = rejection.chain.map { it.renderDiagnostic(short = true) },
                )

              DivergentDerivedBinding.Reason.DEPTH_LIMIT ->
                DerivedBindingDiagnosticMessages.derivedBindingDepthLimit(
                  key = key.renderDiagnostic(short = true),
                  limit = MAX_DERIVED_BINDING_DEPTH,
                )
            }
          "[${id.fullId}] $text"
        }

    reportError(node.sourceGraph, message, metroDiagnostics.factoryFor(id))
  }

  /** Fully qualified function names, sorted so messages are stable. */
  private fun List<GenericBindingCandidate>.renderedFunctionNames(): List<String> {
    return map { it.function.kotlinFqName.asString() }.distinct().sorted()
  }

  /**
   * Validates suspend binding propagation through the dependency graph.
   *
   * Suspension propagates from a binding provided by a `suspend fun` to bindings that depend on it,
   * unless the dependency is deferred behind `suspend () -> T` or `SuspendLazy<T>`.
   */
  private fun validateSuspendBindings(
    bindings: ScatterMap<IrTypeKey, IrBinding>,
    roots: Map<IrContextualTypeKey, IrBindingStack.Entry>,
    adjacency: GraphAdjacency<IrTypeKey>,
  ) {
    val validation =
      IrSuspendBindingValidator(
          metroContext = metroContext,
          node = node,
          bindings = bindings,
          roots = roots,
          adjacency = adjacency,
          runtimeCoroutinesAlreadyRequired = requiresRuntimeCoroutines,
          report = { candidates, message, factory -> reportError(candidates, message, factory) },
        )
        .validate()
    transitivelySuspendKeys = validation.suspendKeys
    requiresRuntimeCoroutines = validation.requiresRuntimeCoroutines
  }

  private fun validateRuntimeCoroutinesAvailability() {
    if (!requiresRuntimeCoroutines || coroutinesRuntimeAvailability.isAvailable) return
    val tag = "[${MetroDiagnosticId.MISSING_RUNTIME_COROUTINES.fullId}]"
    val trigger = describeRuntimeCoroutinesTrigger()
    val message =
      if (trigger == null) {
        "$tag ${SuspendDiagnosticMessages.MISSING_RUNTIME_COROUTINES_FIX}"
      } else {
        "$tag $trigger ${SuspendDiagnosticMessages.MISSING_RUNTIME_COROUTINES_FIX}"
      }
    reportError(
      node.sourceGraph,
      message,
      metroDiagnostics.factoryFor(MetroDiagnosticId.MISSING_RUNTIME_COROUTINES),
    )
  }

  /**
   * Names why this graph needs the optional runtime-coroutines artifact so the report points at the
   * cause instead of only saying what to add. Prefers a scoped suspend binding, then a
   * `SuspendLazy` request. Candidate keys are chosen by their sorted rendered form so the message
   * is stable.
   */
  private fun describeRuntimeCoroutinesTrigger(): String? {
    val scopedSuspendKeys = mutableListOf<IrTypeKey>()
    val suspendLazyKeys = mutableListOf<IrTypeKey>()
    realGraph.bindings.forEachValue { binding ->
      if (binding.isScoped() && binding.typeKey in transitivelySuspendKeys) {
        scopedSuspendKeys += binding.typeKey
      }
      val requestsSuspendLazy =
        binding.contextualTypeKey.wrappedType.containsSuspendLazy() ||
          binding.dependencies.any { it.wrappedType.containsSuspendLazy() } ||
          binding.injectedFunctionUsesSuspendLazy()
      if (requestsSuspendLazy) {
        suspendLazyKeys += binding.typeKey
      }
    }
    for (accessor in node.accessors) {
      if (accessor.contextKey.wrappedType.containsSuspendLazy()) {
        suspendLazyKeys += accessor.contextKey.typeKey
      }
    }
    if (scopedSuspendKeys.isNotEmpty()) {
      val key = scopedSuspendKeys.map { it.renderDiagnostic(short = true) }.sorted().first()
      return SuspendDiagnosticMessages.scopedSuspendRuntimeTrigger(key)
    }
    if (suspendLazyKeys.isNotEmpty()) {
      val key = suspendLazyKeys.map { it.renderDiagnostic(short = true) }.sorted().first()
      return SuspendDiagnosticMessages.suspendLazyRuntimeTrigger("`$key`")
    }
    return null
  }

  private fun reportError(
    element: IrDeclarationWithName,
    message: String,
    factory: KtDiagnosticFactory1<String>,
  ) {
    hasErrors = true
    metroContext.reportCompat(element, factory, message.trimEnd())
  }

  private fun reportError(
    candidates: Sequence<IrDeclaration?>,
    message: String,
    factory: KtDiagnosticFactory1<String>,
  ) {
    hasErrors = true
    metroContext.reportCompat(candidates, factory, message.trimEnd())
  }

  // Check scoping compatibility.
  private fun reportIncompatibleScope(
    binding: IrBinding,
    bindingScope: IrAnnotation,
    stack: IrBindingStack,
    diagnosticRoutes: IrDiagnosticRoutes,
  ) {
    // Binding and graph scopes can share a short render, so disambiguate colliding renders.
    val renders =
      disambiguateIncompatibleScopes(
        bindingScope = bindingScope,
        graphScopes = node.scopes,
        shortRender = { it.renderForDiagnostic(short = true) },
        fullRender = { it.renderForDiagnostic(short = false) },
      )

    val declarationToReport = node.sourceGraph.sourceGraphIfMetroGraph
    val stack = realGraph.buildStackToRoot(binding.typeKey, diagnosticRoutes, stack)
    stack.push(
      IrBindingStack.Entry.simpleTypeRef(
        binding.contextualTypeKey,
        usage = "(scoped to '${renders.bindingScope}')",
      ),
    )

    val notes = buildList {
      if (node.sourceGraph.origin == Origins.GeneratedGraphExtension) {
        val sourceGraphFqName = node.sourceGraph.sourceGraphIfMetroGraph.kotlinFqName
        val receivingGraphFqName =
          // Find the actual parent/receiving graph
          node.parentGraph?.sourceGraph?.sourceGraphIfMetroGraph?.kotlinFqName
            ?: declarationToReport.sourceGraphIfMetroGraph.kotlinFqName

        // Only show the hint if the source and receiving graphs are actually different
        if (sourceGraphFqName != receivingGraphFqName) {
          add(
            Note.note(
              "${node.sourceGraph.name} is contributed by '${sourceGraphFqName}' to '${receivingGraphFqName}'",
            ),
          )
        }
      }
    }

    val diagnostic =
      incompatibleScopeDiagnostic(
        graphName = node.sourceGraph.kotlinFqName.asString(),
        renders = renders,
        trace = stack.toTraceSection(),
        notes = notes,
      )
    collectDiagnostic(diagnostic, declarationToReport)
  }

  /**
   * Returns the map key a map contribution declares. An inherited entry has no annotations here, so
   * its key comes from its owner's binding.
   *
   * The element key is the fallback when the owner's declaration can't be found. That returns null
   * for an implicit class key, since only the owner's declaration names the class.
   */
  private fun declaredMapKey(contribution: IrBinding): IrAnnotation? {
    if (contribution is IrBinding.BindingWithAnnotations) {
      return contribution.annotations.mapKey
    }

    val source = mapKeySourceOf(contribution) as? IrBinding.BindingWithAnnotations
    return source?.annotations?.mapKey ?: inheritedElementMapKey(contribution.typeKey)
  }

  /**
   * Returns [mapKey] in the form that a report shows for [contribution].
   *
   * A `@Provides` entry keeps the `Nothing::class` sentinel of an implicit class key, which has no
   * value to show. This returns a copy that names the class the entry resolves to.
   */
  private fun reportedMapKey(mapKey: IrAnnotation, contribution: IrBinding): IrAnnotation {
    return mapKey.withPopulatedImplicitClassKey {
      val type = implicitClassKeyType(contribution)
      val raw = type.rawType()
      // Only array class literals distinguish their type arguments on the JVM.
      if (raw.classId == StandardClassIds.Array && pluginContext.platform.isJvm()) {
        type
      } else {
        raw.typeWith()
      }
    }
  }

  /**
   * Renders where a map contribution is declared. An inherited entry points at its owner graph's
   * declaration. It falls back to its own rendering when that declaration can't be found.
   */
  private fun renderMapContributionLocation(contribution: IrBinding): LocationDiagnostic {
    val source = mapKeySourceOf(contribution) ?: contribution
    return source.renderLocationDiagnostic(
      shortLocation = MetroOptions.SystemProperties.SHORTEN_LOCATIONS,
      underlineTypeKey = false,
    )
  }

  private fun reportDuplicateMapKey(
    binding: IrBinding.Multibinding,
    contributions: List<IrBinding>,
    diagnosticRoutes: IrDiagnosticRoutes,
  ) {
    val stack = realGraph.buildStackToRoot(binding.typeKey, diagnosticRoutes)

    // Equal runtime keys can come from different annotations. Keep the representative annotation
    // and contribution order stable when annotation hashes or graph traversal order change.
    val locatedContributions =
      contributions
        .map { contribution -> contribution to renderMapContributionLocation(contribution) }
        .sortedWith(
          compareBy(
            { it.second.span?.filePath ?: it.second.location },
            { it.second.span?.line ?: Int.MAX_VALUE },
            { it.second.span?.column ?: Int.MAX_VALUE },
            { it.second.description },
          ),
        )
    val representative = locatedContributions.first().first
    val declaredKey =
      declaredMapKey(representative)
        ?: reportCompilerBug("Map key should not be null for map multibindings")
    val mapKey = reportedMapKey(declaredKey, representative)
    val locationDiagnostics = locatedContributions.map { it.second }
    val locationItems = locationDiagnostics.map { it.toLocatedItem() }
    val extraNotes = buildList {
      addAll(locationDiagnostics.flatMap { it.notes }.distinct())
      if (shouldUnwrapMapKeyValues(mapKey.ir)) {
        // Use the populated keys from code generation so inferred class keys name their class.
        val mapKeys =
          locatedContributions
            .map { [contribution, _] ->
              val emittedMapKey =
                contribution.typeKey.multibindingKeyData?.mapKey
                  ?: checkNotNull(declaredMapKey(contribution))
              reportedMapKey(emittedMapKey, contribution).renderForDiagnostic(short = false)
            }
            .distinct()
        add(unwrappedMapKeysNote(mapKeys))
      }
    }

    val diagnostic =
      duplicateMapKeysDiagnostic(
        typeKey = binding.typeKey,
        mapKeyRender = mapKey.renderForDiagnostic(short = false),
        locations = locationItems,
        trace = stack.toTraceSection(),
        extraNotes = extraNotes,
      )
    report(diagnostic, stack)
  }

  // TODO can this check move to FIR injection sites?
  private fun reportInvalidAssistedInjection(
    binding: IrBinding.ConstructorInjected,
    requestingBinding: IrBinding?,
    roots: Map<IrTypeKey, IrBindingStack.Entry>,
  ) {
    val declaration =
      requestingBinding
        ?.parameters
        ?.allParameters
        ?.find { it.typeKey == binding.typeKey }
        ?.ir
        ?.takeIf {
          val location = it.locationOrNull() ?: return@takeIf false
          location.line != 0 || location.column != 0
        } ?: requestingBinding?.reportableDeclaration ?: roots[binding.typeKey]?.declaration

    // Look up the assisted factory as a hint.
    val assistedFactory =
      realGraph.bindings
        .asMap()
        .values
        .find { it is IrBinding.AssistedFactory && it.targetBinding.typeKey == binding.typeKey }
        ?.typeKey
        // Check in the class itself for @AssistedFactory
        ?: binding.typeKey.type.rawTypeOrNull()?.let { rawType ->
          rawType.nestedClasses
            .firstOrNull { nestedClass ->
              nestedClass.isAnnotatedWithAny(
                metroContext.metroSymbols.classIds.assistedFactoryAnnotations,
              )
            }
            ?.let { IrTypeKey(it.defaultType) }
        }
    // Without a named site, the diagnostic says the type can't be injected "here".
    val injectionSiteName = declaration?.fqNameWhenAvailable
    val injectionSite =
      if (injectionSiteName == null) {
        null
      } else {
        textOf(injectionSiteName.asString(), Style.EMPHASIS)
      }
    val diagnostic =
      invalidAssistedBindingDiagnostic(
        assistedType = binding.typeKey.toText(),
        injectionSite = injectionSite,
        assistedFactory = assistedFactory?.toText(),
      )
    // An accessor inherited from another module has no file to report on in this compilation.
    val reportableDeclaration = declaration?.takeUnless { it.fileOrNull == null }
    collectDiagnostic(diagnostic, reportableDeclaration ?: node.sourceGraph)
  }

  private fun Appendable.appendBinding(binding: IrBinding, short: Boolean, isNested: Boolean) {
    appendLine("Type: ${binding.typeKey.renderDeclaredKey(short, omitDefaultedArguments = false)}")
    appendLine("├─ Binding: ${binding::class.simpleName}")
    appendLine("├─ Contextual Type: ${binding.contextualTypeKey.render(short)}")

    binding.scope?.let { scope -> appendLine("├─ Scope: $scope") }

    if (binding is IrBinding.Alias) {
      appendLine(
        "├─ Aliased type: ${binding.aliasedType.renderDeclaredKey(short, omitDefaultedArguments = false)}",
      )
    }

    if (binding.parameters.allParameters.isNotEmpty()) {
      appendLine("├─ Dependencies:")
      binding.parameters.allParameters.forEach { param ->
        appendLine(
          "│  ├─ ${param.typeKey.renderDeclaredKey(short, omitDefaultedArguments = false)}",
        )
        appendLine("│  │  └─ Parameter: ${param.name} (${param.contextualTypeKey.render(short)})")
      }
    }

    if (!isNested && binding is IrBinding.Multibinding && binding.sourceBindings.isNotEmpty()) {
      appendLine("├─ Source bindings:")
      binding.sourceBindings.forEach { sourceBindingKey ->
        val sourceBinding = requireBinding(sourceBindingKey)
        val nested = buildString { appendBinding(sourceBinding, short, isNested = true) }
        append("│  ├─ ")
        appendLine(nested.lines().first())
        appendLine(nested.lines().drop(1).joinToString("\n").prependIndent("│  │  "))
      }
    }

    binding.reportableDeclaration?.locationOrNull()?.let { location ->
      appendLine("└─ Location: ${location.render(short)}")
    }
  }

  data class SimilarBinding(
    val typeKey: IrTypeKey,
    val binding: IrBinding?,
    val description: String,
  ) {
    fun toItem(): SimilarBindingItem {
      val fullDescription = buildString {
        append(description)
        binding?.let {
          append(". Type: ")
          append(binding.diagnosticTypeName)
          if (binding is IrBinding.Provided) {
            binding.isFromGeneratedContributionImpl()?.let { origin ->
              append(
                ". This is a generated contribution provider for ${origin.asFqNameString()}. If that class is the " +
                  "binding you're looking for, annotate the contributing class with `@ExposeImplBinding` to expose" +
                  " its impl type to the graph",
              )
            }
          }
        }
      }
      return SimilarBindingItem(
        key = typeKey.toText(),
        description = fullDescription,
        location = binding?.reportableDeclaration?.renderSourceLocation(short = true),
      )
    }
  }
}

private fun IrBinding.Provided.isFromGeneratedContributionImpl(): ClassId? =
  with(providerFactory) {
    // The contribution provider generator stamps the nested contribution interface's `@Origin`
    // with `context = "contribution_provider"`. Detecting via the annotation context (rather
    // than an IR `origin` marker) means this also works for precompiled library sources.
    val nestedContribClass = providerFactory.function.parentClassOrNull ?: return null
    val originAnno =
      nestedContribClass.getAnnotation(MetroIds.ClassIds.metroOrigin.asSingleFqName())
    val originContext = originAnno?.originContextOrNull()
    val isContribProvider =
      originContext == MetroIds.StringNames.CONTRIBUTION_PROVIDER_ORIGIN_CONTEXT
    return if (isContribProvider) {
      originAnno.originOrNull()
    } else {
      null
    }
  }

/**
 * A binding that ancestors up to [depth] levels could build the same way. A read of it builds
 * [target]. That's the aliased binding for aliases and the binding itself otherwise.
 */
private class AncestorBuild(val target: IrTypeKey, val depth: Int)

/** Renders where a multibinding contribution is declared, preferring its contributing source. */
internal fun IrBinding.renderContributionLocation(): LocationDiagnostic {
  if (this is IrBinding.Provided) {
    val contribution =
      renderContributionLocationDiagnostic(
        short = true,
        shortLocation = MetroOptions.SystemProperties.SHORTEN_LOCATIONS,
      )
    if (contribution != null) {
      return contribution
    }
  }
  return renderLocationDiagnostic(underlineTypeKey = false)
}

/** The token for bindings a child graph reads from an ancestor graph's instance. */
private val IrBinding.parentToken: ParentContext.Token?
  get() =
    when (this) {
      is IrBinding.GraphDependency -> token
      is IrBinding.BoundInstance -> token
      else -> null
    }

internal val IrBinding.isParentOwned: Boolean
  get() = parentToken != null

/** A null consumer requires a getter for the dependency itself. */
private class ChildBindingReads {
  var childCount: Int = 0
  val consumers = mutableSetOf<IrTypeKey?>()
}

/** Includes dependencies reached through providers and lazy requests. */
internal fun keysReachableFrom(
  roots: Collection<IrTypeKey>,
  forwardAdjacency: Map<IrTypeKey, Set<IrTypeKey>>,
): Set<IrTypeKey> {
  val reached = HashSet<IrTypeKey>()
  val pending = ArrayDeque(roots)
  while (pending.isNotEmpty()) {
    val key = pending.removeLast()
    if (reached.add(key)) {
      pending.addAll(forwardAdjacency[key].orEmpty())
    }
  }
  return reached
}
