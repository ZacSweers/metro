// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.reporting

import dev.zacsweers.metro.compiler.graph.identity.AnnotationIdentity
import dev.zacsweers.metro.compiler.graph.identity.AnnotationValueIdentity
import dev.zacsweers.metro.compiler.graph.identity.ConstantKind
import dev.zacsweers.metro.compiler.graph.identity.TypeArgumentIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeKeyIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeKeyIdentityDecoder
import dev.zacsweers.metro.compiler.graph.identity.TypeKeyIdentityDecodingException
import dev.zacsweers.metro.gradle.analysis.AccessorMetadata
import dev.zacsweers.metro.gradle.analysis.BindingMetadata
import dev.zacsweers.metro.gradle.analysis.GraphMetadata
import dev.zacsweers.metro.graph.ExperimentalMetroGraphApi

private const val MULTIBINDING_ELEMENT_CLASS_ID = "dev/zacsweers/metro/internal/MultibindingElement"

/**
 * Picks the bindings a graph extension takes from its ancestor graphs, so a tool can generate a
 * `Dependencies` interface for turning the extension into a standalone `@DependencyGraph`.
 *
 * [graphs] are all graph reports of one compilation. Ancestors are found by following
 * [GraphMetadata.parentGraph], and descendants by the reverse.
 *
 * Walks start at the extension's roots and at the roots of every descendant extension. A walk only
 * follows reachable bindings. It emits a key when an ancestor above the target owns the binding.
 * That's a `GraphDependency` from a parent or a provider inherited from an ancestor. It keeps
 * walking through bindings the target or a descendant owns.
 *
 * Dependency checks for inherited providers follow these rules. A dependency is fine when an
 * ancestor owns it, when it's an ancestor graph instance (the provider's receiver), or when it's an
 * unscoped constructor-injected class whose own dependencies are fine. Ancestors build those
 * classes the same way. Any other binding that the target or a descendant owns resolves on the
 * parent side once the parent exposes the provider, so the accessor gets a note about it.
 */
@ExperimentalMetroGraphApi
public class GraphDependenciesResolver(graphs: List<GraphMetadata>) {
  private val contexts: List<ReportContext>
  private val reportsByExtension: Map<GraphExtensionType, List<ReportContext>>

  /** Problems with the reports themselves, like a `graphType` that doesn't decode. */
  public val problems: List<String>

  /** Every extension type with at least one report, sorted by FQ name. */
  public val extensionTypes: List<GraphExtensionType>

  init {
    val problems = mutableListOf<String>()
    contexts =
      graphs
        .sortedBy { it.graph }
        .map { report -> ReportContext(report, decodeExtensionType(report, problems)) }

    val contextsByGraph = contexts.associateBy { it.report.graph }
    for (context in contexts) {
      val parentName = context.report.parentGraph ?: continue
      val parent = contextsByGraph[parentName]
      if (parent == null) {
        problems += "${context.report.graph} names a parent graph with no report: $parentName."
        continue
      }
      context.parent = parent
      parent.children += context
    }

    val reportsByExtension = mutableMapOf<GraphExtensionType, MutableList<ReportContext>>()
    for (context in contexts) {
      val extensionType = context.extensionType ?: continue
      reportsByExtension.getOrPut(extensionType) { mutableListOf() } += context
    }
    this.reportsByExtension = reportsByExtension
    extensionTypes = reportsByExtension.keys.sorted()
    this.problems = problems
  }

  /**
   * Finds an extension by its dotted FQ name or, when it's unambiguous, by a dotted suffix of that
   * name on a segment boundary. A simple name like `ChildGraph` or a nested name like
   * `AppGraph.ChildGraph` both work.
   */
  public fun findExtension(name: String): GraphExtensionLookup {
    val query = name.trim()

    val exact = extensionTypes.filter { it.fqName == query }
    if (exact.size == 1) {
      return GraphExtensionLookup.Found(exact.single())
    }

    val bySuffix = extensionTypes.filter { it.fqName.endsWith(".$query") }
    return when (bySuffix.size) {
      0 -> GraphExtensionLookup.NotFound(extensionTypes)
      1 -> GraphExtensionLookup.Found(bySuffix.single())
      else -> GraphExtensionLookup.Ambiguous(bySuffix)
    }
  }

