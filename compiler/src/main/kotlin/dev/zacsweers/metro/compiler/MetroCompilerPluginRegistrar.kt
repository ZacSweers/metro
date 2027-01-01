// Copyright (C) 2021 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.api.MetroCompilerExtension
import dev.zacsweers.metro.compiler.api.MetroExtensionRegistrar
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompilerVersionAliases
import dev.zacsweers.metro.compiler.compat.KotlinToolingVersion
import dev.zacsweers.metro.compiler.fir.MetroFirExtensionRegistrar
import dev.zacsweers.metro.compiler.ir.MetroIrGenerationExtension
import dev.zacsweers.metro.compiler.tracing.TraceContext
import java.util.ServiceLoader
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.GroupingMessageCollector
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.AnalysisFlags
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.JVMConfigurationKeys
import org.jetbrains.kotlin.config.languageVersionSettings
import org.jetbrains.kotlin.incremental.components.ExpectActualTracker
import org.jetbrains.kotlin.js.config.jsIncrementalCompilationEnabled
import org.jetbrains.kotlin.js.config.wasmCompilation
import org.jetbrains.kotlin.name.FqName

public class MetroCompilerPluginRegistrar : CompilerPluginRegistrar() {

  public override val pluginId: String = PLUGIN_ID

  override val supportsK2: Boolean
    get() = true

  override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
    val enabled = configuration.metroOptionValue(MetroOption.ENABLED).expectAs<Boolean>()
    if (!enabled) return

    val compilerVersion =
      configuration
        .metroOptionValue(MetroOption.COMPILER_VERSION)
        .expectAs<String>()
        .takeUnless(String::isBlank)
    val compilerVersionAliases =
      configuration
        .metroOptionValue(MetroOption.COMPILER_VERSION_ALIASES)
        .expectAs<Map<String, String>>()

    val version =
      compilerVersion?.let(::KotlinToolingVersion)
        ?: CompatContext.Factory.loadCompilerVersionOrNull()?.let { rawVersion ->
          CompilerVersionAliases.map(rawVersion, compilerVersionAliases)
            ?: run {
              System.err.println(
                "[METRO] Skipping enabling Metro extensions in IDE. " +
                  "Detected Kotlin version '$rawVersion' is not supported for IDE use (CLI_ONLY).",
              )
              return
            }
        }

    val isIde = configuration.isIdeMode(version)

    val options = MetroOptions.load(configuration, version, isIde)
    val enableFir = version != null || (isIde && options.forceEnableFirInIde)

    if (!enableFir) {
      // While the option is about FIR, this really also means we can't/don't enable IR
      System.err.println(
        "[METRO] Skipping enabling Metro extensions. Detected Kotlin version: $version",
      )
      return
    }

    val compatContext =
      try {
        CompatContext.create(version)
      } catch (t: Throwable) {
        System.err.println(
          "[METRO] Skipping enabling Metro extensions, unable to create CompatContext for version $version",
        )
        t.printStackTrace()
        return
      }

    val realMessageCollector = with(compatContext) { configuration.messageCollectorCompat() }
    val messageCollector =
      if (options.debug) {
        DebugMessageCollector(realMessageCollector)
      } else {
        realMessageCollector
      }

    if (options.debug) {
      messageCollector.report(
        CompilerMessageSeverity.INFO,
        "Metro mode: ${if (isIde) "IDE" else "CLI"}",
      )
      messageCollector.report(CompilerMessageSeverity.INFO, "Metro options:\n$options")
    }

    if (options.companionMode.requiresCompanionBlocks) {
      val modeOption = "companion-mode=${options.companionMode.cliValue}"
      if (!compatContext.supportsCompanionBlocks) {
        messageCollector.report(
          CompilerMessageSeverity.ERROR,
          "$modeOption requires Kotlin 2.5.0-Beta1 or later.",
        )
        return
      }
      val blocksEnabled =
        with(compatContext) {
          configuration.languageVersionSettings.companionBlocksEnabledCompat()
        }
      if (!blocksEnabled) {
        messageCollector.report(
          CompilerMessageSeverity.ERROR,
          "$modeOption requires -Xcompanion-blocks or -Xcompanion-blocks-and-extensions.",
        )
        return
      }
      if (!options.generateClassesInIr) {
        messageCollector.report(
          CompilerMessageSeverity.ERROR,
          "$modeOption requires generate-classes-in-ir=true.",
        )
        return
      }
    }

    if (options.maxIrErrorsCount < 1) {
      messageCollector.report(
        CompilerMessageSeverity.ERROR,
        "maxIrErrorsCount must be greater than zero but was ${options.maxIrErrorsCount}",
      )
      return
    }

    if (options.keysPerGraphShard < 1) {
      messageCollector.report(
        CompilerMessageSeverity.ERROR,
        "keysPerGraphShard must be greater than zero but was ${options.keysPerGraphShard}",
      )
      return
    }

    if (options.parallelThreads < 0) {
      messageCollector.report(
        CompilerMessageSeverity.ERROR,
        "parallelMetroThreads must be non-negative but was ${options.parallelThreads}",
      )
      return
    }

    if (options.maxGeneratedClassNameLength < MIN_GENERATED_CLASS_NAME_LENGTH) {
      messageCollector.report(
        CompilerMessageSeverity.ERROR,
        "max-generated-class-name-length must be at least $MIN_GENERATED_CLASS_NAME_LENGTH but was " +
          options.maxGeneratedClassNameLength,
      )
      return
    }

