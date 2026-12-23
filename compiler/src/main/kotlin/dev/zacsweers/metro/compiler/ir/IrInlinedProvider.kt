// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.ProviderValue
import dev.zacsweers.metro.compiler.inlineUnscopedProviderValue
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.proto.EnumEntryProto
import dev.zacsweers.metro.compiler.proto.InlinedProviderProto
import dev.zacsweers.metro.compiler.proto.InlinedValueProto
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrEnumEntry
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstKind
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrExpressionBody
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.expressions.IrGetField
import org.jetbrains.kotlin.ir.expressions.IrGetObjectValue
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.expressions.impl.IrConstImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetEnumValueImpl
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.SYNTHETIC_OFFSET
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

internal class IrInlinedProvider private constructor(private val value: Value) {

  /** Whether provider access can use an instance factory without evaluating the value early. */
  val canInlineProviderAccess: Boolean
    get() =
      when (value) {
        is ObjectValue,
        is EnumValue,
        is ClassLiteralValue -> false
        else -> true
      }

  fun toProto(): InlinedProviderProto = InlinedProviderProto(value_ = value.toProto())

  /**
   * Returns the materialized value expression or null if the value references a class that cannot
   * be resolved in the current compilation, e.g. an object class from an implementation dependency
   * of the providing module. Callers must fall back to the provider factory in that case.
   */
  context(context: IrMetroContext, scope: IrBuilderWithScope)
  fun materialize(type: IrType): IrExpression? = value.materialize(type)

  private sealed interface Value {
    fun toProto(): InlinedValueProto

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    fun materialize(type: IrType): IrExpression?
  }

  // The backend needs the literal's primitive type to box it for a wider return type.
  @JvmInline
  private value class ByteValue(val value: Byte) : Value {
    override fun toProto(): InlinedValueProto = InlinedValueProto(byte_value = value.toInt())

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression =
      IrConstImpl.byte(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, context.irBuiltIns.byteType, value)
  }

  @JvmInline
  private value class ShortValue(val value: Short) : Value {
    override fun toProto(): InlinedValueProto = InlinedValueProto(short_value = value.toInt())

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression =
      IrConstImpl.short(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, context.irBuiltIns.shortType, value)
  }

  @JvmInline
  private value class IntValue(val value: Int) : Value {
    override fun toProto(): InlinedValueProto = InlinedValueProto(int_value = value)

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression =
      IrConstImpl.int(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, context.irBuiltIns.intType, value)
  }

  @JvmInline
  private value class LongValue(val value: Long) : Value {
    override fun toProto(): InlinedValueProto = InlinedValueProto(long_value = value)

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression =
      IrConstImpl.long(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, context.irBuiltIns.longType, value)
  }

  @JvmInline
  private value class FloatValue(val value: Float) : Value {
    override fun toProto(): InlinedValueProto = InlinedValueProto(float_value = value)

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression =
      IrConstImpl.float(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, context.irBuiltIns.floatType, value)
  }

  @JvmInline
  private value class DoubleValue(val value: Double) : Value {
    override fun toProto(): InlinedValueProto = InlinedValueProto(double_value = value)

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression =
      IrConstImpl.double(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, context.irBuiltIns.doubleType, value)
  }

  @JvmInline
  private value class BooleanValue(val value: Boolean) : Value {
    override fun toProto(): InlinedValueProto = InlinedValueProto(bool_value = value)

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression =
      IrConstImpl.boolean(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, context.irBuiltIns.booleanType, value)
  }

  @JvmInline
  private value class StringValue(val value: String) : Value {
    override fun toProto(): InlinedValueProto = InlinedValueProto(string_value = value)

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression =
      IrConstImpl.string(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, type, value)
  }

  @JvmInline
  private value class CharValue(val value: Char) : Value {
    override fun toProto(): InlinedValueProto = InlinedValueProto(char_value = value.code)

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression =
      IrConstImpl.char(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, context.irBuiltIns.charType, value)
  }

  private data object NullValue : Value {
    override fun toProto(): InlinedValueProto = InlinedValueProto(is_null = true)

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression =
      IrConstImpl.constNull(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, type)
  }

  @JvmInline
  private value class ObjectValue(val classId: ClassId) : Value {
    override fun toProto(): InlinedValueProto =
      InlinedValueProto(object_class_id = classId.asString())

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression? {
      val scopeOwner = scope.scope.scopeOwnerSymbol.owner as IrDeclaration
      val symbol = scopeOwner.lookupClass(classId) ?: return null
      return scope.irGetObject(symbol)
    }
  }

  private data class EnumValue(val enumClassId: ClassId, val entryName: Name) : Value {
    override fun toProto(): InlinedValueProto =
      InlinedValueProto(
        enum_value =
          EnumEntryProto(enum_class_id = enumClassId.asString(), entry_name = entryName.asString()),
      )

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression? {
      val scopeOwner = scope.scope.scopeOwnerSymbol.owner as IrDeclaration
      val enumClass = scopeOwner.lookupClass(enumClassId)?.owner ?: return null
      val enumEntry =
        enumClass.declarations.filterIsInstance<IrEnumEntry>().singleOrNull {
          it.name == entryName
        } ?: return null
      return IrGetEnumValueImpl(SYNTHETIC_OFFSET, SYNTHETIC_OFFSET, type, enumEntry.symbol)
    }
  }

