// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalAtomicApi::class)

package dev.zacsweers.metro.internal

import kotlin.concurrent.atomics.AtomicArray
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.atomicArrayOfNulls
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract
import kotlin.native.concurrent.ThreadLocal

private val syntheticThreadIdCounter = AtomicLong(0)

@ThreadLocal
private object SyntheticThread {
  val id: Long = syntheticThreadIdCounter.incrementAndFetch()
}

/** Stable non-zero thread id for platforms that do not need the native thread handle. */
internal fun syntheticThreadId(): Long = SyntheticThread.id

/**
 * A reentrant initialization guard. Not a general-purpose lock: it protects the one-time
 * initialization in [MemoizingProvider], so the contended path is rare (a first-read race per
 * instance). An uncontended caller acquires the guard with a single compare-and-set on [owner]. Its
 * release only locks the shared parker when some thread is parked at that moment, which can be a
 * waiter of another guard. Cached reads skip the guard entirely.
 *
 * [GraphChildren] also holds it for single map operations when graph extensions register and close.
 * Those sections are a few instructions long, so they rarely contend either.
 *
 * Each guard has its own [owner] field, so unrelated [MemoizingProvider] instances can initialize
 * at the same time. Contended callers share a process-wide parker (see [NativeGuardParker]) only
 * while they go to sleep or are woken; provider code never runs under that shared parker. On Apple
 * platforms, waiters additionally donate their QoS class to the initializing thread while parked.
 *
 * The acquire, park and wake steps live in [GuardParker] and [withGuard], in common code.
 */
public actual open class DoubleCheckInitGuard actual constructor() {
  /** 0 when unowned, otherwise the [currentThreadId] of the thread currently initializing. */
  internal val owner: AtomicLong = AtomicLong(0)
}

@OptIn(ExperimentalContracts::class)
internal actual inline fun <T> DoubleCheckInitGuard.guarded(block: () -> T): T {
  contract { callsInPlace(block, InvocationKind.EXACTLY_ONCE) }
  return NativeGuardParker.withGuard(owner, currentThreadId(), block)
}

/**
 * The process-wide parker that every [DoubleCheckInitGuard] shares. Each platform backs it with one
 * pthread mutex and condition variable.
 */
internal object NativeGuardParker : GuardParker() {
  override fun lock() {
    parkerLock()
  }

  override fun unlock() {
    parkerUnlock()
  }

  override fun await(guardOwner: Long) {
    parkerWait(guardOwner)
  }

  override fun signalAll() {
    parkerBroadcast()
  }
}

/**
 * A stable, non-zero id for the current thread. On Apple platforms this is the thread's `pthread_t`
 * so that [parkerWait] can donate QoS to the guard owner; elsewhere it's a monotonic counter.
 */
internal expect fun currentThreadId(): Long

/** Locks the process-wide parker mutex. This does not acquire any [DoubleCheckInitGuard]. */
internal expect fun parkerLock()

/** Unlocks the process-wide parker mutex. */
internal expect fun parkerUnlock()

/**
 * Waits on the process-wide parker condvar; must be called with the parker mutex held. [lockOwner]
 * is the [currentThreadId] of the thread currently owning the awaited guard; Apple uses it (as a
 * `pthread_t`) for QoS donation.
 */
internal expect fun parkerWait(lockOwner: Long)

/** Broadcasts the process-wide parker condvar; must be called with the parker mutex held. */
internal expect fun parkerBroadcast()

@ExperimentalAtomicApi
public actual fun newIndexedBindingCacheSlots(size: Int): AtomicArray<Any?> =
  atomicArrayOfNulls<Any>(size)
