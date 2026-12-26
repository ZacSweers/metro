// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.compiler.ExitProcessingException
import dev.zacsweers.metro.compiler.ir.graph.GraphSupertypes
import dev.zacsweers.metro.compiler.ir.transformers.LocalCodegen
import dev.zacsweers.metro.compiler.tracing.TraceContext
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.util.parentAsClass

@Inject
internal class MetroIrPipeline(
  override val metroContext: IrMetroContext,
  private val moduleFragment: IrModuleFragment,
  private val localCodegen: LocalCodegen,
  private val processingFactory: GraphProcessing.Factory,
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
        val local = trace("Generate local declarations") { localCodegen.generate(moduleFragment) }
        val processing = processingFactory.create(local.index)
        val syntheticGraphs =
          trace("Lower graph intrinsics") {
            processing.createGraphTransformer.lower()
          }

        // An early graph can include a later graph, so finish every root's supertypes before
        // graph preparation caches their hierarchies.
        val graphs =
          trace("Prepare graph headers") { processing.graphHeaderMerger.merge(local.roots) }
        classHierarchy.startGraphAnalysis()

        // SyntheticGraphGenerator already merged the dynamic graph headers at their call sites.
        if (headerMode) {
          trace("Write graph headers") {
            for (graph in graphs) {
              writeGraphHeader(graph, local.index)
            }
          }
        } else {
          trace("Graph transformers") {
            processing.dependencyGraphTransformer.processGraphs(graphs + syntheticGraphs)
          }
        }
      }
    } catch (_: ExitProcessingException) {
      // Reported internally
    } finally {
      trace("Flush IC tracking") { flushIcTracking() }
    }
  }

  private fun writeGraphHeader(graph: GraphToProcess, local: LocalDeclarationIndex) {
    val (declaration, annotation = dependencyGraphAnno, impl = graphImpl) = graph
    GraphSupertypes(metroContext, declaration, impl, annotation).collectAnnotations()

    // A downstream createGraphFactory call can be the first reference to the hidden object.
    impl.graphFactoryFunction?.parentAsClass?.getOrCreateGraphFactoryImplClassShell()

    if (options.companionMode.generatesBlockCreators) {
      metadataDeclarationRegistrarCompat.registerFunctionAsMetadataVisible(
        declaration.staticGraphCreator(),
      )
    }

    impl.metroMetadata = local.containers[declaration].graphMetadata()
  }
}
