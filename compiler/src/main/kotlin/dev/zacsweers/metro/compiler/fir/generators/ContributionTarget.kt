// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.api.fir.MetroFirDeclarationGenerationExtension.ContributionTarget
import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataKey
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataRegistry
import org.jetbrains.kotlin.ir.declarations.IrClass

private object ContributionTargetKey : FirDeclarationDataKey()

/**
 * The source class and resolved scope of a generated contribution interface or provider container.
 */
internal var FirClass.contributionTarget: ContributionTarget? by
  FirDeclarationDataRegistry.data(ContributionTargetKey)

internal val IrClass.contributionTarget: ContributionTarget?
  get() = (metadata as? FirMetadataSource.Class)?.fir?.contributionTarget