  /** Builds the interface spec for [target]. [target] must be one of [extensionTypes]. */
  public fun resolve(target: GraphExtensionType): GraphDependenciesSpec {
    val targetReports = reportsByExtension[target]
    requireNotNull(targetReports) { "No graph report for extension ${target.fqName}." }

    val collector = Collector()
    for (targetReport in targetReports) {
      val scope = TargetScope(targetReport)
      val visited = mutableSetOf<Pair<ReportContext, String>>()

      Walker(scope, targetReport, isDescendant = false, collector, visited).walkRoots()

      for (descendant in targetReport.descendants()) {
        Walker(scope, descendant, isDescendant = true, collector, visited).walkRoots()
      }
    }

    val notes = mutableListOf<String>()
    val parents = parentSpecs(target, targetReports, notes)
    notes += collector.notes
    val interfaceName = target.simpleNames.joinToString("") + "Dependencies"
    val generatedType = target.fqName.removeSuffix(target.relativeName) + interfaceName
    val accessors = nameAccessors(collector, targetReports, generatedType, notes)

    return GraphDependenciesSpec(
      extension = target,
      interfaceName = interfaceName,
      sourceFile = targetReports.firstNotNullOfOrNull { it.report.sourceFile },
      parents = parents,
      accessors = accessors,
      notes = notes,
    )
  }

  private fun parentSpecs(
    target: GraphExtensionType,
    targetReports: List<ReportContext>,
    notes: MutableList<String>,
  ): List<ParentGraphSpec> {
    val parents =
      targetReports
        .mapNotNull { it.parent }
        .distinctBy { it.userName }
        .map { parent ->
          ParentGraphSpec(
            graph = parent.userName,
            aggregationScopes = parent.report.aggregationScopes,
          )
        }
        .sortedBy { it.graph }

    if (parents.size > 1) {
      val names = parents.joinToString { it.graph }
      notes +=
        "${target.fqName} has ${parents.size} parent graphs ($names). Each parent must implement " +
          "the interface."
    }
    return parents
  }

  /**
   * Names the accessors. A direct parent's unwrapped root accessor for the same key keeps its name
   * and form, so the parent's declaration becomes an override. Other names come from [derivedName]
   * and avoid every member name the parents' reports list.
   */
  private fun nameAccessors(
    collector: Collector,
    targetReports: List<ReportContext>,
    generatedType: String,
    notes: MutableList<String>,
  ): List<DependencyAccessorSpec> {
    val parents = targetReports.mapNotNull { it.parent }.distinct().sortedBy { it.report.graph }
    // A contributed interface from a previous run is already visible in its parents.
    val declared =
      parents
        .flatMap { it.report.roots?.accessors.orEmpty() }
        .filter { it.declaringType != generatedType && it.name != null }
        .groupBy { it.name!! }
    val otherNames = parents.flatMapTo(mutableSetOf()) { it.otherMemberNames() }
    val reservedNames = otherNames + declared.keys

    // A name can be reused only if every parent declaring it agrees on the key and signature.
    val reusable =
      declared
        .filterKeys { name -> name !in otherNames }
        .values
        .mapNotNull { members -> members.map(::reusableAccessor).distinct().singleOrNull() }
        .groupBy { it.key }
    val usedNames = mutableSetOf<String>()

    val candidates =
      collector.accessors.values
        .filter { it.encodedKey !in collector.excludedKeys }
        .sortedBy { it.encodedKey }

    return candidates.mapNotNull { candidate ->
      val targets = candidate.qualifierTargets
      val allowsProperty = targets == null || AnnotationTarget.PROPERTY in targets
      val allowsGetter = targets != null && AnnotationTarget.PROPERTY_GETTER in targets
      val allowsFunction = targets == null || AnnotationTarget.FUNCTION in targets
      val canUseProperty = !candidate.requiresSuspend && (allowsProperty || allowsGetter)
      if (!canUseProperty && !allowsFunction) {
        notes +=
          "The qualifier on `${candidate.renderedKey}` can't annotate the required accessor. " +
            "Extend its @Target or expose the binding under a different qualifier."
        return@mapNotNull null
      }

      val matches =
        reusable[candidate.encodedKey].orEmpty().filter { accessor ->
          when {
            accessor.isProperty -> canUseProperty
            candidate.requiresSuspend -> allowsFunction && accessor.isSuspend
            else -> allowsFunction
          }
        }
      val match = matches.firstOrNull()
      if (match != null && matches.size > 1) {
        val forms = matches.joinToString { it.describe() }
        notes +=
          "Parents declare ${candidate.renderedKey} with different accessors ($forms). The " +
            "interface uses ${match.describe()}."
      }

      val name =
        match?.name ?: uniqueName(derivedName(candidate.identity), reservedNames, usedNames)
      val isProperty = match?.isProperty ?: canUseProperty
      DependencyAccessorSpec(
        key = candidate.identity,
        renderedKey = candidate.renderedKey,
        qualifierParameters = candidate.qualifierParameters,
        name = name,
        isProperty = isProperty,
        isSuspend = match?.isSuspend ?: candidate.requiresSuspend,
        qualifierOnGetter = isProperty && !allowsProperty,
        overridesParentAccessor = match != null,
        ownerGraphs = candidate.sortedOwners(targetReports),
        scope = candidate.scope,
        isForDescendant = candidate.isForDescendant,
        notes = candidate.notes.toList(),
      )
    }
  }

