// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.setDispatchReceiver
import dev.zacsweers.metro.compiler.ir.thisReceiverOrFail
import org.jetbrains.kotlin.descriptors.DescriptorVisibility
import org.jetbrains.kotlin.ir.builders.declarations.addBackingField
import org.jetbrains.kotlin.ir.builders.declarations.addGetter
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.irAttribute
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.copyTo
import org.jetbrains.kotlin.ir.util.parentAsClass

internal enum class PropertyKind {
  FIELD,
  GETTER,
}

/**
 * Implementation note: sometimes these properties may be "mutable" because they are set in chunked
 * inits, but we always mark them as `val` anyway because the IR code gen will just set the field
 * directly in those cases.
 */
@IgnorableReturnValue
context(context: IrMetroContext)
internal fun IrProperty.ensureInitialized(
  propertyKind: PropertyKind,
  type: IrType = graphPropertyData!!.type,
  backingFieldVisibility: DescriptorVisibility? = null,
): IrProperty = apply {
  if (backingField == null && getter == null) {
    when (propertyKind) {
      FIELD ->
        with(context) {
          addBackingField {
            this.type = type
            // Some backends validate Kotlin backing fields as private, while other generated
            // fields historically matched the property visibility.
            this.visibility = backingFieldVisibility ?: this@ensureInitialized.visibility
          }
        }
      GETTER -> addGetter {
          this.returnType = type
          this.visibility = this@ensureInitialized.visibility
        }
          .apply {
            setDispatchReceiver(
              this@ensureInitialized.parentAsClass.thisReceiverOrFail.copyTo(this),
            )
          }
    }
  }
}

internal var IrProperty.graphPropertyData: GraphPropertyData? by irAttribute(copyByDefault = false)

internal data class GraphPropertyData(val contextKey: IrContextualTypeKey, val type: IrType)
