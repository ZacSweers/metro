// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.fir.expressions.builder.FirResolvedQualifierBuilder
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.util.getValueArgument
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

@CompatApi(
  since = "2.4.20-Beta2",
  reason = CompatApi.Reason.ABI_CHANGE,
  message = "FirResolvedQualifier.symbol was renamed and isFullyQualified was removed",
)
public actual fun FirResolvedQualifierBuilder.setSymbolAndQualifier(
  classId: ClassId,
  classSymbol: FirClassLikeSymbol<*>,
) {
  symbol = classSymbol
  isFullyQualified = true
}

@CompatApi(
  since = "2.4.20-Beta2",
  reason = CompatApi.Reason.ABI_CHANGE,
  message = "IrAnnotation arguments moved from getValueArgument(Name) to argumentMapping",
)
public actual fun IrConstructorCall.getAnnotationArgument(name: Name): IrExpression? =
  getValueArgument(name)
