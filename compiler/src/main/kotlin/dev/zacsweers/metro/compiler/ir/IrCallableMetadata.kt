// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.drewhamilton.poko.Poko
import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.getAnnotation
import dev.zacsweers.metro.compiler.expectAs
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.proto.SignatureCarrier
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.symbols.Symbols
import org.jetbrains.kotlin.ir.builders.declarations.buildProperty
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrDeclarationParent
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrTypeParameter
import org.jetbrains.kotlin.ir.expressions.IrAnnotation
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.util.callableId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.copyTo
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.isPropertyAccessor
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.propertyIfAccessor
import org.jetbrains.kotlin.ir.util.remapTypes
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.Name

/** Representation of the `@CallableMetadata` annotation contents. */
@Poko
internal class IrCallableMetadata(
  val callableId: CallableId,
  val signatureCallableId: CallableId,
  val annotations: MetroAnnotations<MetroIrAnnotation>,
  val isPropertyAccessor: Boolean,
  /** The name for the generated newInstance function. */
  val newInstanceName: Name?,
  /** Companion-block providers don't require a source-container receiver. */
  val isCompanionBlockMember: Boolean,
  @Poko.Skip val function: IrSimpleFunction,
  @Poko.Skip val signatureFunction: IrSimpleFunction,
  /**
   * The source callable's own type parameters, as declared on [function]. Types in [function]'s
   * signature mention exactly these symbols for function-level type parameters. They're empty for
   * ordinary callables.
   *
   * A [function] reconstructed from another module's signature carrier can also declare copies of
   * its container's type parameters. Those come first and aren't part of this list.
   */
  @Poko.Skip val functionTypeParameters: List<IrTypeParameter>,
) {
  companion object {
    /**
     * Creates an [IrCallableMetadata] for in-compilation scenarios where we already have direct
     * access to the source function. This avoids the round-trip through the `@CallableMetadata`
     * annotation that external compilations require.
     */
    fun forInCompilation(
      sourceFunction: IrSimpleFunction,
      signatureFunction: IrSimpleFunction,
      annotations: MetroAnnotations<MetroIrAnnotation>,
      isPropertyAccessor: Boolean,
      newInstanceName: Name,
    ): IrCallableMetadata {
      val callableId =
        if (isPropertyAccessor) {
          sourceFunction.propertyIfAccessor.expectAs<IrProperty>().callableId
        } else {
          sourceFunction.callableId
        }
      return IrCallableMetadata(
        callableId = callableId,
        signatureCallableId = signatureFunction.callableId,
        annotations = annotations,
        isPropertyAccessor = isPropertyAccessor,
        newInstanceName = newInstanceName,
        isCompanionBlockMember = sourceFunction.isCompanionBlockMember,
        function = sourceFunction,
        signatureFunction = signatureFunction,
        functionTypeParameters = sourceFunction.typeParameters,
      )
    }
  }
}

context(context: IrMetroContext)
internal fun IrSimpleFunction.irCallableMetadata(
  sourceAnnotations: MetroAnnotations<MetroIrAnnotation>?,
  isInterop: Boolean,
): IrCallableMetadata {
  return propertyIfAccessor.irCallableMetadata(this, sourceAnnotations, isInterop)
}

context(context: IrMetroContext)
internal fun IrAnnotationContainer.irCallableMetadata(
  signatureFunction: IrSimpleFunction,
  sourceAnnotations: MetroAnnotations<MetroIrAnnotation>?,
  isInterop: Boolean,
  signatureCarrier: SignatureCarrier = SignatureCarrier.MIRROR_FUNCTION,
): IrCallableMetadata {
  if (isInterop) {
    return IrCallableMetadata(
      callableId = signatureFunction.callableId,
      signatureCallableId = signatureFunction.callableId,
      annotations =
        sourceAnnotations ?: signatureFunction.metroAnnotations(context.metroSymbols.classIds),
      isPropertyAccessor = signatureFunction.isPropertyAccessor,
      newInstanceName = signatureFunction.name,
      isCompanionBlockMember = false,
      function = signatureFunction,
      signatureFunction = signatureFunction,
      functionTypeParameters = signatureFunction.typeParameters,
    )
  }

  val callableMetadataAnno =
    getAnnotation(Symbols.FqNames.CallableMetadataClass)
      ?: reportCompilerBug(
        "No @CallableMetadata found on ${this.expectAsOrNull<IrDeclarationParent>()?.kotlinFqName}",
      )
  return callableMetadataAnno.toIrCallableMetadata(
    signatureFunction,
    sourceAnnotations,
    signatureCarrier,
  )
}

