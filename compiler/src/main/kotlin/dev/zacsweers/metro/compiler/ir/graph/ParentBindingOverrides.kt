// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnostic
import dev.zacsweers.metro.compiler.diagnostics.MetroSeverity
import dev.zacsweers.metro.compiler.graph.LocationDiagnostic
import dev.zacsweers.metro.compiler.graph.parentBindingOverrideDiagnostic
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.findInjectableConstructor
import dev.zacsweers.metro.compiler.ir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.renderForDiagnostic
import dev.zacsweers.metro.compiler.ir.renderLocationDiagnostic
import dev.zacsweers.metro.compiler.ir.renderSourceLocation
import dev.zacsweers.metro.compiler.ir.toDiagnosticSpan
import dev.zacsweers.metro.compiler.ir.toUnknownLocationContext
import dev.zacsweers.metro.compiler.ir.trackClassLookup
import dev.zacsweers.metro.compiler.metroAnnotations
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.util.isObject

/** A binding that replaces a declaration in the nearest ancestor that provides its key. */
internal class ParentBindingOverride(
  val typeKey: IrTypeKey,
  val owner: GraphNode,
  val declarations: List<IrBinding>,
  val inheritedLocations: List<LocationDiagnostic>,
  val inheritsInjectedClass: Boolean = false,
) {
  val reportTarget: IrDeclaration?
    get() {
      val first = declarations.first()
      val explicit = (first as? IrBinding.ConstructorInjected)?.explicitBinding
      return explicit?.resolveSourceDeclaration()?.first ?: first.reportableDeclaration
    }

  context(context: IrMetroContext)
  fun toDiagnostic(node: GraphNode, severity: MetroSeverity): MetroDiagnostic {
    val locations = declarations.map { it.overrideLocation() }
    val notes = (locations + inheritedLocations).flatMap { it.notes }.distinct()

    return parentBindingOverrideDiagnostic(
      typeKey = typeKey,
      severity = severity,
      graphName = node.originalTypeKey.renderDiagnostic(short = true),
      ancestorGraphName = owner.originalTypeKey.renderDiagnostic(short = true),
      locations = locations.map { it.toLocatedItem() },
      inheritedLocations = inheritedLocations.map { it.toLocatedItem() },
      extraNotes = notes,
      ancestorBindingCanBePrivate = !inheritsInjectedClass,
    )
  }
}

/** A parameterless `@Binds` declares a constructor binding at the binds function. */
context(context: IrMetroContext)
private fun IrBinding.overrideLocation(): LocationDiagnostic {
  val explicit = (this as? IrBinding.ConstructorInjected)?.explicitBinding
  if (explicit != null) {
    return explicit.renderLocationDiagnostic(
      short = false,
      shortLocation = MetroOptions.SystemProperties.SHORTEN_LOCATIONS,
      parameters = Parameters.empty(),
    )
  }

  if (this is IrBinding.GraphDependency && getter != null) {
    return getter.renderLocationDiagnostic()
  }

  return renderLocationDiagnostic(underlineTypeKey = false)
}

/**
 * Compares declarations after each graph has selected its contributions. Both copied bindings and
 * bindings that stay in a parent graph have an entry in the declaring graph's lookup. Generic
 * providers live in a separate index and use `derivedBindingOverlapSeverity`.
 */
