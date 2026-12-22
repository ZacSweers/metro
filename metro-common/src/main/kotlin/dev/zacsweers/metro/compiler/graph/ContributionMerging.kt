// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph

import org.jetbrains.kotlin.name.ClassId

/**
 * Contributions removed during graph aggregation in the compiler and IDE.
 *
 * Exclusions match a contribution or its `@Origin`. Only contributions that survive exclusion can
 * replace other contributions. Their replacements still apply if they're themselves replaced.
 */
public class MergePlan(
  /** Every contribution id that should be dropped from the aggregation. */
  public val removed: Set<ClassId>,
  /** Excluded classes that matched no present contribution (for diagnostics). */
  public val unmatchedExclusions: Set<ClassId>,
  /** Replaced classes that matched no present contribution (for diagnostics). */
  public val unmatchedReplacements: Set<ClassId>,
)

/**
 * Computes which contributions to remove from an aggregation.
 *
 * @param presentIds every contribution id currently in the aggregation.
 * @param excluded explicitly excluded classes.
 * @param originToIds maps an `@Origin` class to the contribution ids that stand in for it, so
 *   excluding/replacing the origin removes its generated contributions too.
 * @param nestedChildrenOf additional children associated with a parent by the caller. Directly
 *   nested classes already follow their parent when it is excluded.
 * @param ensureActive cancellation callback polled while merging contributions.
 * @param replacesOf the classes a surviving contribution replaces. Only invoked for survivors.
 */
public fun computeMergePlan(
  presentIds: Set<ClassId>,
  excluded: Set<ClassId>,
  originToIds: Map<ClassId, Set<ClassId>> = emptyMap(),
  nestedChildrenOf: (ClassId) -> Set<ClassId> = { emptySet() },
  ensureActive: () -> Unit = {},
  replacesOf: (ClassId) -> Set<ClassId>,
): MergePlan {
  return computeMergePlan(
    presentIds = presentIds,
    excluded = excluded,
    originToIds = originToIds,
    nestedChildrenOf = nestedChildrenOf,
    ensureActive = ensureActive,
    replacementsFrom = { survivors ->
      val replaced = mutableSetOf<ClassId>()
      for (survivor in survivors) {
        ensureActive()
        for (replacement in replacesOf(survivor)) {
          ensureActive()
          replaced += replacement
        }
      }

      replaced
    },
  )
}

/**
 * Collects replacements from all surviving IDs at once. The compiler reads several kinds of
 * declarations in order and can use the same set to filter each of them.
 */
public fun computeMergePlan(
  presentIds: Set<ClassId>,
  excluded: Set<ClassId>,
  replacementsFrom: (Set<ClassId>) -> Set<ClassId>,
  originToIds: Map<ClassId, Set<ClassId>> = emptyMap(),
  nestedChildrenOf: (ClassId) -> Set<ClassId> = { emptySet() },
  ensureActive: () -> Unit = {},
): MergePlan {
  val removed = mutableSetOf<ClassId>()
  val unmatchedExclusions = mutableSetOf<ClassId>()

  // An exclusion can name both a graph and its factory. Match both against the original IDs.
  for (target in excluded) {
    ensureActive()
    val matched =
      removeTarget(
        target,
        presentIds,
        originToIds,
        nestedChildrenOf,
        removed,
        ensureActive,
      )
    if (!matched) {
      unmatchedExclusions += target
    }
  }

  // Excluding a graph also excludes its factory. A nested binding container follows the
  // same rule, even if its parent contributes no bindings of its own.
  if (excluded.isNotEmpty()) {
    for (id in presentIds) {
      ensureActive()
      val parent = id.outerClassId ?: continue
      if (parent in excluded) {
        removed += id
        unmatchedExclusions -= parent
      }
    }
  }

  val survivors =
    if (removed.isEmpty()) {
      presentIds
    } else {
      presentIds.filterTo(mutableSetOf()) {
        ensureActive()
        it !in removed
      }
    }

  val replaced = replacementsFrom(survivors)
  val unmatchedReplacements = mutableSetOf<ClassId>()
  for (target in replaced) {
    ensureActive()
    // Only exclusions expand to nested contributions.
    val matched =
      removeTarget(
        target,
        survivors,
        originToIds,
        { emptySet() },
        removed,
        ensureActive,
      )
    if (!matched) {
      unmatchedReplacements += target
    }
  }

  return MergePlan(removed, unmatchedExclusions, unmatchedReplacements)
}

