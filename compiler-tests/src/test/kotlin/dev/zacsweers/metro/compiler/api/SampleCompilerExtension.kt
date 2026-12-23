// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api

import dev.zacsweers.metro.compiler.api.fir.FirContributionHintProvider

/** Sample plugins enabled by WITH_SAMPLE_EXTENSIONS. */
internal object SampleCompilerExtension : MetroCompilerExtension {
  override fun MetroExtensionRegistrar.register() {
    val compat = compatContext
    firDeclarations { GenerateImplExtension(it, compat) }
    firDeclarations { GenerateProvidesContributionExtension(it, compat) }
    firDeclarations { GenerateBindsContributionExtension(it, compat) }
    firDeclarations { GenerateDependencyGraphExtension(it, compat) }
    firDeclarations { GraphExtensionGenerator(it, compat) }
    firDeclarations { GenerateProvidesInGraphExtension(it, compat) }

    firContributions(::ImplContributions)
    firContributions(::ProvidesContributions)
    firContributions(::BindsContributions)
    firContributions(::GraphExtensionContributions)
    contributions(SampleContributionProvider)
    firContributions(::CommonEntryPoints)
    firHints { FirContributionHintProvider { listOf(SampleContributionProvider.hint) } }

    irBodies(::GenerateImplIrExtension)
    irBodies(::GenerateProvidesContributionIrExtension)
    irBodies(::GenerateProvidersInGraphIrExtension)
  }
}