  /** Accessor keys and notes, merged across every walk of one target. */
  private class Collector {
    val accessors = mutableMapOf<String, AccessorCandidate>()

    /** Keys that no accessor can cover. Each has a note in [notes]. */
    val excludedKeys = mutableSetOf<String>()

    /** Things to change by hand, in the order they're found. */
    val notes = mutableSetOf<String>()

    fun emit(
      binding: BindingMetadata,
      owners: Collection<String>,
      scope: String?,
      isDescendant: Boolean,
      note: String? = null,
    ) {
      val existing = accessors[binding.key]
      if (existing != null) {
        existing.owners += owners
        existing.requiresSuspend = existing.requiresSuspend || binding.requiresSuspend
        existing.isForDescendant = existing.isForDescendant && isDescendant
        if (note != null) {
          existing.notes += note
        }
        return
      }

      val identity =
        try {
          TypeKeyIdentityDecoder.decodeKey(binding.key)
        } catch (e: TypeKeyIdentityDecodingException) {
          notes += "Add an accessor for `${binding.renderedKey}` by hand. ${e.message}."
          return
        }

      // Multibinding contributions are internal keys. Only their aggregate can be exposed.
      if (identity.qualifier?.classId == MULTIBINDING_ELEMENT_CLASS_ID) {
        return
      }

      val inexpressible = inexpressiblePart(identity)
      if (inexpressible != null) {
        notes +=
          "`${binding.renderedKey}` uses $inexpressible, which a generated interface can't " +
            "declare. Expose it from the parent with a concrete type and add an accessor for it."
        return
      }

      accessors[binding.key] =
        AccessorCandidate(
          encodedKey = binding.key,
          identity = identity,
          renderedKey = binding.renderedKey,
          qualifierParameters = binding.qualifierParameters,
          qualifierTargets = binding.qualifierTargets,
          requiresSuspend = binding.requiresSuspend,
          owners = owners.toMutableSet(),
          scope = scope,
          isForDescendant = isDescendant,
          notes = listOfNotNull(note).toMutableSet(),
        )
    }

    /** Keeps [key] out of the interface and tells the user what to do instead. */
    fun exclude(key: String, note: String) {
      excludedKeys += key
      notes += note
    }
  }

  private class AccessorCandidate(
    val encodedKey: String,
    val identity: TypeKeyIdentity,
    val renderedKey: String,
    val qualifierParameters: List<String>?,
    val qualifierTargets: Set<AnnotationTarget>?,
    var requiresSuspend: Boolean,
    val owners: MutableSet<String>,
    val scope: String?,
    var isForDescendant: Boolean,
    val notes: MutableSet<String>,
  ) {
    /** Sorts owners by distance from the nearest target report, then by name. */
    fun sortedOwners(targetReports: List<ReportContext>): List<String> {
      fun depth(owner: String): Int {
        val depths = targetReports.mapNotNull { report ->
          report.ancestors().indexOfFirst { it.matches(owner) }.takeIf { it >= 0 }
        }
        return depths.minOrNull() ?: Int.MAX_VALUE
      }
      return owners.sortedWith(compareBy<String>({ depth(it) }, { it }))
    }
  }

  /** The ancestors above one report of the target extension. */
  private class TargetScope(val targetReport: ReportContext) {
    val ancestors: List<ReportContext> = targetReport.ancestors()
    private val ancestorsByInstanceKey = ancestors.associateBy { it.report.key }

    fun isAbove(owner: String): Boolean = ancestors.any { it.matches(owner) }

