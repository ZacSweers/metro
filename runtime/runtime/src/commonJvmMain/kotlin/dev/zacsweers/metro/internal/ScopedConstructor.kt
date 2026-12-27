// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

/**
 * Inlines into a generated getter. Both fields belong to the graph. Read the factory only on a
 * miss so a hit loads just the volatile value. A stateless binding supplies its own lock instead.
 */
@PublishedApi
internal inline fun <T : Any, F : Any> scopedConstructor(
  read: () -> T?,
  factory: () -> F?,
  initialize: (F) -> T,
  publish: (T) -> Unit,
): T {
  val hit = read()
  if (hit != null) {
    return hit
  }

  // The writer clears the factory after publishing. Acquire that write before rereading the value.
  val lock = factory() ?: return read()!!
  return synchronized(lock) {
    val existing = read()
    if (existing != null) {
      existing
    } else {
      val value = initialize(lock)
      val current = read()
      if (current != null) {
        reentrantCheck(current, value)
      }

      publish(value)
      value
    }
  }
}
