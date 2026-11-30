// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.backend.common.extensions.IrGeneratedDeclarationsRegistrar
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.util.KotlinLikeDumpOptions

@CompatApi(
  since = "2.4.20-dev-6138",
  reason = CompatApi.Reason.COMPAT,
  message = "2.4.20-dev-6138 supports Metro's metadata-visible IR-generated classes",
)
public actual val supportsIrGeneratedClasses: Boolean
  get() = false

@CompatApi(
  since = "2.4.20-dev-6138",
  reason = CompatApi.Reason.COMPAT,
  message = "2.4.20-dev-6138 supports metadata-visible IR-generated classes",
)
public actual fun IrGeneratedDeclarationsRegistrar.registerClassAsMetadataVisibleCompat(
  irClass: IrClass,
) {
  error("registerClassAsMetadataVisible is not supported by this Kotlin compiler version.")
}

@CompatApi(
  since = "2.4.20-dev-6138",
  reason = CompatApi.Reason.COMPAT,
  message = "2.4.20-dev-6138 supports metadata-visible IR-generated properties",
)
public actual fun IrGeneratedDeclarationsRegistrar.registerPropertyAsMetadataVisibleCompat(
  irProperty: IrProperty,
) {
  error("registerPropertyAsMetadataVisible is not supported by this Kotlin compiler version.")
}

@CompatApi(
  since = "2.4.20-dev-3583",
  reason = CompatApi.Reason.ABI_CHANGE,
  message = "2.4.20-dev-3583 upstreamed custom Kotlin-like IR name rendering",
)
public actual fun IrElement.dumpKotlinLike(
  options: KotlinLikeDumpOptions,
  classNameTransformer: (context: IrDeclaration?, declaration: IrDeclarationWithName) -> String,
): String = dumpKotlinLikeFallback(options, classNameTransformer)