context(context: IrMetroContext)
internal fun IrAnnotation.toIrCallableMetadata(
  signatureFunction: IrSimpleFunction,
  sourceAnnotations: MetroAnnotations<MetroIrAnnotation>?,
  signatureCarrier: SignatureCarrier = SignatureCarrier.MIRROR_FUNCTION,
): IrCallableMetadata {
  val signatureParent = signatureFunction.parentAsClass
  val clazz =
    if (signatureCarrier == SignatureCarrier.CREATOR_FUNCTION && signatureParent.isCompanion) {
      signatureParent.parentAsClass
    } else {
      signatureParent
    }
  val parentClass = clazz.parentAsClass
  val callableName = getAnnotationStringValue(Symbols.Names.callableName)
  val propertyName = getAnnotationStringValue(Symbols.Names.propertyName)
  // Read back the original offsets in the original source
  val annoStartOffset = constArgumentOfTypeAt<Int>(2)!!
  val annoEndOffset = constArgumentOfTypeAt<Int>(3)!!
  val newInstanceName = constArgumentOfTypeAt<String>(4)?.asName()
  val isCompanionBlockMember = constArgumentOfTypeAt<Boolean>(5) == true
  val sourceCallableName = propertyName.ifBlank { callableName }.asName()
  val callableId =
    CallableId(
      clazz.classIdOrFail.outerClassId!!,
      sourceCallableName,
    )

  val isBindsMirror = clazz.name == Symbols.Names.BindsMirrorClass
  val containerTypeParameterCount =
    if (isBindsMirror) {
      0
    } else {
      parentClass.typeParameters.size
    }

  // Fake a reference to the real function by making a copy of its generated signature carrier.
  val function =
    signatureFunction.deepCopyWithSymbols().apply {
      // Property carriers are functions, so keep the getter name on the reconstructed function.
      name = callableName.asName()
      if (isBindsMirror && typeParameters.isNotEmpty()) {
        // The reconstructed member uses its container's type parameters. The mirror declares
        // copies of them first and then the binds function's own type parameters, which it keeps.
        val containerCount = parentClass.typeParameters.size
        remapTypes(typeRemapperFor(parentClass.typeParameters.map { it.defaultType }, this))

        typeParameters =
          ProviderTypeParameterOrder.splitByContainerCount(typeParameters, containerCount).function
        typeParameters.forEachIndexed { index, typeParameter -> typeParameter.index = index }
      }
      val sourceNeedsInstance = !parentClass.isObject && !isCompanionBlockMember
      val creatorCarriesInstance =
        signatureCarrier == SignatureCarrier.CREATOR_FUNCTION && sourceNeedsInstance
      if (creatorCarriesInstance) {
        val instanceParameter = regularParameters.firstOrNull()
        if (instanceParameter?.name != Symbols.Names.instance) {
          reportCompilerBug(
            "Expected an instance parameter on new-instance signature carrier for $callableId",
          )
        }
        parameters = parameters.filterNot { it === instanceParameter }
      }
      // The receiver copy keeps the type parameters owned by the original class.
      if (isCompanionBlockMember) {
        setDispatchReceiver(null)
      } else {
        val originalReceiver = parentClass.thisReceiverOrFail
        setDispatchReceiver(originalReceiver.copyTo(this, type = originalReceiver.type))
      }
      // Point at the original class
      parent = parentClass
    }

  if (propertyName.isNotBlank()) {
    // Synthesize the property too
    signatureFunction.factory
      .buildProperty {
        this.name = propertyName.asName()
        startOffset = annoStartOffset
        endOffset = annoEndOffset
      }
      .apply {
        parent = parentClass
        this.getter = function
        function.correspondingPropertySymbol = symbol
      }
  } else {
    function.startOffset = annoStartOffset
    function.endOffset = annoEndOffset
  }

  val annotations = sourceAnnotations ?: function.metroAnnotations(context.metroSymbols.classIds)
  return IrCallableMetadata(
    callableId = callableId,
    signatureCallableId = signatureFunction.callableId,
    annotations = annotations,
    isPropertyAccessor = propertyName.isNotBlank(),
    newInstanceName = newInstanceName,
    isCompanionBlockMember = isCompanionBlockMember,
    function = function,
    signatureFunction = signatureFunction,
    // Binds mirrors already dropped the container's copies above. Provider signature carriers
    // declare them before the function's own type parameters.
    functionTypeParameters =
      ProviderTypeParameterOrder.splitByContainerCount(
          function.typeParameters,
          containerTypeParameterCount,
        )
        .function,
  )
}
