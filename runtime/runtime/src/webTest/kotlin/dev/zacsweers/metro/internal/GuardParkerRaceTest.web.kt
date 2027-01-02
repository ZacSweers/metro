// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

internal actual fun testGuardParker(): GuardParker = SingleThreadGuardParker

internal actual fun testThreadId(): Long = 1

/** Web has one thread, so a guard is always free when that thread asks for it. */
private object SingleThreadGuardParker : GuardParker() {
  override fun lock() {}

  override fun unlock() {}

  override fun await(guardOwner: Long) {
    error("Web has no other thread that could release the guard.")
  }

  override fun signalAll() {}
}
