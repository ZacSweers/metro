// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.racetest

/** How many times a real-thread platform repeats a scenario unless the test asks for more. */
const val DEFAULT_STRESS_ITERATIONS: Int = 1_000

/**
 * Runs [scenario] many times and races the blocks it passes to [RaceScope.race].
 *
 * ```
 * @Test
 * fun `racing readers share one instance`() = raceTest {
 *   val lazy = DoubleCheck.lazy(provider)
 *   val values = race(3) { lazy.value }
 *   values.forEach { assertSame(values[0], it) }
 * }
 * ```
 *
 * [scenario] runs once per attempt, so it has to build the state its racers share. State captured
 * from outside the lambda carries over between attempts.
 *
 * Write scenarios without latches, sleeps or timeouts. Each platform creates the overlap itself.
 * - On JVM under `jvmLincheckTest`, Lincheck schedules the racers and explores their interleavings.
 *   A failure prints the schedule that caused it.
 * - On JVM under `jvmTest` and on native, racers run on real threads [stressIterations] times.
 * - On web, racers run one after another, in a different order on each pass.
 *
 * Name the test class `*RaceTest` so `jvmLincheckTest` picks it up.
 */
expect fun raceTest(
  stressIterations: Int = DEFAULT_STRESS_ITERATIONS,
  scenario: RaceScope.() -> Unit,
)

/** The receiver of a [raceTest] scenario. Each platform decides how racers get their threads. */
abstract class RaceScope internal constructor() {
  /**
   * Runs every block in [racers] at the same time and returns their results in the same order.
   *
   * This returns once every racer has finished. If racers throw, it rethrows the first failure in
   * [racers] order and attaches the others as suppressed. A racer that expects a failure should
   * catch it and return it as a value.
   */
  abstract fun <T> race(racers: List<() -> T>): List<T>

  /**
   * Like [race], for suspending blocks.
   *
   * Under Lincheck and on web a racer runs without a dispatcher. Keep `launch`, `async` and `delay`
   * out of the racers, because those would move work onto threads the test doesn't control.
   */
  abstract fun <T> raceSuspending(racers: List<suspend () -> T>): List<T>

  /** Races the given blocks. */
  fun <T> race(vararg racers: () -> T): List<T> = race(racers.asList())

  /** Races [count] copies of [racer]. Each copy gets its index. */
  fun <T> race(count: Int, racer: (index: Int) -> T): List<T> =
    race(List(count) { index -> { racer(index) } })

  /** Races the given suspending blocks. */
  fun <T> raceSuspending(vararg racers: suspend () -> T): List<T> = raceSuspending(racers.asList())

  /** Races [count] copies of the suspending [racer]. Each copy gets its index. */
  fun <T> raceSuspending(count: Int, racer: suspend (index: Int) -> T): List<T> =
    raceSuspending(List(count) { index -> suspend { racer(index) } })
}

/**
 * Runs [block] and captures its value or the exception it threw.
 *
 * Use this in a racer that expects a failure, in place of `runCatching`. It catches exceptions and
 * assertion failures only. Any other [Error] propagates, which includes the errors Lincheck throws
 * to unwind a thread it's stopping.
 */
inline fun <T> catching(block: () -> T): Result<T> =
  try {
    Result.success(block())
  } catch (failure: Exception) {
    Result.failure(failure)
  } catch (failure: AssertionError) {
    Result.failure(failure)
  }

/** Returns every racer's value, or throws the first failure with the later ones suppressed. */
internal fun <T> List<Result<T>>.valuesOrThrow(): List<T> {
  val failures = mapNotNull { it.exceptionOrNull() }
  if (failures.isEmpty()) {
    return map { it.getOrThrow() }
  }

  val first = failures.first()
  for (later in failures.drop(1)) {
    // Racers can fail with the same instance, and an exception can't suppress itself.
    if (later !== first) {
      first.addSuppressed(later)
    }
  }
  throw first
}
