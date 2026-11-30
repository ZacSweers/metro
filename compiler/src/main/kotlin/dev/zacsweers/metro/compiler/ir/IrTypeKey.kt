// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.expectAs
import dev.zacsweers.metro.compiler.graph.BaseTypeKey
import dev.zacsweers.metro.compiler.graph.compareTypeKeys
import dev.zacsweers.metro.compiler.graph.identity.TypeKeyIdentity
import dev.zacsweers.metro.compiler.symbols.Symbols
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.defaultType

internal class IrTypeKey
private constructor(
  override val type: IrType,
  override val qualifier: IrAnnotation?,
  // TODO these extra properties are awkward. Should we make this a sealed class?
  val multibindingKeyData: MultibindingKeyData? = null,
  val originalType: IrType,
) : BaseTypeKey<IrType, IrAnnotation, IrTypeKey> {

  val classId by irLazy { type.rawTypeOrNull()?.classId }

  override val identity: TypeKeyIdentity by irLazy {
    TypeKeyIdentity(type.typeIdentity(), qualifier?.identity)
  }

  private var cachedRender: String? = null
  private var cachedHashCode: Int = 0

  val hasTypeArgs: Boolean
    get() = type is IrSimpleType && type.arguments.isNotEmpty()

  /** Whether one of this key's immediate type arguments is a star projection. */
  val hasStarArgument: Boolean by irLazy { type.hasStarArgument() }

  /**
   * If this type key has a `@MultibindingElement` qualifier, returns the `bindingId` that
   * identifies which multibinding (Set or Map) this contribution belongs to.
   */
  val multibindingBindingId: String? by irLazy {
    val qualifierIr = qualifier?.ir ?: return@irLazy null
    if (qualifierIr.annotationClass.classId != Symbols.ClassIds.MultibindingElement) {
      return@irLazy null
    }
    @Suppress("UNCHECKED_CAST") (qualifierIr.arguments[0] as? IrConst)?.value?.expectAs<String>()
  }

  /**
   * If this type key has a `@MultibindingElement` qualifier, returns the `elementId` that
   * disambiguates this element from other elements in the multibinding.
   */
  val multibindingBindingElementId: String? by irLazy {
    val qualifierIr = qualifier?.ir ?: return@irLazy null
    if (qualifierIr.annotationClass.classId != Symbols.ClassIds.MultibindingElement) {
      return@irLazy null
    }
    @Suppress("UNCHECKED_CAST") (qualifierIr.arguments[1] as? IrConst)?.value?.expectAs<String>()
  }

  override fun copy(type: IrType, qualifier: IrAnnotation?): IrTypeKey =
    copy(type, qualifier, multibindingKeyData, originalType)

  fun copy(
    type: IrType = this.type,
    qualifier: IrAnnotation? = this.qualifier,
    multibindingKeyData: MultibindingKeyData? = this.multibindingKeyData,
    originalType: IrType = this.originalType,
  ): IrTypeKey = IrTypeKey(type, qualifier, multibindingKeyData, originalType)

  override fun render(
    short: Boolean,
    includeQualifier: Boolean,
    useRelativeClassNames: Boolean,
  ): String =
    renderWithOptions(
      short = short,
      includeQualifier = includeQualifier,
      useOriginalQualifier = false,
      useRelativeClassNames = useRelativeClassNames,
    )

  /**
   * Renders the same key as [render] for an error report. The qualifier leaves out the arguments
   * its use site didn't write, so `@Tagged Int` doesn't print as `@Tagged(<null>) Int`.
   *
   * A multibinding element keeps its synthetic qualifier here, as it does in [render]. Call
   * [renderWithOptions] to print the multibinding's own qualifier.
   */
  override fun renderDiagnostic(
    short: Boolean,
    includeQualifier: Boolean,
    useRelativeClassNames: Boolean,
  ): String =
    renderWithOptions(
      short = short,
      includeQualifier = includeQualifier,
      useOriginalQualifier = false,
      useRelativeClassNames = useRelativeClassNames,
      omitDefaultedArguments = true,
    )

  /**
   * Renders this key with each option set by the caller. [render] and [renderDiagnostic] call it
   * with fixed options.
   *
   * [omitDefaultedArguments] renders the qualifier with [IrAnnotation.renderForDiagnostic]. That
   * leaves out the arguments its use site didn't write. It's off by default because [render] and
   * [toString] share this function. Report files and graph metadata print their text. Set it for
   * text that goes in an error report.
   */
  fun renderWithOptions(
    short: Boolean,
    includeQualifier: Boolean = true,
    useOriginalQualifier: Boolean = includeQualifier,
    useRelativeClassNames: Boolean = false,
    omitDefaultedArguments: Boolean = false,
  ): String = buildString {
    if (includeQualifier) {
      var qualifierToRender = qualifier
      if (useOriginalQualifier) {
        // When rendering qualifiers, render the original qualifier rather than the synthetic
        // MultibindingElement qualifier if one is present
        multibindingKeyData?.multibindingTypeKey?.let { qualifierToRender = it.qualifier }
      }
      qualifierToRender?.let {
        val renderedQualifier =
          if (omitDefaultedArguments) {
            it.renderForDiagnostic(short, useRelativeClassNames = useRelativeClassNames)
          } else {
            it.render(short, useRelativeClassNames = useRelativeClassNames)
          }
        append(renderedQualifier)
        append(" ")
      }
    }
    type.renderTo(this, short, useRelativeClassNames = useRelativeClassNames)
  }

  override fun toString(): String {
    var result = cachedRender
    if (result == null) {
      result = render(short = false, includeQualifier = true)
      cachedRender = result
    }
    return result
  }

  override fun compareTo(other: IrTypeKey): Int {
    if (this === other) return 0
    return compareTypeKeys(this, other)
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (javaClass != other?.javaClass) return false

    other as IrTypeKey

    // Fast fail: If hash codes differ, they are definitely not equal
    if (hashCode() != other.hashCode()) return false

    // Structural compare. Both `IrType` and `IrAnnotation` provide structural equals/hashCode, so
    // this avoids materializing/comparing the diagnostic render string on every map operation.
    return type == other.type && qualifier == other.qualifier
  }

  // Optimized hashCode that uses a cached hashCode
  override fun hashCode(): Int {
    var h = cachedHashCode
    if (h == 0) {
      h = type.hashCode()
      h = 31 * h + (qualifier?.hashCode() ?: 0)
      cachedHashCode = h
    }
    return h
  }

  data class MultibindingKeyData(
    /**
     * For multibinding contributions, this is the original multibinding type key (Set<T> or Map<K,
     * V>) that this contribution belongs to. Used to implicitly create the multibinding when
     * processing parent graph contributions.
     */
    val multibindingTypeKey: IrTypeKey? = null,
    /** The original @MapKey annotation for multibinding map contributions. */
    val mapKey: IrAnnotation? = null,
    val isElementsIntoSet: Boolean = false,
    /** Encoded callable qualifier when collection iteration order differs from source key order. */
    val orderQualifier: String? = null,
  )

  companion object {
    context(context: IrMetroContext)
    operator fun invoke(clazz: IrClass): IrTypeKey {
      return invoke(clazz.defaultType, with(context) { clazz.qualifierAnnotation() })
    }

    operator fun invoke(
      type: IrType,
      qualifier: IrAnnotation? = null,
      multibindingKeyData: MultibindingKeyData? = null,
    ): IrTypeKey {
      // Canonicalize on the way through
      return IrTypeKey(
        type.canonicalize(patchMutableCollections = false, context = null),
        qualifier,
        multibindingKeyData,
        type,
      )
    }
  }
}

internal fun IrTypeKey.requireSetElementType(): IrType {
  return type.requireSimpleType().arguments[0].typeOrFail
}

internal fun IrTypeKey.requireMapKeyType(): IrType {
  return type.requireSimpleType().arguments[0].typeOrFail
}

internal fun IrTypeKey.requireMapValueType(): IrType {
  return type.requireSimpleType().arguments[1].typeOrFail
}

internal fun IrTypeKey.remapTypes(typeRemapper: TypeRemapper): IrTypeKey {
  if (type !is IrSimpleType) return this
  return IrTypeKey(typeRemapper.remapType(type), qualifier, multibindingKeyData)
}
