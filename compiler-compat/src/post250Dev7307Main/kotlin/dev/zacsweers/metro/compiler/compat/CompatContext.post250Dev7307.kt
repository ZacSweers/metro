// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.backend.common.extensions.IrGeneratedDeclarationsRegistrar
import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.containingClassForStaticMemberAttr
import org.jetbrains.kotlin.fir.declarations.impl.FirDeclarationStatusImpl
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrAnnotation
import org.jetbrains.kotlin.ir.fileForTopLevelPluginDeclarations
import org.jetbrains.kotlin.ir.util.isObject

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
  get() = true

@CompatApi(
  since = "2.5.0-dev-7307",
  reason = COMPAT,
  message = "KT-90383 messes up metadata for companion blocks",
)
public actual fun IrGeneratedDeclarationsRegistrar.workaroundCompanionBlockBugs():
  IrGeneratedDeclarationsRegistrar = CompanionBlocksIrGeneratedDeclarationsRegistrar(this)

private class CompanionBlocksIrGeneratedDeclarationsRegistrar(
  private val delegate: IrGeneratedDeclarationsRegistrar,
) : IrGeneratedDeclarationsRegistrar() {
  override fun addCustomMetadataExtension(
    irDeclaration: IrDeclaration,
    pluginId: String,
    data: ByteArray,
  ) = delegate.addCustomMetadataExtension(irDeclaration, pluginId, data)

  override fun addMetadataVisibleAnnotationsToElement(
    declaration: IrDeclaration,
    annotations: List<IrAnnotation>,
  ) = delegate.addMetadataVisibleAnnotationsToElement(declaration, annotations)

  override fun getCustomMetadataExtension(
    irDeclaration: IrDeclaration,
    pluginId: String,
  ): ByteArray? = delegate.getCustomMetadataExtension(irDeclaration, pluginId)

  override fun getMetadataVisibleAnnotationsForElement(
    declaration: IrDeclaration,
  ): MutableList<IrAnnotation> = delegate.getMetadataVisibleAnnotationsForElement(declaration)

  override fun registerClassAsMetadataVisible(irClass: IrClass) {
    delegate.registerClassAsMetadataVisible(irClass)
    irClass.repairCompanionBlockMetadata()
  }

  override fun registerConstructorAsMetadataVisible(irConstructor: IrConstructor) =
    delegate.registerConstructorAsMetadataVisible(irConstructor)

  override fun registerFunctionAsMetadataVisible(irFunction: IrSimpleFunction) {
    delegate.registerFunctionAsMetadataVisible(irFunction)
    irFunction.repairCompanionBlockMetadata()
  }

  override fun registerPropertyAsMetadataVisible(irProperty: IrProperty) =
    delegate.registerPropertyAsMetadataVisible(irProperty)

  private fun IrClass.repairCompanionBlockMetadata() {
    // Kotlin's class registrar creates callable metadata recursively.
    for (declaration in declarations) {
      when (declaration) {
        is IrSimpleFunction -> declaration.repairCompanionBlockMetadata()
        is IrClass -> declaration.repairCompanionBlockMetadata()
        else -> {}
      }
    }
  }

  private fun IrSimpleFunction.repairCompanionBlockMetadata() {
    if (dispatchReceiverParameter != null) {
      return
    }
    val owner = parent as? IrClass ?: return
    if (owner.isObject) {
      return
    }
    val function = (metadata as? FirMetadataSource.Function)?.fir ?: return
    val ownerClass = (owner.metadata as? FirMetadataSource.Class)?.fir ?: return
    // This declaration must be updated in place because the metadata service retains it.
    val status = function.status as FirDeclarationStatusImpl
    status.isStatic = true
    // Keep `operator` so a receiverless `invoke()` creator still supports `AppGraph()` calls.
    status.isOperator = isOperator
    function.containingClassForStaticMemberAttr = ownerClass.symbol.toLookupTag()
  }
}
