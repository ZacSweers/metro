// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataKey
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataRegistry
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.name.ClassId

/** The class and scope that a generated container provides bindings for. */
internal class ContributionProviderTarget(val contributingClassId: ClassId, val scope: ClassId) {
  object Attribute : FirDeclarationDataKey()
}

internal var FirClass.contributionProviderTarget: ContributionProviderTarget? by
  FirDeclarationDataRegistry.data(ContributionProviderTarget.Attribute)

internal val IrClass.contributionProviderTarget: ContributionProviderTarget?
  get() = (metadata as? FirMetadataSource.Class)?.fir?.contributionProviderTarget
