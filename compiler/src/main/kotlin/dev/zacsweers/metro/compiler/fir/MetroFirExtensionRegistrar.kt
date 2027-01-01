// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.CompilerReportWriter
import dev.zacsweers.metro.compiler.MetroLogger
import dev.zacsweers.metro.compiler.api.MetroExtensionRegistrar
import dev.zacsweers.metro.compiler.api.fir.FirContributionHintProvider
import dev.zacsweers.metro.compiler.compat.FirSupertypeGenerator
import dev.zacsweers.metro.compiler.fir.generators.AssistedFactoryFirGenerator
import dev.zacsweers.metro.compiler.fir.generators.BindingMirrorClassFirGenerator
import dev.zacsweers.metro.compiler.fir.generators.CompositeMetroFirDeclarationGenerationExtension
import dev.zacsweers.metro.compiler.fir.generators.ContributedInterfaceSupertypeGenerator
import dev.zacsweers.metro.compiler.fir.generators.ContributionHintFirGenerator
import dev.zacsweers.metro.compiler.fir.generators.ContributionsFirGenerator
import dev.zacsweers.metro.compiler.fir.generators.DependencyGraphFirGenerator
import dev.zacsweers.metro.compiler.fir.generators.GraphFactoryFirSupertypeGenerator
import dev.zacsweers.metro.compiler.fir.generators.InjectedClassFirGenerator
import dev.zacsweers.metro.compiler.fir.generators.LoggingFirDeclarationGenerationExtension
import dev.zacsweers.metro.compiler.fir.generators.LoggingFirSupertypeGenerationExtension
import dev.zacsweers.metro.compiler.fir.generators.ProvidesFactoryFirGenerator
import dev.zacsweers.metro.compiler.fir.generators.TracingFirDeclarationGenerationExtension
import dev.zacsweers.metro.compiler.fir.generators.TracingFirSupertypeGenerationExtension
import dev.zacsweers.metro.compiler.fir.generators.kotlinOnly
import dev.zacsweers.metro.compiler.fir.generators.shouldUseDirectBindingDeclarations
import dev.zacsweers.metro.compiler.tracing.TraceContext
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirSupertypeGenerationExtension

