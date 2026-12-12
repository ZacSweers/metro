// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.stableDeclarationOrder
import dev.zacsweers.metro.compiler.compat.stableTypeOrder
import dev.zacsweers.metro.compiler.ir.metroDumpKotlinLike
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationContainer
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrTypeParameter
import org.jetbrains.kotlin.ir.expressions.IrFunctionExpression
import org.jetbrains.kotlin.ir.util.FakeOverridesStrategy
import org.jetbrains.kotlin.ir.util.KotlinLikeDumpOptions
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.ir.util.dumpKotlinLike
import org.jetbrains.kotlin.ir.visitors.IrVisitor
import org.jetbrains.kotlin.test.backend.handlers.AbstractIrHandler
import org.jetbrains.kotlin.test.backend.handlers.IrTextDumpHandler.Companion.groupWithTestFiles
import org.jetbrains.kotlin.test.backend.handlers.assertFileDoesntExist
import org.jetbrains.kotlin.test.backend.ir.IrBackendInput
import org.jetbrains.kotlin.test.directives.CodegenTestDirectives.EXTERNAL_FILE
import org.jetbrains.kotlin.test.directives.FirDiagnosticsDirectives
import org.jetbrains.kotlin.test.directives.model.DirectivesContainer
import org.jetbrains.kotlin.test.model.BackendKind
import org.jetbrains.kotlin.test.model.TestModule
import org.jetbrains.kotlin.test.services.TestServices
import org.jetbrains.kotlin.test.services.moduleStructure
import org.jetbrains.kotlin.test.utils.MultiModuleInfoDumper
import org.jetbrains.kotlin.test.utils.withExtension

/**
 * Like [org.jetbrains.kotlin.test.backend.handlers.IrPrettyKotlinDumpHandler] but uses
 * [betterDumpKotlinLike] so that nested class names are fully qualified in the dump output.
 *
 * Triggered by [MetroDirectives.METRO_DUMP_KT_IR] instead of `DUMP_KT_IR` to avoid conflicts with
 * the built-in handler.
 */
class MetroIrPrettyKotlinDumpHandler(
  testServices: TestServices,
  artifactKind: BackendKind<IrBackendInput>,
  compatContext: CompatContext,
) : AbstractIrHandler(testServices, artifactKind), CompatContext by compatContext {
  companion object {
    const val DUMP_EXTENSION = "kt.txt"
  }

  private val dumper = MultiModuleInfoDumper("// MODULE: %s")

  override val directiveContainers: List<DirectivesContainer>
    get() = listOf(MetroDirectives, FirDiagnosticsDirectives)

  override fun processModule(module: TestModule, info: IrBackendInput) {
    if (MetroDirectives.METRO_DUMP_KT_IR !in module.directives) return

    val options =
      KotlinLikeDumpOptions(
        printFilePath = false,
        printFakeOverridesStrategy = FakeOverridesStrategy.NONE,
        stableOrder = false,
        printExpectDeclarations = module.languageVersionSettings.languageVersion.usesK2,
        inferElseBranches = true,
      )

    val irFiles = info.irModuleFragment.files
    val builder = dumper.builderForModule(module.name)
    val allModules = testServices.moduleStructure.modules
    val filteredIrFiles =
      irFiles
        .groupWithTestFiles(testServices, ordered = true)
        .filterNot { (moduleAndFile, _) ->
          moduleAndFile?.second?.let { EXTERNAL_FILE in it.directives || it.isAdditional } ?: false
        }
        .map { it.second }
    val printFileName = filteredIrFiles.size > 1 || allModules.size > 1
    val modifiedOptions = options.copy(printFileName = printFileName)
    for (irFile in filteredIrFiles) {
      val dump = irFile.copyWithStableDumpOrder().metroDumpKotlinLike(modifiedOptions)
      // Kotlin 2.5 spells static member functions as companion functions in IR dumps.
      builder.append(dump.replace("/* static */ fun ", "companion fun "))
      if (MetroDirectives.METRO_DUMP_FUNCTION_EXPRESSION_TYPES in module.directives) {
        val expressionTypes = mutableListOf<String>()
        builder.appendLine("// Function expression types:")
        irFile.accept(
          object : IrVisitor<Unit, Unit>() {
            override fun visitElement(element: IrElement, data: Unit) {
              element.acceptChildren(this, data)
            }

            override fun visitFunctionExpression(expression: IrFunctionExpression, data: Unit) {
              expressionTypes += expression.type.dumpKotlinLike()
              super.visitFunctionExpression(expression, data)
            }
          },
          Unit,
        )
        for (type in expressionTypes.sorted()) {
          builder.appendLine("// $type")
        }
      }
    }
  }

  override fun processAfterAllModules(someAssertionWasFailed: Boolean) {
    val moduleStructure = testServices.moduleStructure
    val expectedFile = moduleStructure.originalTestDataFiles.first().withExtension(DUMP_EXTENSION)

    if (dumper.isEmpty()) {
      assertions.assertFileDoesntExist(expectedFile, MetroDirectives.METRO_DUMP_KT_IR)
    } else {
      assertions.assertEqualsToFile(expectedFile, dumper.generateResultingDump())
    }
  }

  /** Orders a dump copy so Kotlin's sorting changes don't affect the shared goldens. */
  private fun IrFile.copyWithStableDumpOrder(): IrFile {
    val copy = deepCopyWithSymbols()
    copy.accept(
      object : IrVisitor<Unit, Unit>() {
        override fun visitElement(element: IrElement, data: Unit) {
          if (element is IrDeclarationContainer) {
            val ordered = element.declarations.stableDeclarationOrder()
            element.declarations.clear()
            element.declarations.addAll(ordered)
          }
          when (element) {
            is IrClass -> element.superTypes = element.superTypes.stableTypeOrder()
            is IrTypeParameter -> element.superTypes = element.superTypes.stableTypeOrder()
          }
          element.acceptChildren(this, data)
        }
      },
      Unit,
    )
    return copy
  }
}
