// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.appendIterableWith
import dev.zacsweers.metro.compiler.graph.identity.AnnotationIdentity
import dev.zacsweers.metro.compiler.graph.identity.ConstantKind
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstKind
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.expressions.IrVararg
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.platform.jvm.isJvm

/**
 * An annotation key with platform-specific class-literal identity and source IR for diagnostics.
 */
internal class IrAnnotation
private constructor(val ir: IrConstructorCall, context: IrMetroContext) : Comparable<IrAnnotation> {
  val identity: AnnotationIdentity by irLazy { ir.annotationIdentity(context.platform.isJvm()) }
  private val cachedHashKey by irLazy { identity.hashCode() }
  private val cachedToString by irLazy { render(short = true) }

  override fun equals(other: Any?): Boolean {
    if (this === other) {
      return true
    }
    if (other !is IrAnnotation) {
      return false
    }

    return cachedHashKey == other.cachedHashKey && identity == other.identity
  }

  override fun hashCode(): Int = cachedHashKey

  override fun toString() = cachedToString

  override fun compareTo(other: IrAnnotation): Int {
    if (this == other) return 0
    return identity.encoded.compareTo(other.identity.encoded)
  }

  /**
   * Renders every argument slot. An argument that the use site leaves at its default renders as
   * `<null>`.
   *
   * [toString], report files and graph metadata print this text, so its output must stay stable.
   * Use [renderForDiagnostic] for an annotation in an error report.
   */
  fun render(
    short: Boolean = true,
    useSiteTarget: String? = null,
    useRelativeClassNames: Boolean = false,
  ): String = ir.renderAnnotation(short, useSiteTarget, useRelativeClassNames)

  /**
   * Renders this annotation the way its use site wrote it. Arguments left at their defaults are
   * left out, so bare `@ClassKey` renders as `@ClassKey`.
   */
  fun renderForDiagnostic(
    short: Boolean,
    useSiteTarget: String? = null,
    useRelativeClassNames: Boolean = false,
  ): String =
    ir.renderAnnotation(short, useSiteTarget, useRelativeClassNames, omitDefaultedArguments = true)

  companion object {
    /** Array class literals retain component types and dimensions on the JVM. */
    context(context: IrMetroContext)
    operator fun invoke(ir: IrConstructorCall): IrAnnotation {
      return IrAnnotation(ir, context)
    }
  }
}

context(context: IrMetroContext)
internal fun IrConstructorCall.asIrAnnotation() = IrAnnotation(this)

/** Binds the compiler context for annotation factory references. */
internal fun IrMetroContext.createIrAnnotation(ir: IrConstructorCall): IrAnnotation =
  with(this) { IrAnnotation(ir) }

/**
 * Renders annotations without constructing their platform-specific identity.
 *
 * IR has no expression for an argument that the use site leaves at its default. That argument
 * renders as `<null>`. Set [omitDefaultedArguments] to leave it out. See [renderWrittenArguments].
 */
internal fun IrConstructorCall.renderAnnotation(
  short: Boolean = true,
  useSiteTarget: String? = null,
  useRelativeClassNames: Boolean = false,
  omitDefaultedArguments: Boolean = false,
): String = buildString {
  append('@')
  useSiteTarget?.let {
    append(it)
    append(":")
  }
  renderAsAnnotation(this@renderAnnotation, short, useRelativeClassNames, omitDefaultedArguments)
}

private fun StringBuilder.renderAsAnnotation(
  irAnnotation: IrConstructorCall,
  short: Boolean,
  useRelativeClassNames: Boolean,
  omitDefaultedArguments: Boolean,
) {
  val constructor = irAnnotation.symbol.takeIf { it.isBound }?.owner
  val annotationClassName =
    constructor?.parentAsClass?.let {
      when {
        !short -> it.kotlinFqName.asString()
        useRelativeClassNames -> it.classId?.relativeClassName?.asString() ?: it.name.asString()
        else -> it.name.asString()
      }
    } ?: "<unbound>"
  append(annotationClassName)

  if (irAnnotation.typeArguments.isNotEmpty()) {
    appendIterableWith(
      0 until irAnnotation.typeArguments.size,
      separator = ", ",
      prefix = "<",
      postfix = ">",
    ) { index ->
      val typeArg = irAnnotation.typeArguments[index]
      if (typeArg == null) {
        append("null")
      } else {
        typeArg.renderTo(this, short = short, useRelativeClassNames = useRelativeClassNames)
      }
    }
  }

  if (irAnnotation.arguments.isEmpty()) return

  // An unbound constructor has no parameter names, so it keeps every argument slot.
  val boundParameters = constructor?.parameters
  if (omitDefaultedArguments && boundParameters != null) {
    renderWrittenArguments(irAnnotation, boundParameters, short, useRelativeClassNames)
    return
  }

  // Unsigned constants hold signed bits, so their parameter says how to print them.
  val parameters = boundParameters.orEmpty()

  appendIterableWith(
    0 until irAnnotation.arguments.size,
    separator = ", ",
    prefix = "(",
    postfix = ")",
  ) { index ->
    val unsignedKind = parameters.getOrNull(index)?.type?.unsignedKindOrNull()
    renderAsAnnotationArgument(
      irAnnotation.arguments[index],
      short,
      useRelativeClassNames,
      omitDefaultedArguments,
      unsignedKind,
    )
  }
}