    registerMetro(configuration, options, compatContext, messageCollector, version, isIde)
  }

  /**
   * Register Metro with explicit options. Compiler tests supply their own options and extensions
   * here so they use the same service loading and generator order as the CLI.
   */
  public fun ExtensionStorage.registerMetro(
    configuration: CompilerConfiguration,
    options: MetroOptions,
    compatContext: CompatContext,
    messageCollector: MessageCollector,
    version: KotlinToolingVersion? = null,
    isIde: Boolean = false,
    additionalExtensions: List<MetroCompilerExtension> = emptyList(),
  ) {
    val traceContext = TraceContext(options)
    val reports =
      if (isIde) {
        null
      } else {
        options.reportsDir.value?.let(::CompilerReportWriter)
      }

    val supportsHeaderMode = !isIde && kotlinVersionSupportsHeaderModeFlag(version)
    val headerMode =
      supportsHeaderMode && configuration.languageVersionSettings.getFlag(AnalysisFlags.headerMode)
    val skipBodies = !isIde && configuration.getBoolean(JVMConfigurationKeys.SKIP_BODIES)
    val extensions =
      MetroExtensionRegistrar(
        options,
        compatContext,
        isIde,
        headerMode = headerMode || skipBodies,
        localContributions = configuration.localContributionTracking(options, version),
      )
    val service = MetroCompilerExtension::class.java
    for (extension in ServiceLoader.load(service, service.classLoader) + additionalExtensions) {
      with(extension) { extensions.register() }
    }

    val firRegistrar = MetroFirExtensionRegistrar(extensions, traceContext, reports)
    val diagnosticLevelsAreValid =
      options.validateDiagnosticLevels(configuration, firRegistrar.diagnostics) { error ->
        messageCollector.report(CompilerMessageSeverity.ERROR, error)
      }
    if (!diagnosticLevelsAreValid) {
      return
    }

    if (version != null) {
      val valid =
        options.validate(version, configuration) { error ->
          messageCollector.report(CompilerMessageSeverity.ERROR, error)
        }
      if (!valid) return
    }

    with(compatContext) {
      registerFirExtensionCompat(firRegistrar)

      for (registrar in extensions.firRegistrars) {
        registerFirExtensionCompat(registrar)
      }
    }

    if (!isIde) {
      val lookupTracker = configuration[CommonConfigurationKeys.LOOKUP_TRACKER]
      val expectActualTracker: ExpectActualTracker =
        configuration[CommonConfigurationKeys.EXPECT_ACTUAL_TRACKER, ExpectActualTracker.DoNothing]
      with(compatContext) {
        extensions.registerIrExtensions { registerIrExtensionCompat(it) }
        val irExtension =
          MetroIrGenerationExtension(
            messageCollector = messageCollector,
            extensions = extensions,
            lookupTracker = lookupTracker,
            expectActualTracker = expectActualTracker,
            traceContext = traceContext,
            reports = reports,
            diagnostics = firRegistrar.diagnostics,
          )
        registerIrExtensionCompat(irExtension)

        // Kapt skips IR plugins on purpose when it generates Java stubs.
        if (headerMode && !skipBodies) {
          val collector = configuration.messageCollectorCompat()
          registerDisposable { irExtension.warnIfIrSkipped(collector) }
        }
      }
    }
  }
}

internal sealed class LocalContributionTracking(val markerPackage: FqName?) {
  class ByScope(packageName: FqName) : LocalContributionTracking(packageName)

  data object GraphFiles : LocalContributionTracking(null)
}

private fun CompilerConfiguration.localContributionTracking(
  options: MetroOptions,
  version: KotlinToolingVersion?,
): LocalContributionTracking? {
  if (options.generateContributionHints || this[CommonConfigurationKeys.LOOKUP_TRACKER] == null) {
    return null
  }

  if (version == null || !kotlinVersionSupportsTopLevelFirGen(version)) {
    return null
  }

  if (jsIncrementalCompilationEnabled || wasmCompilation) {
    if (!kotlinVersionSupportsJsIC(version)) {
      return null
    }

    // Kotlin 2.4.20 rejects synthetic paths even before IR can link them to their sources.
    // https://youtrack.jetbrains.com/issue/KT-89912
    if (KotlinVersion(version.major, version.minor, version.patch) == KotlinVersion(2, 4, 20)) {
      return LocalContributionTracking.GraphFiles
    }
  }

  // A local edit should only invalidate scope lookups in the same module.
  val module = this[CommonConfigurationKeys.MODULE_NAME].orEmpty()
  return LocalContributionTracking.ByScope(FqName("metro.localContributions.${module.hashSuffix}"))
}

// Kotlin can skip FIR2IR for compilation headers when the module has no inline declarations.
private fun MetroIrGenerationExtension.warnIfIrSkipped(collector: MessageCollector) {
  if (irStarted || collector.hasErrors()) {
    return
  }

  // A regular warning would report a -Werror failure after Kotlin chose a successful exit code.
  collector.report(
    CompilerMessageSeverity.FIXED_WARNING,
    "Metro may not work correctly with FIR-only header compilation. " +
      "Use -Xheader-mode-type=any to include Metro-generated declarations.",
  )

  // The CLI flushes diagnostics before disposing compiler plugins.
  (collector as? GroupingMessageCollector)?.flush()
}

private class DebugMessageCollector(private val delegate: MessageCollector) : MessageCollector {
  override fun clear() {
    delegate.clear()
  }

  override fun report(
    severity: CompilerMessageSeverity,
    message: String,
    location: CompilerMessageSourceLocation?,
  ) {
    // Render manually rather than with MessageRenderer, which is a CLI-only class that IDE
    // kotlinc distributions don't ship.
    val renderedLocation = location?.let { " ($it)" }.orEmpty()
    val message = "${severity.presentableName}: $message$renderedLocation"
    if (severity.isError) {
      System.err.println(message)
    } else {
      println(message)
    }
    delegate.report(severity, message, location)
  }

  override fun hasErrors(): Boolean {
    return delegate.hasErrors()
  }
}
