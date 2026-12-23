// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.hilt

import dev.zacsweers.metro.compiler.api.MetroCompilerExtension
import dev.zacsweers.metro.compiler.api.MetroExtensionRegistrar
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar

/** Registers Hilt discovery and graph contributions for a single compilation. */
public class HiltCompilerExtension : MetroCompilerExtension {
  override fun MetroExtensionRegistrar.register() {
    if (!options.enableHiltInterop) {
      return
    }

    arrayKey(HiltSymbols.InstallIn, StandardNames.DEFAULT_VALUE_PARAMETER)
    firRegistrars += HiltFirExtensionRegistrar()
    firContributions { session -> session.hilt }

    if (options.generateClassesInIr) {
      firHints { session -> HiltFirDeclarationExtension(session, options) }
    } else {
      firDeclarations { session -> HiltFirDeclarationExtension(session, options) }
    }
  }
}

private class HiltFirExtensionRegistrar : FirExtensionRegistrar() {
  override fun ExtensionRegistrarContext.configurePlugin() {
    +::HiltSessionComponent
  }
}
