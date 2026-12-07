// Copyright (C) 2021 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.circuit.CircuitIrDeclarationGenerationExtension
import dev.zacsweers.metro.compiler.circuit.CircuitIrExtension
import dev.zacsweers.metro.compiler.circuit.CircuitSerializableIrDeclarationGenerationExtension
import dev.zacsweers.metro.compiler.circuit.CircuitSerializableIrExtension
import dev.zacsweers.metro.compiler.circuit.generateCircuitFactoriesInFir
import dev.zacsweers.metro.compiler.circuit.generateCircuitSerializerRegistrationsInFir
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompilerVersionAliases
import dev.zacsweers.metro.compiler.compat.KotlinToolingVersion
import dev.zacsweers.metro.compiler.compat.companionBlocksFeature
import dev.zacsweers.metro.compiler.compat.messageCollectorCompat2
import dev.zacsweers.metro.compiler.compat.supportsCompanionBlocks
import dev.zacsweers.metro.compiler.fir.MetroFirExtensionRegistrar
import dev.zacsweers.metro.compiler.ir.MetroIrGenerationExtension
import dev.zacsweers.metro.compiler.tracing.TraceContext
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.compiler.plugin.devkit.DevKitComponentRegistrar
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.KotlinCompilerVersion
import org.jetbrains.kotlin.config.languageVersionSettings
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter
import org.jetbrains.kotlin.incremental.components.ExpectActualTracker

public class MetroCompilerPluginRegistrar : DevKitComponentRegistrar {
  override fun CompilerPluginRegistrar.ExtensionStorage.registerExtensions(
    configuration: CompilerConfiguration,
  ) {
    val enabled = configuration.metroOptionValue(MetroOption.ENABLED).expectAs<Boolean>()
    if (!enabled) return

    val compilerVersion =
      configuration
        .metroOptionValue(MetroOption.COMPILER_VERSION)
        .expectAs<String>()
        .takeUnless(String::isBlank)

    val version =
      compilerVersion?.let(::KotlinToolingVersion)
        ?: KotlinCompilerVersion.getVersion()?.let { rawVersion ->
          CompilerVersionAliases.map(KotlinToolingVersion(rawVersion))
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
        CompatContext.create()
      } catch (t: Throwable) {
        System.err.println(
          "[METRO] Skipping enabling Metro extensions, unable to create CompatContext for version $version",
        )
        t.printStackTrace()
        return
      }

    val classIds = ClassIds.fromOptions(options)

    val realMessageCollector = with(compatContext) { configuration.messageCollectorCompat2() }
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
      if (!supportsCompanionBlocks) {
        messageCollector.report(
          CompilerMessageSeverity.ERROR,
          "$modeOption requires Kotlin 2.5.0-Beta1 or later.",
        )
        return
      }
      val blocksEnabled =
        with(compatContext) {
          companionBlocksFeature?.let {
            configuration.languageVersionSettings.supportsFeature(it)
          } == true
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

    val diagnosticLevelsAreValid =
      options.validateDiagnosticLevels(configuration) { error ->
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

    val traceContext = TraceContext(options)

    with(compatContext) {
      FirExtensionRegistrarAdapter.registerExtension(
        MetroFirExtensionRegistrar(classIds, options, isIde, compatContext, traceContext),
      )
    }

    if (!isIde) {
      val lookupTracker = configuration[CommonConfigurationKeys.LOOKUP_TRACKER]
      val expectActualTracker: ExpectActualTracker =
        configuration[CommonConfigurationKeys.EXPECT_ACTUAL_TRACKER, ExpectActualTracker.DoNothing]
      with(compatContext) {
        if (options.enableCircuitCodegen) {
          if (options.generateClassesInIr) {
            if (!options.generateCircuitSerializerRegistrationsInFir) {
              IrGenerationExtension.registerExtension(
                CircuitSerializableIrDeclarationGenerationExtension.create(
                  compatContext = compatContext,
                ),
              )
            }
            if (!options.generateCircuitFactoriesInFir) {
              IrGenerationExtension.registerExtension(
                CircuitIrDeclarationGenerationExtension.create(
                  classIds = classIds,
                  compatContext = compatContext,
                ),
              )
            }
          }
          // Register Circuit's body transformers before Metro's main IR pipeline.
          IrGenerationExtension.registerExtension(
            CircuitIrExtension(
              generateClassesInIr = options.generateClassesInIr,
              function0Types = classIds.function0Types,
              assistedFactoryAnnotations = classIds.assistedFactoryAnnotations,
              injectAnnotations = classIds.allInjectAnnotations,
              qualifierAnnotations = classIds.qualifierAnnotations,
              compatContext = compatContext,
            ),
          )
          IrGenerationExtension.registerExtension(
            CircuitSerializableIrExtension.create(
              generateClassesInIr = options.generateClassesInIr,
              compatContext = compatContext,
            ),
          )
        }
        IrGenerationExtension.registerExtension(
          MetroIrGenerationExtension(
            messageCollector = messageCollector,
            classIds = classIds,
            options = options,
            lookupTracker = lookupTracker,
            expectActualTracker = expectActualTracker,
            compatContext = compatContext,
            traceContext = traceContext,
          ),
        )
      }
    }
  }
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
