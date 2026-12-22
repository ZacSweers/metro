// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.circuit

import dev.zacsweers.metro.compiler.api.MetroCompilerExtension
import dev.zacsweers.metro.compiler.api.MetroExtensionRegistrar

/** Registers the Circuit generators and checks selected for this compilation. */
public class CircuitCompilerExtension : MetroCompilerExtension {
  override fun MetroExtensionRegistrar.register() {
    if (!options.enableCircuitCodegen) {
      return
    }

    val compat = compatContext
    val diagnostics = CircuitDiagnostics(compat)
    firDiagnostics(diagnostics)
    firSessionComponent { session -> CircuitSymbols.Fir(session, diagnostics, compat) }
    firCheckers(::CircuitFirCheckers)
    firCheckers(::CircuitSerializableFirCheckers)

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

    irBodies { CircuitIrExtension.create(classIds, compat) }
    irBodies { CircuitSerializableIrExtension.create(options.generateClassesInIr, compat) }
  }
}
