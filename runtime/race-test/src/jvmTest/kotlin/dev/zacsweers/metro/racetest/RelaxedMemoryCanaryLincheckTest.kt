// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * Seeded bugs that only exist under a relaxed memory model.
 *
 * The tests that pin a `@Volatile` field pass when Lincheck finds nothing. These show that
 * [lincheckRelaxedMemoryTest] does see what a missing `@Volatile` allows, and that the default
 * model doesn't.
 */
class RelaxedMemoryCanaryLincheckTest {
  /** Each racer's write can still be buffered when the other racer reads. */
  @Test
  fun `two racers can both miss the other's plain write`() {
    expectRelaxedMemoryFailure(BOTH_MISSED) {
      val cells = Cells()
      val seen = raceReads({ cells.writeXReadY() }, { cells.writeYReadX() })
      assertFalse(seen[0] == 0 && seen[1] == 0, BOTH_MISSED)
    }
  }

  /** One of the racers always runs its read after the other's write under the default model. */
  @Test
  fun `the default model always shows one racer the other's write`() {
    lincheckRaceTest {
      val cells = Cells()
      val seen = race({ cells.writeXReadY() }, { cells.writeYReadX() })
      assertFalse(seen[0] == 0 && seen[1] == 0, BOTH_MISSED)
    }
  }

  /** This is what a missing `@Volatile` on a lazily initialized field allows. */
  @Test
  fun `an object published through a plain field shows up before its own field`() {
    expectRelaxedMemoryFailure(FIELD_MISSING) {
      val holder = Holder()
      val seen =
        raceReads(
          {
            holder.box = Box(42)
            42
          },
          { holder.box?.value ?: 42 },
        )
      assertEquals(42, seen[1], FIELD_MISSING)
    }
  }

  @Test
  fun `an object published through a volatile field shows up whole`() {
    lincheckRelaxedMemoryTest {
      val holder = VolatileHolder()
      val seen =
        raceReads(
          {
            holder.box = Box(42)
            42
          },
          { holder.box?.value ?: 42 },
        )
      assertEquals(42, seen[1], FIELD_MISSING)
    }
  }
}

private const val BOTH_MISSED = "both racers missed the other's write"
private const val FIELD_MISSING = "a reader got the box before the value of its field"

private class Cells {
  private var x = 0
  private var y = 0

  fun writeXReadY(): Int {
    x = 1
    return y
  }

  fun writeYReadX(): Int {
    y = 1
    return x
  }
}

/** [value] is a `var` because a `val` compiles to a final field, which Java publishes safely. */
private class Box(var value: Int)

private class Holder {
  var box: Box? = null
}

private class VolatileHolder {
  @Volatile var box: Box? = null
}
