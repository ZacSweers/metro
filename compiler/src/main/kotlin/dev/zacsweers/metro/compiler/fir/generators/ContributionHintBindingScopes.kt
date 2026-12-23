// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataKey
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataRegistry
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.name.ClassId

private object ContributionHintBindingScopes : FirDeclarationDataKey()

/** The binding scopes whose provider containers IR will generate for this source hint. */
internal var FirFunction.contributionHintBindingScopes: Set<ClassId>? by
  FirDeclarationDataRegistry.data(ContributionHintBindingScopes)

internal val IrSimpleFunction.contributionHintBindingScopes: Set<ClassId>?
  get() = (metadata as? FirMetadataSource.Function)?.fir?.contributionHintBindingScopes
