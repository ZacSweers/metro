// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataKey
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataRegistry
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.name.ClassId

private object ContributionHintBindingScope : FirDeclarationDataKey()

/** The binding scope whose provider container will be generated in IR for this source hint. */
internal var FirFunction.contributionHintBindingScope: ClassId? by
  FirDeclarationDataRegistry.data(ContributionHintBindingScope)

internal val IrSimpleFunction.contributionHintBindingScope: ClassId?
  get() = (metadata as? FirMetadataSource.Function)?.fir?.contributionHintBindingScope