    fun ancestorFor(owner: String): ReportContext? = ancestors.firstOrNull { it.matches(owner) }

    /** Finds the report between [walked] and the target, inclusive, that owns [owner]. */
    fun ownedContextFor(walked: ReportContext, owner: String): ReportContext? {
      var current: ReportContext? = walked
      while (current != null) {
        if (current.matches(owner)) {
          return current
        }
        if (current === targetReport) {
          return null
        }
        current = current.parent
      }
      return null
    }

    /**
     * Returns the ancestor whose graph instance [key] is, directly or through synthetic aliases. It
     * returns null for any other key.
     */
    fun ancestorInstance(context: ReportContext, key: String): ReportContext? {
      var currentKey = key
      val seen = mutableSetOf<String>()
      while (seen.add(currentKey)) {
        val binding = context.bindings[currentKey] ?: return null
        when (binding.bindingKind) {
          BindingKinds.BOUND_INSTANCE -> {
            return ancestorsByInstanceKey[currentKey]
          }
          BindingKinds.ALIAS -> {
            val target = binding.aliasTarget
            if (target == null) {
              return null
            }
            if (!binding.isSynthetic) {
              return null
            }
            currentKey = target
          }
          else -> {
            return null
          }
        }
      }
      return null
    }

    /** The ancestor that owns [binding], or null when the walked report owns it. */
    fun ownerOf(binding: BindingMetadata): String? {
      val inheritedFrom = binding.inheritedFrom
      if (inheritedFrom != null) {
        return inheritedFrom
      }

      val dependency = binding.graphDependency ?: return null
      if (!dependency.fromParent) {
        return null
      }
      return dependency.ownerGraph ?: dependency.ownerKey
    }
  }

