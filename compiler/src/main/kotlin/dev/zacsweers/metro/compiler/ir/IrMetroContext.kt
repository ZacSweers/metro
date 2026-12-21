// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import androidx.tracing.AbstractTraceDriver
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import dev.zacsweers.metro.compiler.CompilerReportWriter
import dev.zacsweers.metro.compiler.LOG_PREFIX
import dev.zacsweers.metro.compiler.MetroLogger
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.IrGeneratedDeclarationsRegistrarCompat
import dev.zacsweers.metro.compiler.createDiagnosticReportPath
import dev.zacsweers.metro.compiler.diagnostics.DiagnosticBatch
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnostic
import dev.zacsweers.metro.compiler.diagnostics.render.DiagnosticRenderer
import dev.zacsweers.metro.compiler.exitProcessing
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics
import dev.zacsweers.metro.compiler.symbols.Symbols
import java.io.File
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.incremental.components.ExpectActualTracker
import org.jetbrains.kotlin.incremental.components.LookupTracker
import org.jetbrains.kotlin.incremental.components.Position
import org.jetbrains.kotlin.incremental.components.ScopeKind
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.types.IrTypeSystemContext
import org.jetbrains.kotlin.ir.util.parentDeclarationsWithSelf

/** Circuit generates IR before Metro builds its graph. Both stages use the same annotation API. */
internal interface IrAnnotationContext {
  val compatContext: CompatContext
}

internal interface IrMetroContext : IrPluginContext, IrAnnotationContext {
  val metroDiagnostics: MetroDiagnostics

  // TODO inline extension?
  val metroContext
    get() = this

  val pluginContext: IrPluginContext
  val metadataDeclarationRegistrarCompat: IrGeneratedDeclarationsRegistrarCompat
  val classMetadata: IrMetroMetadata
  val metroSymbols: Symbols

  /** Metro-owned because Kotlin 2.5 no longer exposes a collector through [IrPluginContext]. */
  val metroMessageCollector: MessageCollector
  val options: MetroOptions
  val icCapabilities: IcCapabilities
  val coroutinesRuntimeAvailability: CoroutinesRuntimeAvailability

  /**
   * Base namer for generated graph/factory/members-injector members. Nested-shard generation may
   * override to [MemberNamer.Minimal] locally.
   */
  val memberNamer: MemberNamer

  val debug: Boolean
    get() = options.debug

  val lookupTracker: LookupTracker?
  val expectActualTracker: ExpectActualTracker

  /**
   * Flushes any buffered IC tracking (lookups + expect/actual links) to the underlying trackers.
   * No-op unless [MetroOptions.bufferedIcTracking] is on. Call once after IR/graph validation
   * completes.
   */
  fun flushIcTracking()

  val diagnosticRenderer: DiagnosticRenderer

  val irTypeSystemContext: IrTypeSystemContext

  val reports: CompilerReportWriter?

  val traceDriver: AbstractTraceDriver

  fun loggerFor(type: MetroLogger.Type): MetroLogger

  /** Backs [IrClass.supertypes] and [IrClass.supertypeClassIds]. */
  val classHierarchy: ClassHierarchy

  fun onErrorReported()

  fun log(message: String) {
    @Suppress("DEPRECATION")
    metroMessageCollector.report(CompilerMessageSeverity.LOGGING, "$LOG_PREFIX $message")
    reports?.append("log.txt", "$message\n")
  }

  /**
   * Deferred-evaluation log. The message is only built when [reports] is set. Prefer this over
   * [log] for hot paths (e.g. per-class transformer work) where building the message is non-trivial
   * (FQ-name traversals, `buildString`, etc.).
   */
  fun log(message: () -> String) {
    if (reports != null) {
      log(message())
    }
  }

  fun logLookup(
    filePath: String,
    position: Position,
    scopeFqName: String,
    scopeKind: ScopeKind,
    name: String,
  ) {
    reports?.append(
      "lookups.csv",
      "\n${filePath.substringAfterLast(File.separatorChar)},${position.line}:${position.column},$scopeFqName,$scopeKind,$name",
      header = "file,position,scopeFqName,scopeKind,name",
    )
  }

  fun logExpectActualReport(expectedFile: File, actualFile: File?) {
    reports?.append(
      "expectActualReports.csv",
      "\n${expectedFile.name},${actualFile?.name}",
      header = "expected,actual",
    )
  }

  fun IrClass.dumpToMetroLog() {
    val name =
      parentDeclarationsWithSelf.filterIsInstance<IrClass>().toList().asReversed().joinToString(
        separator = ".",
      ) {
        it.name.asString()
      }
    dumpToMetroLog(name = name)
  }

