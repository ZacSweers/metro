// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalAtomicApi::class)

package dev.zacsweers.metro.internal

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.decrementAndFetch
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

/**
 * Parks and wakes the threads that wait for a reentrant initialization guard.
 *
 * Native's [DoubleCheckInitGuard] is built on this. It lives in common code so the JVM tests can
 * model-check the protocol against a parker made of monitors. JVM and web guards don't use it.
 *
 * A guard is an owner word. It holds 0 when the guard is free and the owning thread's id otherwise.
 * Each guard has its own word, so unrelated guards can be held at the same time. Contended callers
 * of every guard share one parker. They only lock it to go to sleep or to wake sleepers, and
 * guarded code never runs under it.
 *
 * A subclass supplies the parker's mutex and condition variable.
 */
internal abstract class GuardParker {
  /** Number of threads currently parked in this parker, across all guards. */
  private val waiters = AtomicInt(0)

  /** Locks the parker mutex. This doesn't acquire any guard. */
  protected abstract fun lock()

  /** Unlocks the parker mutex. */
  protected abstract fun unlock()

  /**
   * Waits on the parker's condition variable. The caller must hold the parker mutex. [guardOwner]
   * is the id of the thread that owns the awaited guard. Apple uses it to donate QoS.
   */
  protected abstract fun await(guardOwner: Long)

  /** Wakes every thread in [await]. The caller must hold the parker mutex. */
  protected abstract fun signalAll()

  /**
   * Parks the current thread until the guard with this [owner] word is released.
   *
   * The parker is shared across all guards, so a wakeup can come from an unrelated guard. This
   * rechecks [owner] after each wakeup. The caller still has to retry its compare-and-set, because
   * another thread can take the guard first.
   */
  fun awaitRelease(owner: AtomicLong) {
    lock()
    waiters.incrementAndFetch()
    try {
      while (true) {
        val currentOwner = owner.load()
        if (currentOwner == 0L) {
          break
        }
        await(currentOwner)
      }
    } finally {
      waiters.decrementAndFetch()
      unlock()
    }
  }

  /** Wakes all threads in the shared parker. Each waiter rechecks its own guard. */
  fun wakeWaiters() {
    // Skip the parker entirely when nothing is waiting (the common case). This unsynchronized
    // read is safe: waiters increment the count before reading owner under the parker mutex,
    // and releasers clear owner before this read. Both are seq-cst, so if we read 0 here, a
    // late-arriving waiter reads owner after our clear. It observes owner == 0 and doesn't park,
    // or it observes a thread that took the guard since, and that thread's release wakes it.
    if (waiters.load() == 0) {
      return
    }

    lock()
    signalAll()
    unlock()
  }
}

/**
 * Runs [block] while the calling thread holds the guard with this [owner] word. [self] is the
 * calling thread's id. It must be stable for the thread and never 0.
 *
 * An uncontended caller acquires the guard with a single compare-and-set on [owner]. Its release
 * only locks the parker when some thread is parked at that moment, which can be a waiter of another
 * guard. A recursive call from the owning thread runs [block] immediately.
 */
@OptIn(ExperimentalContracts::class)
internal inline fun <T> GuardParker.withGuard(owner: AtomicLong, self: Long, block: () -> T): T {
  contract { callsInPlace(block, InvocationKind.EXACTLY_ONCE) }
  if (owner.load() == self) {
    // Same-thread reentrancy from a recursive provider: run the block directly and let
    // reentrantCheck handle the recursion semantics. No depth counter is needed because recursive
    // frames do not acquire or release the guard; only the frame that won the CAS clears owner.
    return block()
  }

  while (true) {
    if (owner.compareAndSet(0L, self)) {
      try {
        return block()
      } finally {
        owner.store(0L)
        wakeWaiters()
      }
    }

    awaitRelease(owner)
  }
}
