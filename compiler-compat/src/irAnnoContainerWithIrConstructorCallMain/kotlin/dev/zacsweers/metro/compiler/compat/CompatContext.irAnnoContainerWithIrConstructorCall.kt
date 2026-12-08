// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.expressions.IrAnnotation
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.impl.IrAnnotationImpl

@CompatApi(
  since = "2.4.0",
  reason = ABI_CHANGE,
  message = "2.4 changed IrAnnotationContainer.annotations from IrConstructorCall to IrAnnotation",
)
public actual fun IrAnnotationContainer.annotationsCompat(): List<IrAnnotation> = annotations.map {
  it.toIrAnnotation()
}

private fun IrConstructorCall.toIrAnnotation(): IrAnnotation {
  if (this is IrAnnotation) return this
  val call = this
  return IrAnnotationImpl(
      startOffset = startOffset,
      endOffset = endOffset,
      type = type,
      symbol = symbol,
      typeArgumentsCount = typeArguments.size,
      constructorTypeArgumentsCount = constructorTypeArgumentsCount,
      origin = origin,
      source = source,
    )
    .apply {
      for (param in call.symbol.owner.parameters) {
        arguments[param.indexInParameters] = call.arguments[param.indexInParameters]
      }
    }
}