  /** Walks one report's roots for one target report. */
  private class Walker(
    private val scope: TargetScope,
    private val root: ReportContext,
    private val isDescendant: Boolean,
    private val collector: Collector,
    private val visited: MutableSet<Pair<ReportContext, String>>,
  ) {
    fun walkRoots() {
      val roots = root.report.roots ?: return

      // Inherited multibinding requests are an ancestor's accessors. They aren't this graph's
      // roots.
      for (accessor in roots.accessors) {
        if (accessor.isInherited) {
          continue
        }
        visit(root, accessor.key)
      }

      for (injector in roots.injectors) {
        visit(root, injector.key)
      }

      for (factory in roots.implicitAssistedFactories) {
        for (dependency in factory.dependencies) {
          visit(root, dependency.key)
        }
      }

      for (callback in roots.lifecycleCallbacks) {
        for (parameter in callback.parameters) {
          visit(root, parameter.request.key)
        }
      }
    }

    private fun visit(context: ReportContext, key: String) {
      if (!visited.add(context to key)) {
        return
      }

      // Keys with no entry are unused defaults or absent optionals.
      val binding = context.bindings[key] ?: return

      // The ancestor graph can expose itself, so it's an accessor like any other binding.
      val ancestor = scope.ancestorInstance(context, key)
      if (ancestor != null) {
        val note =
          "`${context.userName}` injects the `${ancestor.userName}` graph itself. Consider " +
            "injecting the bindings it uses."
        collector.emit(binding, listOf(ancestor.userName), scope = null, isDescendant, note)
        return
      }

      val owner = scope.ownerOf(binding)
      when {
        owner != null -> visitAncestorOwned(context, binding, owner)
        binding.bindingKind == BindingKinds.GRAPH_DEPENDENCY -> {
          // An `@Includes` dependency of this graph. The standalone graph keeps it.
        }
        binding.bindingKind == BindingKinds.BOUND_INSTANCE -> {
          // This graph's own instance or factory input. The standalone graph keeps it too.
        }
        binding.bindingKind == BindingKinds.MULTIBINDING -> visitMultibinding(context, binding)
        else -> visitDependencies(context, binding)
      }
    }

    private fun visitAncestorOwned(
      context: ReportContext,
      binding: BindingMetadata,
      owner: String,
    ) {
      val isGraphDependency = binding.bindingKind == BindingKinds.GRAPH_DEPENDENCY

      if (!scope.isAbove(owner)) {
        // The target or an extension between it and this report owns the binding.
        val ownerContext = scope.ownedContextFor(context, owner)
        if (ownerContext == null) {
          collector.notes +=
            "${context.report.graph} names $owner as the owner of ${binding.renderedKey}, but " +
              "no ancestor report matches that name. The binding is treated as the extension's own."
        }

        if (!isGraphDependency) {
          visitDependencies(context, binding)
        } else if (ownerContext != null && ownerContext !== context) {
          visit(ownerContext, binding.key)
        }
        return
      }

      if (isGraphDependency) {
        val ownerBinding = scope.ancestorFor(owner)?.bindings?.get(binding.key)
        collector.emit(binding, listOf(owner), ownerBinding?.scope, isDescendant)
        return
      }

      val conflict = findExtensionOwnedDependency(context, binding)
      val note = conflict?.let {
        "This provider depends on `${it.renderedKey}`, which `${context.userName}` provides " +
          "itself. `$owner` must provide it too, or move this provider into the standalone graph."
      }
      collector.emit(binding, listOf(owner), binding.scope, isDescendant, note)
    }

    /**
     * Emits the aggregate when ancestors provide every contribution. A mix of ancestor and
     * extension contributions gets a note instead. An included accessor for the whole collection
     * next to the graph's own contributions is a `Metro/MultibindingConflict` error.
     */
    private fun visitMultibinding(context: ReportContext, binding: BindingMetadata) {
      val sourceKeys = binding.multibinding?.sources ?: binding.dependencies.map { it.key }
      val ancestorSources = mutableListOf<Pair<BindingMetadata, String>>()
      val ownSources = mutableListOf<BindingMetadata>()

      for (sourceKey in sourceKeys) {
        val source = context.bindings[sourceKey] ?: continue
        val owner = scope.ownerOf(source)
        if (owner == null) {
          ownSources += source
        } else if (scope.isAbove(owner)) {
          ancestorSources += source to owner
        } else {
          ownSources += source
        }
      }

      val hasAncestorSources = ancestorSources.isNotEmpty()
      val hasOwnSources = ownSources.isNotEmpty()

      if (hasAncestorSources && hasOwnSources) {
        val owners = ancestorSources.map { "`${it.second}`" }.distinct().sorted().joinToString()
        collector.exclude(
          binding.key,
          "Both $owners and `${context.userName}` contribute to `${binding.renderedKey}`. A graph " +
            "can't include the whole collection and also contribute to it, so move the " +
            "contributions from $owners into the standalone graph.",
        )
      } else if (hasAncestorSources) {
        emitAncestorMultibinding(context, binding, ancestorSources)
      }

      for (source in ownSources) {
        visit(context, source.key)
      }
    }

    private fun emitAncestorMultibinding(
      context: ReportContext,
      binding: BindingMetadata,
      sources: List<Pair<BindingMetadata, String>>,
    ) {
      val note = sources.firstNotNullOfOrNull { (source, owner) ->
        contributionNote(context, source, owner)
      }
      collector.emit(binding, sources.map { it.second }, scope = null, isDescendant, note)
    }

    /** Explains an ancestor's contribution that depends on a binding the extension provides. */
    private fun contributionNote(
      context: ReportContext,
      source: BindingMetadata,
      owner: String,
    ): String? {
      val conflict = findExtensionOwnedDependency(context, source)
      if (conflict == null) {
        return null
      }

      return "The contribution `${source.declaration ?: source.nameHint}` depends on " +
        "`${conflict.renderedKey}`, which `${context.userName}` provides itself. `$owner` must " +
        "provide it too, or move the contribution into the standalone graph."
    }

    private fun visitDependencies(context: ReportContext, binding: BindingMetadata) {
      for (key in binding.dependencyKeys()) {
        visit(context, key)
      }
    }

    /**
     * Returns a binding that [binding] depends on, directly or transitively, that the target or a
     * descendant owns in a way that changes behavior. See the class docs for the rules.
     */
    private fun findExtensionOwnedDependency(
      context: ReportContext,
      binding: BindingMetadata,
    ): BindingMetadata? {
      val seen = mutableSetOf<String>()
      val pending = ArrayDeque(binding.dependencyKeys())

      while (pending.isNotEmpty()) {
        val key = pending.removeFirst()
        if (!seen.add(key)) {
          continue
        }

        val dependency = context.bindings[key] ?: continue
        if (scope.ancestorInstance(context, key) != null) {
          continue
        }

        when (dependencyOwnership(context, dependency)) {
          Ownership.Ancestor -> {}
          Ownership.AncestorProvider,
          Ownership.Transparent -> pending.addAll(dependency.dependencyKeys())
          Ownership.Extension -> return dependency
        }
      }
      return null
    }

    private fun dependencyOwnership(
      context: ReportContext,
      dependency: BindingMetadata,
    ): Ownership {
      val owner = scope.ownerOf(dependency)
      if (owner != null) {
        val isAbove = scope.isAbove(owner)
        val isGraphDependency = dependency.bindingKind == BindingKinds.GRAPH_DEPENDENCY
        return when {
          !isAbove -> Ownership.Extension
          // A scoped ancestor instance resolves entirely on the ancestor side.
          isGraphDependency -> Ownership.Ancestor
          // The ancestor's copy would resolve these dependencies itself, so they must match too.
          else -> Ownership.AncestorProvider
        }
      }

      return when (dependency.bindingKind) {
        BindingKinds.CONSTRUCTOR_INJECTED,
        BindingKinds.OBJECT_CLASS -> {
          if (dependency.isScoped) {
            Ownership.Extension
          } else {
            Ownership.Transparent
          }
        }
        BindingKinds.ALIAS -> {
          if (dependency.isSynthetic) {
            Ownership.Transparent
          } else {
            Ownership.Extension
          }
        }
        BindingKinds.MULTIBINDING -> multibindingOwnership(context, dependency)
        BindingKinds.ASSISTED_FACTORY,
        BindingKinds.MEMBERS_INJECTED,
        BindingKinds.CUSTOM_WRAPPER -> Ownership.Transparent
        BindingKinds.ABSENT -> Ownership.Ancestor
        else -> Ownership.Extension
      }
    }

    /**
     * Sources that ancestors provide are inherited providers, so their dependencies get checked.
     */
    private fun multibindingOwnership(
      context: ReportContext,
      dependency: BindingMetadata,
    ): Ownership {
      val sources = dependency.multibinding?.sources.orEmpty()
      val allFromAncestors = sources.all { sourceKey -> isAncestorSource(context, sourceKey) }
      return if (allFromAncestors) {
        Ownership.Transparent
      } else {
        Ownership.Extension
      }
    }

    private fun isAncestorSource(context: ReportContext, sourceKey: String): Boolean {
      val source = context.bindings[sourceKey] ?: return false
      val owner = scope.ownerOf(source) ?: return false
      return scope.isAbove(owner)
    }
  }

