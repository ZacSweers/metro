// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.api.ContributionProvider
import dev.zacsweers.metro.compiler.api.GraphContribution
import dev.zacsweers.metro.compiler.api.TypeArgument
import dev.zacsweers.metro.compiler.graph.MergePlan
import dev.zacsweers.metro.compiler.graph.computeMergePlan
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.name.ClassId

/** Keep each origin until exclusions and replacements have selected this graph's contributions. */
internal fun Iterable<ContributionProvider>.contributionsFor(
  scopes: Set<ClassId>,
  graph: ClassId?,
): List<GraphContribution> {
  return buildList {
    for (scope in scopes) {
      for (provider in this@contributionsFor) {
        for (contribution in provider.getContributions(scope)) {
          if (contribution is GraphContribution.GeneratedMarker) {
            require(contribution.scope == scope) {
              "Expected a marker for $scope, received one for ${contribution.scope}."
            }
          }

          if (contribution.targetGraph == null || contribution.targetGraph == graph) {
            add(contribution)
          }
        }
      }
    }
  }
}

/**
 * A provider can contribute the same interface from different origins. Select the origins first so
 * excluding one origin still allows another to supply the interface.
 */
internal fun List<GraphContribution>.mergeWithNativeContributions(
  presentIds: Set<ClassId>,
  excluded: Set<ClassId>,
  originToIds: Map<ClassId, Set<ClassId>>,
  nestedChildrenOf: (ClassId) -> Set<ClassId>,
  replacementsFrom: (Set<ClassId>) -> Set<ClassId>,
): MergePlan {
  // One origin can contribute several interfaces. Excluding one should leave its siblings in place.
  val ids =
    if (isEmpty()) {
      presentIds
    } else {
      presentIds + map { it.classId }
    }

  return computeMergePlan(
    presentIds = ids,
    excluded = excluded,
    originToIds = originToIds,
    nestedChildrenOf = nestedChildrenOf,
    replacementsFrom = { survivors ->
      val native = replacementsFrom(survivors)
      if (isEmpty()) {
        native
      } else {
        buildSet {
          addAll(native)
          for (contribution in this@mergeWithNativeContributions) {
            if (contribution.originClassId in survivors && contribution.classId in survivors) {
              addAll(contribution.replaces)
            }
          }
        }
      }
    },
  )
}

internal fun MergePlan.removes(contribution: GraphContribution): Boolean =
  contribution.originClassId in removed || contribution.classId in removed

/**
 * Resolves the selected supertypes in the receiving graph. A type parameter refers to the
 * declaration that owns this graph even if its implementation lives in another class.
 */
internal abstract class ExtensionSupertypes<T : Any> {
  protected abstract val parameterCount: Int

  protected abstract fun parameter(index: Int): T?

  protected abstract fun nullable(type: T): T

  protected abstract fun classType(
    classId: ClassId,
    arguments: List<T>,
    source: GraphContribution,
  ): T?

  protected abstract fun report(message: String)

  protected abstract fun describe(type: T): String

  protected abstract fun identity(type: T): TypeIdentity

  private fun resolve(type: TypeArgument, source: GraphContribution): T? {
    val resolved =
      when (type) {
        is TypeArgument.GraphParameter -> {
          val parameter = parameter(type.index)
          if (parameter == null) {
            val available =
              when (parameterCount) {
                0 -> "no type parameters"
                1 -> "one type parameter"
                else -> "$parameterCount type parameters"
              }
            report(
              "${source.description} refers to graph type parameter index ${type.index}, but this graph has $available.",
            )
            return null
          }

          parameter
        }

        is TypeArgument.ClassType -> {
          val arguments = type.typeArguments.map { resolve(it, source) ?: return null }
          classType(type.classId, arguments, source) ?: return null
        }
      }

    return if (type.isNullable) {
      nullable(resolved)
    } else {
      resolved
    }
  }

  fun resolve(contribution: GraphContribution): T? {
    val arguments =
      if (contribution is GraphContribution.Supertype) {
        contribution.typeArguments.map { resolve(it, contribution) ?: return null }
      } else {
        emptyList()
      }

    return classType(contribution.classId, arguments, contribution)
  }

  protected inline fun <C : Any> checkClass(
    source: GraphContribution,
    classId: ClassId,
    declaration: C?,
    kind: (C) -> ClassKind,
  ): C? {
    val isTarget = source.classId == classId
    if (declaration == null) {
      val target =
        if (isTarget) {
          source.description
        } else {
          "type argument ${classId.asFqNameString()} in ${source.description}"
        }
      report("Cannot resolve $target.")
      return null
    }

    if (isTarget && kind(declaration) != ClassKind.INTERFACE) {
      report("${source.description} must be an interface.")
      return null
    }

    return declaration
  }

  protected fun validArity(
    source: GraphContribution,
    classId: ClassId,
    expected: Int,
    supplied: Int,
  ): Boolean {
    if (expected == supplied) {
      return true
    }

    val target =
      if (classId == source.classId) {
        source.description
      } else {
        "${classId.asFqNameString()} in ${source.description}"
      }
    val noun =
      if (expected == 1) {
        "type argument"
      } else {
        "type arguments"
      }
    report("$target requires $expected $noun. The extension supplied $supplied.")
    return false
  }

  private val selected = mutableMapOf<ClassId, Pair<T, ClassId>>()

  /** Two origins can provide the same interface. Only incompatible arguments are an error. */
  fun add(classId: ClassId, type: T, origin: ClassId): Boolean {
    val previous = selected.putIfAbsent(classId, type to origin) ?: return true
    if (previous.first != type && identity(previous.first) != identity(type)) {
      val choices =
        listOf(
            "${describe(previous.first)} from ${previous.second.asFqNameString()}",
            "${describe(type)} from ${origin.asFqNameString()}",
          )
          .sorted()
      report(
        "Conflicting supertypes for ${classId.asFqNameString()}: ${choices.joinToString(" and ")}.",
      )
    }

    return false
  }
}

internal val GraphContribution.description: String
  get() = "${classId.asFqNameString()} contributed by ${originClassId.asFqNameString()}"

internal fun GraphContribution.boundError(argument: String, expected: String): String =
  "Type argument $argument for $description must be a subtype of $expected."
