// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.ClassIds
import dev.zacsweers.metro.compiler.CompilerReportWriter
import dev.zacsweers.metro.compiler.MetroLogger
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.api.fir.MetroContributionExtension
import dev.zacsweers.metro.compiler.api.fir.MetroContributionHintExtension
import dev.zacsweers.metro.compiler.api.fir.MetroFirDeclarationGenerationExtension
import dev.zacsweers.metro.compiler.circuit.CircuitDiagnostics
import dev.zacsweers.metro.compiler.circuit.CircuitFirCheckers
import dev.zacsweers.metro.compiler.circuit.CircuitSerializableFirCheckers
import dev.zacsweers.metro.compiler.circuit.CircuitSerializableFirExtension
import dev.zacsweers.metro.compiler.circuit.CircuitSymbols
import dev.zacsweers.metro.compiler.circuit.generateCircuitSerializerRegistrationsInFir
import dev.zacsweers.metro.compiler.compat.CompatContext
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
import dev.zacsweers.metro.compiler.letIf
import dev.zacsweers.metro.compiler.tracing.TraceContext
import java.util.ServiceLoader
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirSupertypeGenerationExtension

public class MetroFirExtensionRegistrar(
  private val classIds: ClassIds,
  private val options: MetroOptions,
  private val isIde: Boolean,
  private val compatContext: CompatContext,
  private val traceContext: TraceContext,
  private val reports: CompilerReportWriter?,
  private val loadExternalDeclarationExtensions:
    (FirSession, MetroOptions, CompatContext) -> List<MetroFirDeclarationGenerationExtension> =
    ::loadExternalDeclarationExtensions,
  private val loadExternalContributionHintExtensions:
    (FirSession, MetroOptions, CompatContext) -> List<MetroContributionHintExtension> =
    ::loadExternalContributionHintExtensions,
  private val loadExternalContributionExtensions:
    (FirSession, MetroOptions, CompatContext) -> List<MetroContributionExtension> =
    ::loadExternalContributionExtensions,
) : FirExtensionRegistrar() {
  internal val diagnostics = MetroDiagnostics(compatContext)

  override fun ExtensionRegistrarContext.configurePlugin() {
    +::MetroFirCaches
    +MetroFirBuiltIns.getFactory(
      classIds,
      options,
      compatContext,
      diagnostics,
      traceContext,
      reports,
      loadExternalContributionExtensions,
    )
    +{ session: FirSession -> MetroFirCheckers(session, options, compatContext) }
    +supertypeGenerator("Supertypes - graph factory", ::GraphFactoryFirSupertypeGenerator, false)
    +supertypeGenerator(
      "Supertypes - contributed interfaces",
      ::ContributedInterfaceSupertypeGenerator,
      true,
    )

    // These are types
    if (!isIde) {
      +{ session: FirSession -> FirAccessorOverrideStatusTransformer(session) }
    }

    if (options.enableCircuitCodegen) {
      val circuitDiagnostics = CircuitDiagnostics(compatContext)
      +CircuitSymbols.Fir.getFactory(circuitDiagnostics)
      +::CircuitFirCheckers
      +::CircuitSerializableFirCheckers
      registerDiagnosticContainers(circuitDiagnostics)
    }

    // Register the composite declaration generator that includes external extensions
    +compositeDeclarationGenerator()

    // Ask Kotlin to create source graph companions on versions with shared companions.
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

      // Load external extensions via ServiceLoader
      val firHintTargetsRequired =
        options.generateContributionHints && options.generateContributionHintsInFir
      val externalExtensions =
        loadExternalDeclarationExtensions(session, options, compatContext)
          .filter { extension ->
            !options.generateClassesInIr ||
              (firHintTargetsRequired && extension is MetroContributionHintExtension)
          }
          // If we're running in the IDE, only enable extensions that opt-in to that.
          .letIf(!isCli) { extensions -> extensions.filter { it.enableFirInIde } }

      val externalHintExtensions =
        (loadExternalContributionHintExtensions(session, options, compatContext) +
            externalExtensions.filterIsInstance<MetroContributionHintExtension>())
          .distinct()
          .letIf(!isCli) {
            // Contribution hints are only generated on the CLI. Keep this empty in the IDE so hint
            // providers do not trigger unnecessary FIR predicate work.
            emptyList()
          }

      // Session components are registered after these generators are created.
      val useDirectBindingDeclarations =
        !options.generateClassesInIr &&
          session.shouldUseDirectBindingDeclarations(options.omitRedundantMirrors, compatContext)

      // Build list of native Metro generators
      val nativeExtensions = buildList {
        if (
          options.enableCircuitCodegen &&
            options.generateClassesInIr &&
            !options.generateCircuitSerializerRegistrationsInFir
        ) {
          // Metadata-only common compilations do not run IR extensions. Generate only expect-owned
          // registrations here so platform compilations never need to fall back to their actuals.
          add(
            CircuitSerializableFirExtension(
              session = session,
              compatContext = compatContext,
              expectDeclarationsOnly = true,
            ),
          )
        }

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

          if (options.generateContributionHints && options.generateContributionHintsInFir) {
            add(
              wrapNativeGenerator("FirGen - ContributionHints", true) { session ->
                ContributionHintFirGenerator(session, externalHintExtensions)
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

/** Loads external [MetroFirDeclarationGenerationExtension] implementations via ServiceLoader. */
private fun loadExternalDeclarationExtensions(
  session: FirSession,
  options: MetroOptions,
  compatContext: CompatContext,
): List<MetroFirDeclarationGenerationExtension> {
  return ServiceLoader.load(
      MetroFirDeclarationGenerationExtension.Factory::class.java,
      MetroFirDeclarationGenerationExtension.Factory::class.java.classLoader,
    )
    .mapNotNull { factory ->
      try {
        factory.create(session, options, compatContext)
      } catch (e: Exception) {
        // Log but don't fail compilation
        if (options.debug) {
          System.err.println(
            "[Metro] Failed to load external FIR extension from ${factory::class}: ${e.message}",
          )
        }
        null
      }
    }
}

/** Loads external [MetroContributionHintExtension] implementations via ServiceLoader. */
private fun loadExternalContributionHintExtensions(
  session: FirSession,
  options: MetroOptions,
  compatContext: CompatContext,
): List<MetroContributionHintExtension> {
  return ServiceLoader.load(
      MetroContributionHintExtension.Factory::class.java,
      MetroContributionHintExtension.Factory::class.java.classLoader,
    )
    .mapNotNull { factory ->
      try {
        factory.create(session, options, compatContext)
      } catch (e: Exception) {
        if (options.debug) {
          System.err.println(
            "[Metro] Failed to load external contribution hint extension from ${factory::class}: ${e.message}",
          )
        }
        null
      }
    }
}

private fun loadExternalContributionExtensions(
  session: FirSession,
  options: MetroOptions,
  compatContext: CompatContext,
): List<MetroContributionExtension> {
  return ServiceLoader.load(
      MetroContributionExtension.Factory::class.java,
      MetroContributionExtension.Factory::class.java.classLoader,
    )
    .mapNotNull { factory ->
      try {
        factory.create(session, options, compatContext)
      } catch (e: Exception) {
        if (options.debug) {
          System.err.println(
            "[Metro] Failed to load external contribution extension from ${factory::class}: ${e.message}",
          )
        }
        null
      }
    }
}