private inline fun removeTarget(
  target: ClassId,
  presentIds: Set<ClassId>,
  originToIds: Map<ClassId, Set<ClassId>>,
  nestedChildrenOf: (ClassId) -> Set<ClassId>,
  removed: MutableSet<ClassId>,
  ensureActive: () -> Unit,
): Boolean {
  ensureActive()
  val direct = target in presentIds
  if (direct) removed += target
  val originHits = originToIds[target].orEmpty()
  for (originHit in originHits) {
    ensureActive()
    removed += originHit
  }
  val nested = nestedChildrenOf(target)
  for (nestedId in nested) {
    ensureActive()
    removed += nestedId
  }
  return direct || originHits.isNotEmpty() || nested.isNotEmpty()
}

/**
 * A contribution that participates in [applyExcludesAndReplaces]. [mergeId] is the class whose
 * identity excludes/replaces match against (the contributed/`@Origin` class), or null for
 * contributions that can never be excluded or replaced, like plain injected classes.
 */
public interface MergeContribution {
  public val mergeId: ClassId?
  public val replaces: Set<ClassId>
}

/**
 * Returns [items] with excluded and replaced contributions removed, matching [computeMergePlan]'s
 * excludes-first ordering. A convenience for callers that hold their contributions as a simple list
 * keyed by [MergeContribution.mergeId] (the IDE's binding model), where each item already stands
 * for its own origin so no origin/nested indirection is needed.
 *
 * @param ensureActive cancellation callback polled while filtering contributions.
 */
public fun <T : MergeContribution> applyExcludesAndReplaces(
  items: List<T>,
  excluded: Set<ClassId> = emptySet(),
  ensureActive: () -> Unit = {},
): List<T> {
  if (items.isEmpty()) return items
  ensureActive()
  if (items.size == 1) {
    val item = items[0]
    val mergeId = item.mergeId ?: return items
    if (mergeId in excluded || mergeId in item.replaces) return emptyList()
    return items
  }

  val afterExcludes =
    if (excluded.isEmpty()) {
      items
    } else {
      val filtered = ArrayList<T>(items.size)
      for (item in items) {
        ensureActive()
        if (item.mergeId == null || item.mergeId !in excluded) filtered += item
      }
      filtered
    }
  if (afterExcludes.isEmpty()) {
    return afterExcludes
  }
  val replaced = hashSetOf<ClassId>()
  for (item in afterExcludes) {
    ensureActive()
    for (replacement in item.replaces) {
      ensureActive()
      replaced += replacement
    }
  }
  if (replaced.isEmpty()) return afterExcludes
  // Survivor replaces match against all survivors, including the declaring item itself, keeping
  // this in agreement with computeMergePlan for self-replacing contributions.
  val result = ArrayList<T>(afterExcludes.size)
  for (item in afterExcludes) {
    ensureActive()
    if (item.mergeId == null || item.mergeId !in replaced) result += item
  }
  return result
}

/** Finds lower priority contributions while checking for cancellation. */
public inline fun <BindingType, ConflictKeyType : Any> computeLowerPriorityContributions(
  bindings: List<BindingType>,
  ensureActive: () -> Unit = {},
  conflictKeySelector: (BindingType) -> ConflictKeyType,
  prioritySelector: (BindingType) -> Int,
): Set<BindingType> {
  if (bindings.size < 2) return emptySet()
  var hasExplicitPriority = false
  for (binding in bindings) {
    ensureActive()
    if (prioritySelector(binding) != Int.MIN_VALUE) {
      hasExplicitPriority = true
      break
    }
  }
  if (!hasExplicitPriority) return emptySet()

  val highestPrioritiesByKey = HashMap<ConflictKeyType, Int>(bindings.size)
  for (binding in bindings) {
    ensureActive()
    val conflictKey = conflictKeySelector(binding)
    val priority = prioritySelector(binding)
    val highestPriority = highestPrioritiesByKey[conflictKey]
    if (highestPriority == null || priority > highestPriority) {
      highestPrioritiesByKey[conflictKey] = priority
    }
  }

  val result = mutableSetOf<BindingType>()
  for (binding in bindings) {
    ensureActive()
    val priority = prioritySelector(binding)
    val highestPriority = highestPrioritiesByKey.getValue(conflictKeySelector(binding))
    if (priority < highestPriority) result += binding
  }
  return result
}
