// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

internal actual fun testGuardParker(): GuardParker = MonitorGuardParker()

// Thread.threadId() replaces this in Java 19, and these tests also run on older launchers.
@Suppress("DEPRECATION") internal actual fun testThreadId(): Long = Thread.currentThread().id

/**
 * A [GuardParker] whose mutex and condition variable are built on one Java monitor.
 *
 * The JVM runtime never parks through [GuardParker]. This exists so Lincheck can model-check the
 * protocol that native runs on pthreads. Lincheck follows `synchronized`, `wait` and `notifyAll`,
 * and it doesn't look inside `java.util.concurrent` locks.
 *
 * It behaves like a pthread mutex and condition variable with one difference. [await] only returns
 * after a [signalAll], where a pthread wait can also wake up on its own.
 */
internal open class MonitorGuardParker : GuardParker() {
  /** Guards all state here. A subclass that changes how [await] wakes up waits on it too. */
  @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN") protected val monitor = Object()

  /** True while a thread holds the parker mutex. */
  private var isLocked = false

  /** Counts [signalAll] calls, so a waiter can tell a signal from another thread's unlock. */
  private var signals = 0

  override fun lock() {
    synchronized(monitor) { acquire() }
  }

  override fun unlock() {
    synchronized(monitor) { release() }
  }

  override fun await(guardOwner: Long) {
    synchronized(monitor) {
      // A signal needs the parker mutex, and this thread holds it until release(). The monitor
      // keeps the release and the wait atomic, so a signal can't fall between them.
      val signalsBefore = signals
      release()
      while (signals == signalsBefore) {
        monitor.wait()
      }
      acquire()
    }
  }

  override fun signalAll() {
    synchronized(monitor) {
      signals++
      monitor.notifyAll()
    }
  }

  /** Takes the parker mutex. Call it with the [monitor] held. */
  protected fun acquire() {
    while (isLocked) {
      monitor.wait()
    }
    isLocked = true
  }

  /** Gives up the parker mutex. Call it with the [monitor] held. */
  protected fun release() {
    isLocked = false
    monitor.notifyAll()
  }
}
