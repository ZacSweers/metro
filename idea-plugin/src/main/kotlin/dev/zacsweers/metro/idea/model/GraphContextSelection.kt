// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea.model

/** Whether this path is [candidate] itself or one of its concrete extension descendants. */
internal fun GraphPath.isAtOrBelow(candidate: GraphPath): Boolean {
  val offset = segments.size - candidate.segments.size
  if (offset < 0 || dynamicGraphId != candidate.dynamicGraphId) {
    return false
  }

  // Compare the ancestor suffix in place because paths start at the child.
  for (index in candidate.segments.indices) {
    if (segments[offset + index] != candidate.segments[index]) {
      return false
    }
  }

  return true
}

/** Select the closest inherited context or the only child reachable from [pinnedPath]. */
internal fun Collection<GraphContext>.matchingContext(pinnedPath: GraphPath): GraphContext? {
  return matchingContextBy(pinnedPath) { it.path }
}

/** Apply the same pin rules to each context's resolved value. */
internal fun <T> Map<GraphContext, T>.matchingContextEntry(
  pinnedPath: GraphPath,
): Map.Entry<GraphContext, T>? {
  return entries.matchingContextBy(pinnedPath) { it.key.path }
}

/** Return the original row so callers can use its resolved values without another search. */
internal fun <T> Collection<T>.matchingContextBy(
  pinnedPath: GraphPath,
  pathOf: (T) -> GraphPath,
): T? {
  val inherited =
    asSequence()
      .filter { pinnedPath.isAtOrBelow(pathOf(it)) }
      .maxByOrNull { pathOf(it).segments.size }
  if (inherited != null) {
    return inherited
  }

  return singleOrNull { pathOf(it).isAtOrBelow(pinnedPath) }
}
