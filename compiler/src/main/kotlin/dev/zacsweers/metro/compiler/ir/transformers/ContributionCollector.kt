// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.ir.BindingContainer
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.LocalContributions
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.contributionMarkerScopeOrNull
import dev.zacsweers.metro.compiler.ir.isBindingContainer
import dev.zacsweers.metro.compiler.ir.requireScope
import dev.zacsweers.metro.compiler.ir.scopeAnnotations
import dev.zacsweers.metro.compiler.ir.transformers.ContributionIrTransformer.Contribution
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.overrides.isEffectivelyPrivate
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.name.ClassId

/**
 * Collects the classes contributed to each scope. IR-only compilation has no FIR markers, so those
 * classes are synthesized here and included in the following container pass.
 */
internal class ContributionCollector(
  context: IrMetroContext,
  private val generator: ContributionIrTransformer,
  traceScope: TraceScope,
) : IrMetroContext by context, TraceScope by traceScope {
  private val contributions = LocalContributions.Builder()
  private val candidates = mutableMapOf<IrClass, MutableList<ClassId>>()
  val graphs = mutableListOf<IrClass>()
  private val firMarkers = mutableListOf<IrClass>()
  private val sources = mutableMapOf<IrClass, Set<Contribution>>()
  private val generatedContainers = mutableListOf<IrClass>()

  fun collect(declaration: IrClass, isGraph: Boolean, isContainer: Boolean) {
    trace("Visit ${declaration.name}") {
      when {
        declaration.origin == Origins.MetroContributionClassDeclaration -> {
          firMarkers += declaration
        }

        isGraph -> {
          graphs += declaration
        }

        isContainer -> {
          trace("Collect contributions from container") {
            val annotations =
              declaration.annotationsIn(metroSymbols.classIds.contributesToAnnotations)
            for (annotation in annotations) {
              contributions.addBindingContainerContribution(annotation.requireScope(), declaration)
            }
          }
        }

        options.generateClassesInIr && !declaration.isEffectivelyPrivate() -> {
          val bindings = generator.findContributions(declaration)
          if (bindings != null) {
            sources[declaration] = bindings
          }
        }
      }
    }
  }

  /** Contributions can depend on mirrors, injectors and assisted factories from later files. */
  fun generate(): List<IrClass> {
    for (marker in firMarkers) {
      trace("Transform and collect contribution") { collectFirMarker(marker) }
      generatedContainers += marker
    }

    for ((declaration, bindings) in sources) {
      trace("Collect contributions from source class") { collectSourceClass(declaration, bindings) }
    }

    return generatedContainers
  }

  private fun collectFirMarker(declaration: IrClass) {
    val scope = declaration.contributionMarkerScopeOrNull() ?: return
    generator.completeFirMarker(declaration, scope)
    if (declaration.isEffectivelyPrivate()) {
      return
    }

    if (declaration.isBindingContainer()) {
      candidates.getOrPut(declaration) { mutableListOf() }.add(scope)
    } else {
      contributions.addContribution(scope, declaration.defaultType)
    }
  }

  private fun collectSourceClass(declaration: IrClass, bindings: Set<Contribution>) {
    val sharedInstance = declaration.sharedInstanceBinding(bindings)
    val byScope = bindings.groupBy { it.annotation.requireScope() }
    for ((scope, scopedContributions) in byScope) {
      // The source may also supply providers. The container pass decides whether it does.
      candidates.getOrPut(declaration) { mutableListOf() }.add(scope)

      val addSupertype =
        declaration.kind == ClassKind.INTERFACE &&
          scopedContributions.any { it is Contribution.ContributesTo }
      if (addSupertype) {
        // Keep the source interface as a supertype. Hidden markers carry replacement metadata.
        contributions.addDirectSupertypeContribution(scope, declaration)
      }

      val marker =
        generator.generateIrMarker(declaration, scope, scopedContributions, sharedInstance)
          ?: continue
      // A marker can contribute both a supertype and a binding for the same scope.
      generatedContainers += marker
      if (marker.isBindingContainer()) {
        contributions.addBindingContainerContribution(scope, marker)
      } else {
        contributions.addContribution(scope, marker.defaultType)
      }
    }
  }

  /** Select the common key before splitting the class's bindings into per-scope containers. */
  private fun IrClass.sharedInstanceBinding(
    contributions: Set<Contribution>,
  ): Contribution.BindingContribution? {
    if (!options.generateContributionProviders || contributions.size < 2) {
      return null
    }

    if (scopeAnnotations().isEmpty()) {
      return null
    }

    val bindings = contributions.filterIsInstance<Contribution.BindingContribution>()
    return if (bindings.size > 1) {
      bindings.first()
    } else {
      null
    }
  }

  fun hasCandidate(declaration: IrClass): Boolean = declaration in sources

  fun finish(containers: Map<IrClass, BindingContainer>): LocalContributions {
    for ((declaration, scopes) in candidates) {
      if (declaration in containers) {
        for (scope in scopes) {
          contributions.addBindingContainerContribution(scope, declaration)
        }
      }
    }

    return contributions.build()
  }
}
