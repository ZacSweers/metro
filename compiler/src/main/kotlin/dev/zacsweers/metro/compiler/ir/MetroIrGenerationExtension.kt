// Copyright (C) 2021 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.CompilerReportWriter
import dev.zacsweers.metro.compiler.api.MetroExtensionRegistrar
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics
import dev.zacsweers.metro.compiler.tracing.TraceContext
import dev.zacsweers.metro.createGraphFactory
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.incremental.components.ExpectActualTracker
import org.jetbrains.kotlin.incremental.components.LookupTracker
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.platform.jvm.isJvm

internal class MetroIrGenerationExtension(
  private val messageCollector: MessageCollector,
  private val extensions: MetroExtensionRegistrar,
  private val lookupTracker: LookupTracker?,
  private val expectActualTracker: ExpectActualTracker,
  private val traceContext: TraceContext,
  private val reports: CompilerReportWriter?,
  private val diagnostics: MetroDiagnostics,
) : IrGenerationExtension {
  internal var irStarted: Boolean = false
    private set

  override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
    irStarted = true
    val graph =
      createGraphFactory<IrDependencyGraph.Factory>()
        .create(
          messageCollector,
          extensions.classIds,
          extensions.options,
          extensions,
          lookupTracker,
          expectActualTracker,
          extensions.compatContext,
          diagnostics,
          moduleFragment,
          pluginContext,
          traceContext,
          reports,
          extensions.headerMode,
        )
    graph.pipeline.run()

    if (extensions.options.fixEmptySmapRanges && pluginContext.platform.isJvm()) {
      // Repair synthetic files after all FIR and IR generated declarations have been processed.
      for (file in moduleFragment.files) {
        file.ensureSyntheticFileHasLineTable()
      }
    }
  }
}

internal data class GraphToProcess(
  val declaration: IrClass,
  val dependencyGraphAnno: IrConstructorCall,
  val graphImpl: IrClass,
)