  private enum class Ownership {
    /** An ancestor owns the instance. Its dependencies don't matter. */
    Ancestor,

    /** An inherited provider. Its dependencies must also be ancestor-owned. */
    AncestorProvider,

    /** Builds the same way on either side when its dependencies do. */
    Transparent,

    /** The target or a descendant owns it. */
    Extension,
  }

  private class ReportContext(val report: GraphMetadata, val extensionType: GraphExtensionType?) {
    /** The user-declared FQ name. Root graph reports use it as their graph name. */
    val userName: String = extensionType?.fqName ?: report.graph
    val bindings: Map<String, BindingMetadata> = report.bindings.associateBy { it.key }
    var parent: ReportContext? = null
    val children = mutableListOf<ReportContext>()

    private val names = setOf(userName, report.graph, report.key)

    /** Matches the forms reports use to name a graph: its user name, report name, or key. */
    fun matches(name: String): Boolean = name in names

    /** Ancestors from the parent upward. */
    fun ancestors(): List<ReportContext> {
      val ancestors = mutableListOf<ReportContext>()
      var current = parent
      while (current != null) {
        // Guards against a malformed parent cycle.
        val isRepeat = current in ancestors || current === this
        if (isRepeat) {
          break
        }
        ancestors += current
        current = current.parent
      }
      return ancestors
    }

    /** Descendants in breadth-first order. */
    fun descendants(): List<ReportContext> {
      val descendants = mutableListOf<ReportContext>()
      val pending = ArrayDeque(children)
      while (pending.isNotEmpty()) {
        val next = pending.removeFirst()
        if (next in descendants || next === this) {
          continue
        }
        descendants += next
        pending.addAll(next.children)
      }
      return descendants
    }

