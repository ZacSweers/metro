// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph.reporting

import dev.zacsweers.metro.compiler.graph.explanation.BindingCandidateStatus
import dev.zacsweers.metro.compiler.graph.explanation.BindingDeclaration
import dev.zacsweers.metro.compiler.graph.explanation.BindingExplanationCandidate
import dev.zacsweers.metro.compiler.graph.explanation.BindingReason
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.irAttribute
import org.jetbrains.kotlin.name.ClassId

/** Keeps the declarations responsible for replacements while the compiler reads annotations. */
internal class ContributionDecisionCapture(
  private val graph: BindingDeclaration?,
  private val sources: Map<ClassId, ClassId>,
) {
  private var exclusions: Set<ClassId> = emptySet()
  private val replacements = mutableMapOf<ClassId, MutableSet<BindingDeclaration>>()

  fun excluded(ids: Set<ClassId>) {
    exclusions = ids
  }

  fun replaces(declaration: BindingDeclaration, target: ClassId) {
    replacements.getOrPut(target, ::linkedSetOf).add(declaration)
  }

  /** Attribute each removal to the first matching target. Exclusions take precedence. */
  fun snapshot(
    removed: Set<ClassId>,
    originToIds: Map<ClassId, Set<ClassId>>,
  ): List<BindingExplanationCandidate> {
    val remaining = removed.toMutableSet()
    val decisions = mutableListOf<BindingExplanationCandidate>()

    fun record(id: ClassId, reason: BindingReason, related: List<BindingDeclaration>) {
      if (!remaining.remove(id)) {
        return
      }

      val name = id.asSingleFqName().asString()
      val sourceName = (sources[id] ?: id).asSingleFqName().asString()
      decisions +=
        BindingExplanationCandidate(
          id = name,
          key = id.asString(),
          renderedKey = name,
          status = BindingCandidateStatus.REJECTED,
          reason = reason,
          declaration = BindingDeclaration(sourceName, sourceName),
          relatedDeclarations = related,
        )
    }

    val excludingGraph = listOfNotNull(graph)
    for (id in exclusions) {
      record(id, BindingReason.EXCLUDED, excludingGraph)
    }

    for ((target, declarations) in replacements) {
      val related = declarations.sortedBy { it.id }
      record(target, BindingReason.REPLACED, related)
      for (origin in originToIds[target].orEmpty()) {
        record(origin, BindingReason.REPLACED, related)
      }
    }

    return decisions.sortedBy { it.id }
  }
}

/** Carries report-only merge decisions from synthetic graph creation into its graph node. */
internal var IrClass.contributionDecisions: List<BindingExplanationCandidate>? by
  irAttribute(copyByDefault = false)