internal class MetroFirExtensionRegistrar(
  private val extensions: MetroExtensionRegistrar,
  private val traceContext: TraceContext,
  private val reports: CompilerReportWriter?,
) : FirExtensionRegistrar() {
  private val compatContext = extensions.compatContext
  private val options = extensions.options
  internal val diagnostics = MetroDiagnostics(compatContext)

  override fun ExtensionRegistrarContext.configurePlugin() {
    +::MetroFirCaches
    +MetroFirBuiltIns.getFactory(extensions, diagnostics, traceContext, reports)
    +{ session: FirSession -> MetroFirCheckers(session, extensions) }
    +supertypeGenerator("Supertypes - graph factory", ::GraphFactoryFirSupertypeGenerator, false)
    +supertypeGenerator(
      "Supertypes - contributed interfaces",
      ::ContributedInterfaceSupertypeGenerator,
      true,
    )

    // These are types
    if (!extensions.isIde) {
      +{ session: FirSession -> FirAccessorOverrideStatusTransformer(session) }
    }

    // Register the composite declaration generator that includes external extensions
    +compositeDeclarationGenerator()

    val companionGenerator =
      compatContext.sharedCompanionGenerator(
        Keys.MetroGraphCreatorsObjectDeclaration,
        DependencyGraphFirGenerator::needsGraphCompanion,
      )
    if (companionGenerator != null) {
      +companionGenerator
    }

    registerDiagnosticContainers(diagnostics)
  }

  /**
   * Creates a composite declaration generator that combines:
   * 1. External extensions loaded via ServiceLoader (processed first)
   * 2. Metro's native declaration generators (processed after)
   *
   * This allows external extensions to generate code that Metro's native generators can consume.
   */
  private fun compositeDeclarationGenerator(): FirDeclarationGenerationExtension.Factory {
    return FirDeclarationGenerationExtension.Factory { session ->
      // Don't use isIde as isCli() is available here and a bit more precise
      val isCli = session.isCli()

      val externalExtensions =
        extensions.declarationFactories.mapNotNull { factory ->
          val generator = factory(session)
          generator.takeIf { isCli || it.enableFirInIde }
        }

      // Session components are registered after these generators are created.
      val useDirectBindingDeclarations =
        !options.generateClassesInIr &&
          session.shouldUseDirectBindingDeclarations(options.omitRedundantMirrors, compatContext)

      // Build list of native Metro generators
      val nativeExtensions = buildList {
        // Don't gate on isCli because this also handles top-level function gen
        add(
          wrapNativeGenerator("FirGen - InjectedClass", true, ::InjectedClassFirGenerator)(session),
        )

        // Don't gate on isCli because these are user-visible
        if (options.generateAssistedFactories) {
          add(
            wrapNativeGenerator("FirGen - AssistedFactory", true, ::AssistedFactoryFirGenerator)(
              session,
            ),
          )
        }

        if (!options.generateClassesInIr) {
          // These need to run in the IDE for supertype merging inlays to be visible
          add(
            wrapNativeGenerator("FirGen - ContributionsGenerator", true) { session ->
              ContributionsFirGenerator(
                session,
                useDirectBindingDeclarations,
                externalExtensions,
              )
            }(session),
          )
        }

        if (isCli) {
          if (!options.generateClassesInIr) {
            add(
              wrapNativeGenerator("FirGen - ProvidesFactory", true, ::ProvidesFactoryFirGenerator)(
                session,
              ),
            )
          }

          if (!options.generateClassesInIr) {
            add(
              wrapNativeGenerator("FirGen - BindingMirrorClass", true) { session ->
                BindingMirrorClassFirGenerator(session, useDirectBindingDeclarations)
              }(session),
            )
          }

          val generateHints =
            options.generateContributionHints && options.generateContributionHintsInFir
          val localPackage = extensions.localContributions?.markerPackage
          if (generateHints || localPackage != null) {
            // Reuse registered generators so their hints see the same session state.
            val externalHintExtensions =
              buildList<FirContributionHintProvider> {
                if (generateHints) {
                  extensions.hintFactories.mapTo(this) { it(session) }
                  externalExtensions.filterIsInstanceTo(this)
                }
              }
            add(
              wrapNativeGenerator("FirGen - ContributionHints", true) { session ->
                ContributionHintFirGenerator(
                  session,
                  externalHintExtensions,
                  hasMetroExtensionGenerators = externalExtensions.isNotEmpty(),
                  localPackage = localPackage,
                )
              }(session),
            )
          }
        }

        add(
          wrapNativeGenerator("FirGen - DependencyGraph", true, ::DependencyGraphFirGenerator)(
            session,
          ),
        )
      }

      CompositeMetroFirDeclarationGenerationExtension(
          session = session,
          externalExtensions = externalExtensions,
          nativeExtensions = nativeExtensions,
        )
        .kotlinOnly()
    }
  }

  /** Wraps a native generator with optional logging support. */
  private fun wrapNativeGenerator(
    tag: String,
    enableLogging: Boolean,
    factory: (FirSession) -> FirDeclarationGenerationExtension,
  ): (FirSession) -> FirDeclarationGenerationExtension {
    return { session ->
      val logger =
        if (enableLogging) {
          loggerFor(MetroLogger.Type.FirDeclarationGeneration, tag)
        } else {
          MetroLogger.NONE
        }
      val withLogging =
        if (logger == MetroLogger.NONE) {
          factory(session)
        } else {
          LoggingFirDeclarationGenerationExtension(session, logger, factory(session))
        }
      // Tracing wrapper is no-op when tracing is disabled, so always wrap.
      TracingFirDeclarationGenerationExtension(session, tag, withLogging)
    }
  }

  private fun loggerFor(type: MetroLogger.Type, tag: String): MetroLogger {
    if (type !in options.enabledLoggers) {
      return MetroLogger.NONE
    }

    if (reports == null && !options.debug) {
      return MetroLogger.NONE
    }

    val name = "fir-${type.name.lowercase()}-$tag.txt"
    val output: (String) -> Unit = { text ->
      if (options.debug) {
        println(text)
      }

      reports?.append(name, "\n$text")
    }
    return MetroLogger(type, output, tag)
  }

  private fun supertypeGenerator(
    tag: String,
    delegate: (FirSession) -> FirSupertypeGenerator,
    enableLogging: Boolean = false,
  ): FirSupertypeGenerationExtension.Factory {
    return FirSupertypeGenerationExtension.Factory { session ->
      val logger =
        if (enableLogging) {
          loggerFor(MetroLogger.Type.FirSupertypeGeneration, tag)
        } else {
          MetroLogger.NONE
        }
      val withLogging =
        if (logger == MetroLogger.NONE) {
          delegate(session)
        } else {
          LoggingFirSupertypeGenerationExtension(logger, delegate(session))
        }
      // Tracing wrapper is no-op when tracing is disabled, so always wrap.
      val traced = TracingFirSupertypeGenerationExtension(session, tag, withLogging)
      compatContext.createSupertypeGenerationExtension(session, traced.kotlinOnly())
    }
  }
}