  fun IrElement.dumpToMetroLog(name: String) {
    loggerFor(MetroLogger.Type.GeneratedFactories).log {
      val irSrc = with(compatContext) { metroDumpKotlinLike() }
      buildString {
        append("IR source dump for ")
        appendLine(name)
        appendLine(irSrc)
      }
    }
  }
}

@Inject
@SingleIn(IrScope::class)
@ContributesBinding(IrScope::class, binding = binding<IrMetroContext>())
internal class IrMetroContextImpl(
  override val compatContext: CompatContext,
  override val metroDiagnostics: MetroDiagnostics,
  override val pluginContext: IrPluginContext,
  override val metroMessageCollector: MessageCollector,
  symbols: Symbols,
  override val coroutinesRuntimeAvailability: CoroutinesRuntimeAvailability,
  override val options: MetroOptions,
  override val icCapabilities: IcCapabilities,
  override val memberNamer: MemberNamer,
  rawLookupTracker: LookupTracker?,
  rawExpectActualTracker: ExpectActualTracker,
  override val traceDriver: AbstractTraceDriver,
  override val diagnosticRenderer: DiagnosticRenderer,
  override val irTypeSystemContext: IrTypeSystemContext,
  override val metadataDeclarationRegistrarCompat: IrGeneratedDeclarationsRegistrarCompat,
  override val reports: CompilerReportWriter?,
) : IrMetroContext, IrPluginContext by pluginContext {
  override val metroSymbols: Symbols = symbols
  override val classMetadata = IrMetroMetadata(this)

  private var reportedErrors = 0

  override fun onErrorReported() {
    reportedErrors++
    if (reportedErrors >= options.maxIrErrorsCount) {
      // Exit processing as we've reached the max
      exitProcessing()
    }
  }

  override val lookupTracker: LookupTracker? = rawLookupTracker?.let { raw ->
    val recording = if (options.reportsEnabled) RecordingLookupTracker(this, raw) else raw
    if (options.bufferedIcTracking) {
      BufferingLookupTracker(recording)
    } else {
      recording
    }
  }

  override val expectActualTracker: ExpectActualTracker = run {
    val recording =
      if (options.reportsEnabled) {
        RecordingExpectActualTracker(this, rawExpectActualTracker)
      } else {
        rawExpectActualTracker
      }
    if (options.bufferedIcTracking) {
      BufferingExpectActualTracker(recording)
    } else {
      recording
    }
  }

  override fun flushIcTracking() {
    lookupTracker?.expectAsOrNull<BufferingLookupTracker>()?.flush()
    expectActualTracker.expectAsOrNull<BufferingExpectActualTracker>()?.flush()
  }

  private val loggerCache = mutableMapOf<MetroLogger.Type, MetroLogger>()

  override fun loggerFor(type: MetroLogger.Type): MetroLogger {
    return loggerCache.getOrPut(type) {
      if (type in options.enabledLoggers) {
        MetroLogger(type, System.out::println)
      } else {
        MetroLogger.NONE
      }
    }
  }

  override val classHierarchy = ClassHierarchy(pluginContext.irBuiltIns)
}

/**
 * Renders a single structured [MetroDiagnostic] with the context's configured console mode. For
 * call sites that report immediately rather than through a batched pending-diagnostics queue.
 */
internal fun IrMetroContext.render(diagnostic: MetroDiagnostic): String {
  val prepared = DiagnosticBatch.prepare(listOf(diagnostic)).single()
  return diagnosticRenderer.render(prepared.diagnostic, prepared.renderContext)
}

/**
 * Pads a rendered diagnostic for console reporting: the trailing newline adds breathing room
 * between consecutive diagnostics. Apply exactly once, at the point a rendered message is handed to
 * the diagnostic reporter — never in machine-readable outputs.
 */
internal fun String.padForConsole(): String = "$this\n"

/** See the other [writeDiagnostic] */
context(context: IrMetroContext)
internal fun writeDiagnostic(diagnosticKey: String, fileName: String, text: () -> String) {
  writeDiagnostic(diagnosticKey, { fileName }, text)
}

/**
 * @param diagnosticKey A string identifier for the category of diagnostic being generated. This
 *   will be treated as a prefix path segment. E.g. a key of "keys-populated" will result in
 *   <reports-folder>/keys-populated/<fileName>
 */
context(context: IrMetroContext)
internal fun writeDiagnostic(diagnosticKey: String, fileName: () -> String, text: () -> String) {
  context.reports?.write(createDiagnosticReportPath(diagnosticKey, fileName()), text())
}
