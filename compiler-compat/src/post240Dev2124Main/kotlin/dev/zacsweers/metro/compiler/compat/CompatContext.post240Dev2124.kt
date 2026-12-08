// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.cli.create
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.expressions.IrAnnotation

@CompatApi(
  since = "2.4.0",
  reason = CompatApi.Reason.ABI_CHANGE,
  message = "CompilerConfiguration.create() replaced direct construction",
)
public actual fun createCompilerConfiguration(): CompilerConfiguration =
  CompilerConfiguration.create()

@CompatApi(
  since = "2.4.0",
  reason = ABI_CHANGE,
  message = "2.4 changed IrAnnotationContainer.annotations from IrConstructorCall to IrAnnotation",
)
public actual fun IrAnnotationContainer.annotationsCompat(): List<IrAnnotation> = annotations
