// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

import kotlin.concurrent.atomics.AtomicArray
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Guards initialization of a [MemoizingProvider] or a single [IndexedBindingCache] slot.
 *
 * This guard is specific to runtime initialization. Implementations can assume that each binding
 * stops using its guard once it publishes a value. Same-thread reentrancy lets recursive providers
 * reach [reentrantCheck] without deadlocking.
 *
 * On native, [GraphChildren] also uses it to serialize single map operations. Any other use has to
 * keep its guarded sections that short, because contended callers share one parker there.
 */
public expect open class DoubleCheckInitGuard()

/**
 * Runs [block] while holding this guard.
 *
 * Recursive calls from the owning thread run [block] immediately. [MemoizingProvider] and
 * [IndexedBindingCache] use [reentrantCheck] to ensure those calls return the same instance.
 */
internal expect inline fun <T> DoubleCheckInitGuard.guarded(block: () -> T): T

/** Allocates the slots for both synchronous and suspend caches without copying an empty array. */
@ExperimentalAtomicApi public expect fun newIndexedBindingCacheSlots(size: Int): AtomicArray<Any?>