    /** Other root members reserve names but cannot serve as dependency accessors. */
    fun otherMemberNames(): List<String> {
      val roots = report.roots
      val extensions = report.extensions
      return buildList {
        roots?.injectors?.mapNotNullTo(this) { it.name }
        roots?.implicitAssistedFactories?.mapTo(this) { it.name }
        roots?.lifecycleCallbacks?.mapTo(this) { it.declaration.substringAfterLast('.') }
        extensions?.accessors?.mapNotNullTo(this) { it.name }
        extensions?.factoryAccessors?.mapNotNullTo(this) { it.name }
      }
    }
  }

  /** A `@Multibinds` declaration must stay separate from the new interface's request. */
  private fun reusableAccessor(accessor: AccessorMetadata): ReusedAccessor? {
    val name = accessor.name ?: return null
    val declaration = !accessor.isInherited && !accessor.isMultibinds
    if (!declaration || accessor.wrapperType != null) {
      return null
    }

    return ReusedAccessor(accessor.key, name, accessor.isProperty, accessor.isSuspend)
  }

  private data class ReusedAccessor(
    val key: String,
    val name: String,
    val isProperty: Boolean,
    val isSuspend: Boolean,
  ) {
    fun describe(): String {
      return when {
        isProperty -> "val $name"
        isSuspend -> "suspend fun $name()"
        else -> "fun $name()"
      }
    }
  }

  private companion object {
    fun decodeExtensionType(
      report: GraphMetadata,
      problems: MutableList<String>,
    ): GraphExtensionType? {
      val graphType = report.graphType ?: return null

      val type =
        try {
          TypeKeyIdentityDecoder.decodeKey(graphType).type
        } catch (e: TypeKeyIdentityDecodingException) {
          problems += "${report.graph} has a graphType that doesn't decode: ${e.message}"
          return null
        }

      if (type !is TypeIdentity.Class) {
        problems += "${report.graph} has a graphType that isn't a class: $graphType"
        return null
      }
      return GraphExtensionType(type.classId)
    }
  }
}

/** The `bindingKind` strings reports write. They're the compiler's binding class names. */
private object BindingKinds {
  const val ABSENT = "Absent"
  const val ALIAS = "Alias"
  const val ASSISTED_FACTORY = "AssistedFactory"
  const val BOUND_INSTANCE = "BoundInstance"
  const val CONSTRUCTOR_INJECTED = "ConstructorInjected"
  const val CUSTOM_WRAPPER = "CustomWrapper"
  const val GRAPH_DEPENDENCY = "GraphDependency"
  const val MEMBERS_INJECTED = "MembersInjected"
  const val MULTIBINDING = "Multibinding"
  const val OBJECT_CLASS = "ObjectClass"
}

/**
 * Every key this binding requests. Assisted factories list their target's dependencies separately,
 * and an alias's target is added when its dependencies leave it out.
 */
private fun BindingMetadata.dependencyKeys(): List<String> {
  val keys = dependencies.mapTo(mutableListOf()) { it.key }
  assistedTarget?.dependencies?.mapTo(keys) { it.key }

  val target = aliasTarget
  if (target != null && target !in keys) {
    keys += target
  }
  return keys
}

/** Describes the first part of [identity] that Kotlin source can't spell, or returns null. */
private fun inexpressiblePart(identity: TypeKeyIdentity): String? {
  val qualifier = identity.qualifier
  val qualifierPart = qualifier?.let { inexpressiblePart(it) }
  return qualifierPart ?: inexpressiblePart(identity.type)
}

private fun inexpressiblePart(type: TypeIdentity): String? {
  return when (type) {
    is TypeIdentity.Class -> {
      type.arguments.firstNotNullOfOrNull { argument ->
        when (argument) {
          is TypeArgumentIdentity.Star -> null
          is TypeArgumentIdentity.Projection -> inexpressiblePart(argument.type)
        }
      }
    }
    is TypeIdentity.TypeParameter -> "a type parameter"
    is TypeIdentity.Flexible -> "a platform type"
    is TypeIdentity.Intersection -> "an intersection type"
    is TypeIdentity.Unresolved -> "an unresolved type"
  }
}

private fun inexpressiblePart(annotation: AnnotationIdentity): String? {
  return annotation.arguments.firstNotNullOfOrNull { inexpressiblePart(it) }
}

private fun inexpressiblePart(value: AnnotationValueIdentity): String? {
  return when (value) {
    is AnnotationValueIdentity.Absent -> "a qualifier argument with no value"
    is AnnotationValueIdentity.Unresolved -> "an unresolved qualifier argument"
    is AnnotationValueIdentity.ClassLiteral -> inexpressiblePart(value.type)
    is AnnotationValueIdentity.Array ->
      value.elements.firstNotNullOfOrNull { inexpressiblePart(it) }
    is AnnotationValueIdentity.Nested -> inexpressiblePart(value.annotation)
    is AnnotationValueIdentity.Constant,
    is AnnotationValueIdentity.EnumEntry -> null
  }
}

