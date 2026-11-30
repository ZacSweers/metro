// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.backend.common.extensions.IrGeneratedDeclarationsRegistrar
import org.jetbrains.kotlin.backend.common.fileForTopLevelPluginDeclarations
import org.jetbrains.kotlin.ir.declarations.IrFile

@CompatApi(
  since = "2.5.0-dev-7307",
  reason = CompatApi.Reason.ABI_CHANGE,
  message = "fileForTopLevelPluginDeclarations moved from backend.common to ir",
)
public actual var IrFile.fileForTopLevelPluginDeclarationsCompat: Boolean by
  IrFile::fileForTopLevelPluginDeclarations

@CompatApi(
  since = "2.5.0-dev-7307",
  reason = CompatApi.Reason.COMPAT,
  message =
    "Metro's companion-block support starts with the 2.5.0-dev-7307 adapter (Kotlin 2.5.0-Beta1). Older adapters report false.",
)
public actual val supportsCompanionBlocks: Boolean
  get() = false

@CompatApi(
  since = "2.5.0-dev-7307",
  reason = COMPAT,
  message = "KT-90383 messes up metadata for companion blocks",
)
public actual fun IrGeneratedDeclarationsRegistrar.workaroundCompanionBlockBugs():
  IrGeneratedDeclarationsRegistrar = this
