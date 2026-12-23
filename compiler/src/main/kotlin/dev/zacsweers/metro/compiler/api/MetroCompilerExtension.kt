// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api

import dev.zacsweers.metro.compiler.ClassIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.api.fir.FirContributionHintProvider
import dev.zacsweers.metro.compiler.api.fir.FirContributionProvider
import dev.zacsweers.metro.compiler.api.fir.MetroFirDeclarationGenerationExtension
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.fir.checkers.KeyParameters
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.extensions.FirAdditionalCheckersExtension
import org.jetbrains.kotlin.fir.extensions.FirExtensionSessionComponent
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

/**
 * Register an implementation in
 * `META-INF/services/dev.zacsweers.metro.compiler.api.MetroCompilerExtension`. Metro loads it once
 * per compilation. Keep session state inside the registered FIR factories.
 */
public fun interface MetroCompilerExtension {
  public fun MetroExtensionRegistrar.register()
}

/** Collects the hooks for one compilation before Kotlin creates its sessions. */
public class MetroExtensionRegistrar
internal constructor(
  public val options: MetroOptions,
  public val compatContext: CompatContext,
  public val isIde: Boolean,
) {
  internal val classIds: ClassIds = ClassIds.fromOptions(options)

  internal val components = mutableListOf<FirExtensionSessionComponent.Factory>()
  internal val checkers = mutableListOf<FirAdditionalCheckersExtension.Factory>()
  internal val diagnostics = mutableListOf<KtDiagnosticsContainer>()
  internal val declarationFactories =
    mutableListOf<(FirSession) -> MetroFirDeclarationGenerationExtension>()
  internal val hintFactories = mutableListOf<(FirSession) -> FirContributionHintProvider>()
  private val firProviders = mutableListOf<(FirSession) -> ContributionProvider>()
  private val snapshots = mutableListOf<ContributionProvider>()
  private val irProviders = mutableListOf<(IrPluginContext) -> ContributionProvider>()
  internal val arrayKeys = mutableMapOf<ClassId, KeyParameters>()
  private val declarations = mutableListOf<() -> IrGenerationExtension>()
  private val bodies = mutableListOf<() -> IrGenerationExtension>()

  /**
   * Share discovery results between FIR generators and checkers in one session. Kotlin attaches
   * components after it constructs generators. Read them lazily inside generator callbacks.
   */
  public fun firSessionComponent(factory: FirExtensionSessionComponent.Factory) {
    components += factory
  }

  /** Run the extension's source checks alongside Metro's. */
  public fun firCheckers(factory: FirAdditionalCheckersExtension.Factory) {
    checkers += factory
  }

  /** Register diagnostics reported by the extension's checkers. */
  public fun firDiagnostics(container: KtDiagnosticsContainer) {
    diagnostics += container
  }

  /**
   * Generate declarations before Metro's own generators. Metro also collects hints from any
   * generator that implements [FirContributionHintProvider].
   */
  public fun firDeclarations(factory: (FirSession) -> MetroFirDeclarationGenerationExtension) {
    declarationFactories += factory
  }

  /** Supply hints for classes that are already visible to FIR. Runs only on the CLI. */
  public fun firHints(factory: (FirSession) -> FirContributionHintProvider) {
    hintFactories += factory
  }

  /** Add a contribution to every graph in [scope] in both FIR and IR. */
  public fun contribute(scope: ClassId, contribution: GraphContribution) {
    val entries = listOf(contribution)
    contributions { requested ->
      if (requested == scope) {
        entries
      } else {
        emptyList()
      }
    }
  }

  /** Supply the same contributions to graphs merged in either phase. */
  public fun contributions(provider: ContributionProvider) {
    firProviders += { provider }
    irContributions { provider }
  }

  /**
   * Discover contributions using FIR predicates. Implement [FirContributionProvider.snapshotForIr]
   * if IR also needs this provider's contributions.
   */
  public fun firContributions(factory: (FirSession) -> FirContributionProvider) {
    firProviders += factory
  }

  /** Supply contributions for IR graph merging, including dynamic and child graphs. */
  public fun irContributions(factory: (IrPluginContext) -> ContributionProvider) {
    irProviders += factory
  }

  /** Check array class literals in the named annotation arguments that affect key selection. */
  internal fun arrayKey(annotation: ClassId, vararg parameters: Name) {
    require(parameters.isNotEmpty()) { "Specify the key parameters of $annotation" }
    val previous = arrayKeys[annotation] ?: KeyParameters.NONE
    arrayKeys[annotation] = KeyParameters { it in parameters || previous.includes(it) }
  }

  /** Generate missing IR declarations before any registered body generators run. */
  public fun irDeclarations(factory: () -> IrGenerationExtension) {
    declarations += factory
  }

  /** Implement generated declarations before Metro indexes the module. */
  public fun irBodies(factory: () -> IrGenerationExtension) {
    bodies += factory
  }

  internal fun createFirProviders(session: FirSession): List<ContributionProvider> =
    firProviders.map {
      it(session)
    }

  internal val hasFirProviders: Boolean
    get() = firProviders.isNotEmpty()

  // Each platform checker has its own lazy initializer and appends to the same list.
  @Synchronized
  internal fun addSnapshot(snapshot: ContributionProvider) {
    snapshots += snapshot
  }

  internal fun createIrProviders(context: IrPluginContext): List<ContributionProvider> =
    irProviders.map { it(context) } + snapshots

  /** Register all declaration generators first, followed by the body generators. */
  internal fun registerIrExtensions(register: (IrGenerationExtension) -> Unit) {
    declarations.forEach { register(it()) }
    bodies.forEach { register(it()) }
  }
}