/**
 * Renders the arguments that the use site wrote. It leaves out the ones left at their defaults,
 * which IR stores as null.
 *
 * An argument after a defaulted one renders with its parameter name, because source needs the name
 * there too. `@Key(id = 1)` stays `@Key(id = 1)` when an earlier parameter is defaulted. The
 * parentheses are left out when every argument is defaulted, so bare `@ClassKey` renders as
 * `@ClassKey`.
 *
 * [parameters] are the annotation constructor's parameters. They line up with
 * [IrConstructorCall.arguments] by index.
 */
private fun StringBuilder.renderWrittenArguments(
  irAnnotation: IrConstructorCall,
  parameters: List<IrValueParameter>,
  short: Boolean,
  useRelativeClassNames: Boolean,
) {
  val arguments = irAnnotation.arguments
  val writtenIndices = arguments.indices.filter { arguments[it] != null }
  if (writtenIndices.isEmpty()) {
    return
  }

  appendIterableWith(
    writtenIndices.withIndex(),
    separator = ", ",
    prefix = "(",
    postfix = ")",
  ) { written ->
    val argumentIndex = written.value
    val parameter = parameters[argumentIndex]

    // The index runs ahead of the rendered position once a defaulted argument is left out.
    val followsDefaultedArgument = argumentIndex != written.index
    if (followsDefaultedArgument) {
      append(parameter.name.asString())
      append(" = ")
    }

    renderAsAnnotationArgument(
      arguments[argumentIndex],
      short,
      useRelativeClassNames,
      omitDefaultedArguments = true,
      // The kind comes from the argument's own parameter, wherever the argument renders.
      unsignedKind = parameter.type.unsignedKindOrNull(),
    )
  }
}

/**
 * [omitDefaultedArguments] carries over to nested annotations and vararg elements. [unsignedKind]
 * is the kind the argument's parameter declares, if it's unsigned.
 */
private fun StringBuilder.renderAsAnnotationArgument(
  irElement: IrElement?,
  short: Boolean,
  useRelativeClassNames: Boolean,
  omitDefaultedArguments: Boolean,
  unsignedKind: ConstantKind?,
) {
  when (irElement) {
    null -> append("<null>")
    is IrConstructorCall ->
      renderAsAnnotation(irElement, short, useRelativeClassNames, omitDefaultedArguments)
    is IrConst -> renderIrConstAsAnnotationArgument(irElement, unsignedKind)
    is IrVararg -> {
      appendIterableWith(irElement.elements, prefix = "[", postfix = "]", separator = ", ") {
        renderAsAnnotationArgument(
          it,
          short,
          useRelativeClassNames,
          omitDefaultedArguments,
          unsignedKind,
        )
      }
    }
    is IrClassReference -> {
      irElement.classType.renderTo(
        this,
        short = short,
        useRelativeClassNames = useRelativeClassNames,
      )
      append("::class")
    }
    is IrGetEnumValue -> {
      val parent = irElement.symbol.owner.parentAsClass.classIdOrFail
      val enumClassName =
        when {
          !short -> parent.asSingleFqName().asString()
          useRelativeClassNames -> parent.relativeClassName.asString()
          else -> parent.shortClassName.asString()
        }
      append(enumClassName)
      append('.')
      append(irElement.symbol.owner.name.asString())
    }
    else ->
      reportCompilerBug(
        "Unrecognized annotation argument type: $irElement (type ${irElement::class.java})",
      )
  }
}

private fun StringBuilder.renderIrConstAsAnnotationArgument(
  const: IrConst,
  unsignedKind: ConstantKind?,
) {
  val quotes =
    when (const.kind) {
      IrConstKind.String -> "\""
      IrConstKind.Char -> "'"
      else -> ""
    }
  val unsignedText = unsignedKind?.valueText(const.value)

  append(quotes)
  append(unsignedText ?: const.value.toString())
  append(quotes)
}