internal class ParentBindingOverrideResolver(
  private val context: IrMetroContext,
  private val node: GraphNode.Local,
  private val lookup: BindingLookup,
  private val lookupFor: (GraphNode) -> BindingLookup,
) {
  fun resolve(): List<ParentBindingOverride> {
    return node.directlyProvidedKeys
      .mapNotNull { key ->
        if (key.multibindingKeyData != null || key in node.dynamicTypeKeys) {
          return@mapNotNull null
        }

        val declarations = lookup.declarationsFor(key)
        if (declarations.isEmpty()) {
          return@mapNotNull null
        }

        resolveOverride(key, declarations)
      }
      .sortedBy { it.typeKey }
  }

  private fun resolveOverride(
    key: IrTypeKey,
    declarations: List<IrBinding>,
  ): ParentBindingOverride? {
    // GraphNode lists ancestors nearest first. A private declaration is only visible to its owner.
    for (ancestor in node.allParentGraphs.values) {
      if (key in ancestor.graphPrivateKeys) {
        continue
      }

      if (ancestor is GraphNode.Local && key in ancestor.dynamicTypeKeys) {
        return null
      }

      val inherited = lookupFor(ancestor).declarationsFor(key)
      if (inherited.isEmpty()) {
        continue
      }

      // A binding container can supply the same declaration at both levels.
      val shared = declarations.any { local -> inherited.any { local.isSameDeclarationAs(it) } }
      if (shared) {
        return null
      }

      val locations = with(context) { inherited.map { it.overrideLocation() } }
      return ParentBindingOverride(key, ancestor, declarations, locations)
    }

    // A parameterless @Binds restates the class's own binding.
    if (declarations.all { it is IrBinding.ConstructorInjected }) {
      return null
    }

    val injected = with(context) { scopedInjectedClassFor(key, node.sourceGraph) } ?: return null
    val scope = injected.annotations.scope ?: return null
    if (scope in node.scopes) {
      return null
    }

    val owner = node.allParentGraphs.values.firstOrNull { scope in it.scopes } ?: return null
    if (key in owner.graphPrivateKeys) {
      return null
    }

    val location = with(context) { injected.renderLocation() }
    return ParentBindingOverride(
      key,
      owner,
      declarations,
      listOf(location),
      inheritsInjectedClass = true,
    )
  }

  private fun IrBinding.isSameDeclarationAs(other: IrBinding): Boolean {
    return when {
      this is IrBinding.Provided && other is IrBinding.Provided ->
        providerFactory.callableId == other.providerFactory.callableId
      this is IrBinding.Alias && other is IrBinding.Alias ->
        bindsCallable?.callableId == other.bindsCallable?.callableId
      this is IrBinding.ConstructorInjected && other is IrBinding.ConstructorInjected ->
        explicitBinding?.callableId == other.explicitBinding?.callableId
      else -> reportableDeclaration != null && reportableDeclaration == other.reportableDeclaration
    }
  }
}

/**
 * A scoped `@Inject` class. No graph declares it. The ancestor that owns its scope keeps the one
 * instance, so it's inherited like that ancestor's scoped `@Provides`.
 */
private class ScopedInjectedClass(
  val irClass: IrClass,
  val annotations: MetroAnnotations<IrAnnotation>,
) {
  context(context: IrMetroContext)
  fun renderLocation(): LocationDiagnostic {
    val shortLocation = MetroOptions.SystemProperties.SHORTEN_LOCATIONS
    val location = irClass.renderSourceLocation(short = shortLocation)
    val unknownLocationContext =
      if (location == null) {
        irClass.toUnknownLocationContext()
      } else {
        null
      }

    val description = buildString {
      irClass.renderForDiagnostic(
        short = false,
        annotations = annotations,
        underlineTypeKey = false,
      )
    }

    return LocationDiagnostic(
      location = location ?: LocationDiagnostic.NO_SOURCE_LOCATION,
      description = description,
      span = irClass.toDiagnosticSpan(shortDisplayPath = shortLocation),
      locationContext = unknownLocationContext?.description,
      notes = unknownLocationContext?.notes.orEmpty(),
    )
  }
}

/**
 * Returns [key]'s class when it's a scoped `@Inject` class that provides the key itself. This
 * applies the same rules as [BindingLookup]'s class lookup, and it registers no binding.
 *
 * [callingGraph] is the graph whose diagnostics depend on the answer.
 */
context(context: IrMetroContext)
private fun scopedInjectedClassFor(
  key: IrTypeKey,
  callingGraph: IrClass,
): ScopedInjectedClass? {
  // A star leaves the constructor's type argument unknown.
  if (key.type.isNullable() || key.hasStarArgument) {
    return null
  }

  val irClass = key.type.rawTypeOrNull()
  if (irClass == null || irClass.isObject) {
    return null
  }

  // The answer depends on the class's annotations, so the graph recompiles when they change.
  val classId = irClass.classId
  if (classId != null) {
    trackClassLookup(callingGraph, classId)
  }

  val classIds = context.metroSymbols.classIds
  val annotations = irClass.metroAnnotations(classIds)
  if (annotations.scope == null || annotations.isAssistedInject) {
    return null
  }

  // A class only provides a qualified key when it carries that same qualifier.
  val requestQualifier = key.qualifier
  val hasOtherQualifier = requestQualifier != null && requestQualifier != annotations.qualifier
  if (hasOtherQualifier) {
    return null
  }

  val constructor = irClass.findInjectableConstructor(onlyUsePrimaryConstructor = false)
  if (constructor == null) {
    return null
  }

  // An assisted-inject class is only reachable through its factory.
  val isAssistedInject = constructor.isAnnotatedWithAny(classIds.assistedInjectAnnotations)
  val hasAssistedParameters =
    constructor.regularParameters.any { it.isAnnotatedWithAny(classIds.assistedAnnotations) }
  if (isAssistedInject || hasAssistedParameters) {
    return null
  }

  return ScopedInjectedClass(irClass, annotations)
}
