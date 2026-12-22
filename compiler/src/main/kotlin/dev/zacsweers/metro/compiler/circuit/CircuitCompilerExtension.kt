// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.circuit

import dev.zacsweers.metro.compiler.api.MetroCompilerExtension
import dev.zacsweers.metro.compiler.api.MetroExtensionRegistrar
import dev.zacsweers.metro.compiler.compat.CompatContext
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar

/** Registers the Circuit generators and checks selected for this compilation. */
public class CircuitCompilerExtension : MetroCompilerExtension {
  override fun MetroExtensionRegistrar.register() {
    if (!options.enableCircuitCodegen) {
      return
    }

    val compat = compatContext
    firRegistrars += CircuitFirExtensionRegistrar(compat)

    if (options.generateCircuitFactoriesInFir) {
      firDeclarations { CircuitFirExtension(it, compat) }
    }

    // Common metadata compilations never reach IR. The expect declaration owns the registration.
    val expectOnly = !options.generateCircuitSerializerRegistrationsInFir
    firDeclarations {
      CircuitSerializableFirExtension(it, compat, expectDeclarationsOnly = expectOnly)
    }

    if (!options.generateClassesInIr) {
      firContributions { CircuitContributionExtension(it, compat) }
      firContributions(::CircuitSerializableContributionExtension)
    }

    if (expectOnly) {
      irDeclarations { CircuitSerializableIrDeclarationGenerationExtension.create(compat) }
    }

    if (!options.generateCircuitFactoriesInFir) {
      irDeclarations { CircuitIrDeclarationGenerationExtension.create(classIds, compat) }
    }

    irBodies { CircuitIrExtension(classIds.circuitInjectAnnotations, compat, headerMode) }
    irBodies { CircuitSerializableIrExtension(options.generateClassesInIr, compat, headerMode) }
  }
}

private class CircuitFirExtensionRegistrar(private val compat: CompatContext) :
  FirExtensionRegistrar() {
  override fun ExtensionRegistrarContext.configurePlugin() {
    val diagnostics = CircuitDiagnostics(compat)
    +{ session: FirSession -> CircuitSymbols.Fir(session, diagnostics, compat) }
    +::CircuitFirCheckers
    +::CircuitSerializableFirCheckers
    registerDiagnosticContainers(diagnostics)
  }
}
