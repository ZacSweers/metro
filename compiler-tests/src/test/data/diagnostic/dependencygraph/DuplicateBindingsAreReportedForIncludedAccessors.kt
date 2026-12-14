// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

package test

class Cache

class Request

class Dependencies(
  val lazyCache: Lazy<Cache>,
  val requestProvider: () -> Request,
) {
  val cache: Cache get() = lazyCache.value
  val request: Request get() = requestProvider()
}

@DependencyGraph
interface <!DUPLICATE_BINDING!>AppGraph<!> {
  val cache: Cache
  val request: Request

  @DependencyGraph.Factory
  interface Factory {
    fun create(@Includes dependencies: Dependencies): AppGraph
  }
}