/**
 * Derives a lowerCamel accessor name from a key.
 *
 * The type part joins a class's nested simple names. Type arguments follow `Of` and are joined by
 * `And`, so `Map<String, Int>` becomes `mapOfStringAndInt`. That matches the compiler's name hints.
 * A `Named` qualifier's string value goes in front, so `@Named("api") String` becomes `apiString`.
 * Other qualifiers put their simple name in front, so `@Tags(...) Int` becomes `tagsInt`.
 */
internal fun derivedName(identity: TypeKeyIdentity): String {
  val typePart = typeNamePart(identity.type)
  val qualifierPart = identity.qualifier?.let { qualifierNamePart(it) }

  val name =
    if (qualifierPart.isNullOrEmpty()) {
      typePart
    } else {
      qualifierPart + typePart.replaceFirstChar { it.uppercaseChar() }
    }
  return lowerCamel(name)
}

private fun typeNamePart(type: TypeIdentity): String {
  return when (type) {
    is TypeIdentity.Class -> {
      val base =
        type.classId.substringAfterLast('/').split('.').joinToString("") { identifierPart(it) }
      if (type.arguments.isEmpty()) {
        base
      } else {
        val arguments =
          type.arguments.joinToString("And") { argument ->
            when (argument) {
              is TypeArgumentIdentity.Star -> "Star"
              is TypeArgumentIdentity.Projection ->
                typeNamePart(argument.type).replaceFirstChar { it.uppercaseChar() }
            }
          }
        "${base}Of$arguments"
      }
    }
    is TypeIdentity.TypeParameter -> identifierPart(type.name)
    is TypeIdentity.Flexible -> typeNamePart(type.lower)
    is TypeIdentity.Intersection,
    is TypeIdentity.Unresolved -> "value"
  }
}

private fun qualifierNamePart(qualifier: AnnotationIdentity): String {
  val simpleName = qualifier.classId.substringAfterLast('/').substringAfterLast('.')
  val value = qualifier.arguments.firstOrNull()
  val stringValue =
    if (value is AnnotationValueIdentity.Constant && value.kind == ConstantKind.String) {
      value.value
    } else {
      null
    }

  val isNamed = simpleName == "Named"
  if (isNamed && stringValue != null) {
    val namePart = identifierPart(stringValue)
    val startsWithLetter = namePart.firstOrNull()?.isLetter() == true
    if (startsWithLetter) {
      return namePart
    }
  }
  return identifierPart(simpleName)
}

private val NON_IDENTIFIER_CHARS = Regex("[^\\p{L}\\p{Nd}]+")

/** Joins the letter and digit runs of [text] in UpperCamel form. */
private fun identifierPart(text: String): String {
  return text
    .split(NON_IDENTIFIER_CHARS)
    .filter { it.isNotEmpty() }
    .joinToString("") { part -> part.replaceFirstChar { it.uppercaseChar() } }
}

/**
 * Lowercases a leading capital run. An acronym keeps its last capital, so `URLCache` becomes
 * `urlCache`.
 */
private fun lowerCamel(name: String): String {
  if (name.isEmpty()) {
    return "value"
  }

  val upperRun = name.takeWhile { it.isUpperCase() }.length
  val lowered =
    when {
      upperRun == 0 -> name
      upperRun == name.length -> name.lowercase()
      upperRun == 1 -> name.replaceFirstChar { it.lowercaseChar() }
      else -> name.substring(0, upperRun - 1).lowercase() + name.substring(upperRun - 1)
    }

  val startsWithLetter = lowered.first().isLetter()
  return if (startsWithLetter) {
    lowered
  } else {
    "value${lowered.replaceFirstChar { it.uppercaseChar() }}"
  }
}

/** Returns [base], or [base] with the smallest suffix from 2 up that's free. */
private fun uniqueName(base: String, reserved: Set<String>, used: MutableSet<String>): String {
  var candidate = base
  var suffix = 2
  while (candidate in reserved || candidate in used) {
    candidate = "$base$suffix"
    suffix++
  }
  used += candidate
  return candidate
}
