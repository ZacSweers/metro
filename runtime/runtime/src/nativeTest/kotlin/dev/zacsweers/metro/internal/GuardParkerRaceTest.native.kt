// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.internal

internal actual fun testGuardParker(): GuardParker = NativeGuardParker

internal actual fun testThreadId(): Long = currentThreadId()