  @JvmInline
  private value class ClassLiteralValue(val classId: ClassId) : Value {
    override fun toProto(): InlinedValueProto =
      InlinedValueProto(class_literal_class_id = classId.asString())

    context(context: IrMetroContext, scope: IrBuilderWithScope)
    override fun materialize(type: IrType): IrExpression? {
      val scopeOwner = scope.scope.scopeOwnerSymbol.owner as IrDeclaration
      val symbol = scopeOwner.lookupClass(classId) ?: return null
      return scope.kClassReference(symbol)
    }
  }

  companion object {
    fun fromProto(proto: InlinedProviderProto?): IrInlinedProvider? {
      val value = proto?.value_ ?: return null
      return IrInlinedProvider(value.toValue() ?: return null)
    }

    fun fromProviderFactory(
      annotations: MetroAnnotations<IrAnnotation>,
      parameters: Parameters,
      realDeclaration: IrDeclaration?,
    ): IrInlinedProvider? {
      if (annotations.isScoped || realDeclaration == null) {
        return null
      }

      val generic = realDeclaration is IrFunction && realDeclaration.typeParameters.isNotEmpty()
      val value =
        inlineUnscopedProviderValue(
          hasParameters = parameters.allParameters.isNotEmpty(),
          hasTypeParameters = generic,
        ) {
          realDeclaration.inlinedProviderValue()
        } ?: return null

      return IrInlinedProvider(value)
    }

    private fun IrDeclaration.inlinedProviderValue(): ProviderValue<Value>? {
      return when (this) {
        is IrFunction ->
          when (val body = body) {
            is IrExpressionBody -> body.expression.toInlinedProviderValue()
            is IrBlockBody -> {
              val statement = body.statements.singleOrNull() as? IrReturn ?: return null
              statement.value.toInlinedProviderValue()
            }
            else -> null
          }
        is IrField -> initializer?.expression?.toInlinedProviderValue()
        else -> null
      }
    }

    private fun IrExpression.toInlinedProviderValue(): ProviderValue<Value>? {
      return when (this) {
        is IrConst ->
          ProviderValue.Constant(toInlinedProviderValue(), type.rawTypeOrNull()?.classId)
        is IrClassReference -> classType.rawTypeOrNull()?.reference(::ClassLiteralValue)
        is IrGetObjectValue -> symbol.owner.reference(::ObjectValue)
        is IrGetEnumValue ->
          symbol.owner.parentAsClass.reference { EnumValue(it, symbol.owner.name) }
        is IrGetField -> constPropertyInitializerValue()
        is IrCall -> constPropertyInitializerValue()
        else -> null
      }
    }

    private inline fun IrClass.reference(value: (ClassId) -> Value): ProviderValue<Value>? {
      val id = classId ?: return null
      return ProviderValue.Reference(value(id), id, isEffectivelyPublic())
    }

    private fun IrGetField.constPropertyInitializerValue(): ProviderValue<Value>? {
      val property = symbol.owner.correspondingPropertySymbol?.owner?.takeIf { it.isConst }
      return property?.backingField?.initializer?.expression?.toInlinedProviderValue()
    }

    private fun IrCall.constPropertyInitializerValue(): ProviderValue<Value>? {
      val property = symbol.owner.correspondingPropertySymbol?.owner?.takeIf { it.isConst }
      return property?.backingField?.initializer?.expression?.toInlinedProviderValue()
    }

    private fun IrConst.toInlinedProviderValue(): Value {
      return when (kind) {
        IrConstKind.Byte -> ByteValue(value as Byte)
        IrConstKind.Short -> ShortValue(value as Short)
        IrConstKind.Int -> IntValue(value as Int)
        IrConstKind.Long -> LongValue(value as Long)
        IrConstKind.Float -> FloatValue(value as Float)
        IrConstKind.Double -> DoubleValue(value as Double)
        IrConstKind.Boolean -> BooleanValue(value as Boolean)
        IrConstKind.String -> StringValue(value as String)
        IrConstKind.Char -> CharValue(value as Char)
        IrConstKind.Null -> NullValue
      }
    }

    /** Restores the selected metadata value, including zero, false, and empty strings. */
    private fun InlinedValueProto.toValue(): Value? {
      byte_value?.let {
        return ByteValue(it.toByte())
      }
      short_value?.let {
        return ShortValue(it.toShort())
      }
      int_value?.let(::IntValue)?.let {
        return it
      }
      long_value?.let(::LongValue)?.let {
        return it
      }
      float_value?.let(::FloatValue)?.let {
        return it
      }
      double_value?.let(::DoubleValue)?.let {
        return it
      }
      bool_value?.let(::BooleanValue)?.let {
        return it
      }
      string_value?.let(::StringValue)?.let {
        return it
      }
      char_value?.let {
        return CharValue(it.toChar())
      }
      if (is_null == true) {
        return NullValue
      }
      object_class_id?.let {
        return ObjectValue(ClassId.fromString(it))
      }
      enum_value?.let {
        return EnumValue(ClassId.fromString(it.enum_class_id), Name.identifier(it.entry_name))
      }
      class_literal_class_id?.let {
        return ClassLiteralValue(ClassId.fromString(it))
      }
      return null
    }
  }
}
