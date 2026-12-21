// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.Origins
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationContainer
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.util.isLocal

/**
 * The declarations present before local generation starts. Only intrinsic lowering walks bodies, so
 * it sees calls in generated defaults too.
 */
internal class ModuleDiscovery
private constructor(
  val classes: List<IrClass>,
  val hints: List<IrSimpleFunction>,
) {
  companion object {
    fun scan(module: IrModuleFragment): ModuleDiscovery {
      val classes = mutableListOf<IrClass>()
      val hints = mutableListOf<IrSimpleFunction>()

      fun collect(container: IrDeclarationContainer) {
        for (declaration in container.declarations) {
          when (declaration) {
            is IrClass -> {
              val isEnum =
                declaration.kind == ClassKind.ENUM_CLASS || declaration.kind == ClassKind.ENUM_ENTRY
              if (!isEnum && !declaration.isLocal) {
                classes += declaration
              }

              collect(declaration)
            }

            is IrSimpleFunction if declaration.origin == Origins.ContributionHint -> {
              hints += declaration
            }
          }
        }
      }

      module.files.forEach(::collect)
      return ModuleDiscovery(classes, hints)
    }
  }
}
