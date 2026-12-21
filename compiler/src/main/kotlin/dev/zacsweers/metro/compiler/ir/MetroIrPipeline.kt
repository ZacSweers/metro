// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.compiler.ExitProcessingException
import dev.zacsweers.metro.compiler.ir.transformers.CreateGraphTransformer
import dev.zacsweers.metro.compiler.ir.transformers.DependencyGraphTransformer
import dev.zacsweers.metro.compiler.ir.transformers.LocalCodegen
import dev.zacsweers.metro.compiler.ir.transformers.Lockable
import dev.zacsweers.metro.compiler.tracing.TraceContext
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment

@Inject
internal class MetroIrPipeline(
  override val metroContext: IrMetroContext,
  private val moduleFragment: IrModuleFragment,
  private val localCodegen: LocalCodegen,
  private val createGraphTransformer: CreateGraphTransformer,
  private val dependencyGraphTransformer: DependencyGraphTransformer,
  private val lockableTransformers: Set<Lockable>,
  private val traceContext: TraceContext,
  traceScope: TraceScope,
) : IrMetroContext by metroContext, TraceScope by traceScope {
  fun run() {
    try {
      runFragment()
    } finally {
      // IC tracking and the trace notification can both append report entries.
      reports?.flush()
    }
  }

  private fun runFragment() {
    // FIR is done by the time IR begins, so finalize any FIR-side trace files now. Idempotent
    // across multi-fragment IR runs.
    traceContext.close()
    // This fragment's own IR driver is closed at the end of run() via .use {}.
    traceDriver.use { runTraced(moduleFragment) }

    if (options.traceEnabled) {
      // Find and print the most-recent trace file. Traces accumulate
      // across reruns, so always pick the freshest by mtime.
      options.traceDir.value?.let { traceDir ->
        traceDir
          .toFile()
          .walkTopDown()
          .filter { it.extension == "perfetto-trace" }
          .maxByOrNull { it.lastModified() }
          ?.let {
            log(
              // Trailing space intentional for terminal linkifying
              "Metro trace written to file://${it.absolutePath} ",
            )
          }
      }
    }
  }

  private fun runTraced(moduleFragment: IrModuleFragment) {
    log("Starting IR processing of ${moduleFragment.name.asString()}")
    try {
      trace("Metro compiler") {
        val discovery = trace("Discover declarations") { ModuleDiscovery.scan(moduleFragment) }
        val roots = trace("Generate local declarations") { localCodegen.generate(discovery) }
        val syntheticGraphs =
          trace("Lower graph intrinsics") {
            createGraphTransformer.lower(moduleFragment)
          }

        // An early graph can include a later graph, so finish every root's supertypes before
        // graph preparation caches their hierarchies.
        val graphs =
          trace("Prepare graph headers") {
            roots.filter { (declaration, annotation, impl) ->
              try {
                dependencyGraphTransformer.applyIrContributionMergeIfNeeded(
                  declaration,
                  annotation,
                  impl,
                )
                true
              } catch (_: ExitProcessingException) {
                // This graph already reported its error. Other roots can still be processed.
                false
              }
            }
          }
        classHierarchy.startGraphAnalysis()
        lockableTransformers.forEach { it.lock() }

        // SyntheticGraphGenerator already merged the dynamic graph headers at their call sites.
        trace("Graph transformers") {
          dependencyGraphTransformer.processGraphs(graphs + syntheticGraphs)
        }
      }
    } catch (_: ExitProcessingException) {
      // Reported internally
    } finally {
      trace("Flush IC tracking") { flushIcTracking() }
    }
  }
}
