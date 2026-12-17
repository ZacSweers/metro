// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import com.intellij.openapi.util.TextRange
import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.appendLineWithUnderlinedContent
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.diagnostics.DiagnosticSpan
import dev.zacsweers.metro.compiler.diagnostics.Note
import dev.zacsweers.metro.compiler.diagnostics.Style
import dev.zacsweers.metro.compiler.diagnostics.Text
import dev.zacsweers.metro.compiler.diagnostics.buildText
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.graph.LocationDiagnostic
import dev.zacsweers.metro.compiler.graph.toText
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.reportCompilerBug
import java.io.File
import org.jetbrains.kotlin.KtPsiSourceElement
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageLocationWithRange
import org.jetbrains.kotlin.diagnostics.PositioningStrategies
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationParent
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrOverridableDeclaration
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.isUnit
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.dumpKotlinLike
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.isPropertyField
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.parentClassOrNull
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.util.sourceElement
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.psi.KtDeclaration

internal data class DiagnosticMetadata(val fullPath: String, val metadata: List<String>)

internal data class UnknownLocationContext(val description: Text, val notes: List<Note>)

internal fun IrDeclaration.humanReadableDiagnosticMetadata(): DiagnosticMetadata {
  val fullPath =
    when (val declaration = this) {
      is IrDeclarationParent -> {
        kotlinFqName.asString()
      }
      is IrDeclarationWithName -> {
        fqNameWhenAvailable?.asString() ?: reportCompilerBug("No fqName for property")
      }
      else -> {
        reportCompilerBug("Unsupported declaration type: ${declaration.dumpKotlinLike()}")
      }
    }
  val metadata = mutableListOf<String>()

  // MetroContribution has one required argument. Reading it by position also works when rendering
  // a binding outside the IR generation context.
  fun IrClass.contributionScope(): Name {
    val marker = getAnnotation(MetroIds.FqNames.MetroContribution)!!
    val scope = marker.arguments.single() as IrClassReference
    return scope.classType.rawType().classIdOrFail.shortClassName
  }

  fun addCallableMetadata(declaration: IrDeclaration, originalContainer: IrClass) {
    val callableMetadata = declaration.getAnnotation(MetroIds.FqNames.CallableMetadataClass)!!
    val propertyName = callableMetadata.constArgumentOfTypeAt<String>(1)!!
    val callableName = propertyName.ifBlank { callableMetadata.constArgumentOfTypeAt<String>(0)!! }
    val functionSuffix = if (propertyName.isBlank()) "(...)" else ""
    metadata +=
      "This is Metro-generated code for '${originalContainer.kotlinFqName}.${callableName}$functionSuffix' (where the problem is)."
  }

  // Add more metadata to the error if it's generated metro code
  parentClassOrNull?.let { parentClass ->
    val parent = parentClass.parent

    if (parent !is IrClass) {
      val expectsGeneratedParent =
        hasAnnotation(MetroIds.ClassIds.CallableMetadata) ||
          parentClass.hasAnnotation(MetroIds.ClassIds.metroContribution) ||
          parentClass.hasAnnotation(MetroIds.ClassIds.CallableMetadata)
      if (expectsGeneratedParent) {
        metadata +=
          "Parent declaration of '${parent.kotlinFqName}' is not readable. " +
            "This may be a sign that it is used but not in the compile classpath." +
            "\n\nKotlin-like dump:\n${dumpKotlinLike()}"
      }
      return@let
    }

    if (hasAnnotation(MetroIds.ClassIds.CallableMetadata)) {
      // It's a Binds callable. ParentClass is a BindsMirror
      // Get the original binding container, which may be a generated metro contribution
      val originalContainer = parent
      if (originalContainer.hasAnnotation(MetroIds.ClassIds.metroContribution)) {
        // If it's a `@MetroContribution`, get the original contributing class
        val origin = originalContainer.parentAsClass
        metadata +=
          "This is Metro-generated code that contributes '${origin.kotlinFqName}' (where the problem is) to ${originalContainer.contributionScope()}."
      } else {
        // If it's not a `@MetroContribution`, just mention it's binding code from the original
        // binding container
        addCallableMetadata(this, originalContainer)
      }
    } else if (parentClass.hasAnnotation(MetroIds.ClassIds.metroContribution)) {
      // If this is just a generic contribution (i.e. `@ContributesTo`)
      val origin = parent
      metadata +=
        "This is Metro-generated code that contributes '${origin.kotlinFqName}' (where the problem is) to ${parentClass.contributionScope()}."
    } else if (parentClass.hasAnnotation(MetroIds.ClassIds.CallableMetadata)) {
      // It's a provider factory. ParentClass is a provider mirror
      addCallableMetadata(parentClass, parent)
    }
  }

  return DiagnosticMetadata(fullPath, metadata)
}

/**
 * Renders useful structured context for a declaration whose source location is unavailable.
 * Source-less value parameters retain their position in a compact containing-callable shape while
 * unrelated parameters collapse to `…`.
 */
internal fun IrDeclarationWithName.toUnknownLocationContext(
  typeKey: IrTypeKey? = null,
  subject: String? = null,
): UnknownLocationContext {
  val containingFunction = (this as? IrValueParameter)?.parent as? IrFunction
  val metadataDeclaration = containingFunction ?: this
  val diagnosticMetadata =
    if (metadataDeclaration.parentClassOrNull?.parent is IrClass) {
      metadataDeclaration.humanReadableDiagnosticMetadata()
    } else {
      val fullPath =
        if (metadataDeclaration is IrDeclarationParent) {
          metadataDeclaration.kotlinFqName.asString()
        } else {
          metadataDeclaration.fqNameWhenAvailable?.asString() ?: metadataDeclaration.name.asString()
        }
      DiagnosticMetadata(fullPath, emptyList())
    }
  val (fullPath, metadata) = diagnosticMetadata
  val declarationText =
    if (this is IrValueParameter && containingFunction != null) {
      val parameters = containingFunction.nonDispatchParameters
      val parameterIndex = parameters.indexOf(this)
      if (parameterIndex >= 0) {
        buildText {
          append(fullPath, Style.EMPHASIS)
          append("(")
          if (parameterIndex > 0) append("…, ")
          append(typeKey?.toText() ?: IrTypeKey(type).toText())
          if (parameterIndex < parameters.lastIndex) append(", …")
          append(")")
        }
      } else {
        buildText { append(fullPath, Style.EMPHASIS) }
      }
    } else {
      buildText { append(fullPath, Style.EMPHASIS) }
    }

  return UnknownLocationContext(
    description =
      buildText {
        if (subject != null) append("$subject ")
        append("declared at ")
        append(declarationText)
      },
    notes = metadata.map { Note.note(it) },
  )
}

context(builder: StringBuilder)
internal fun IrClass.renderForDiagnostic(
  short: Boolean,
  annotations: MetroAnnotations<IrAnnotation>,
  underlineTypeKey: Boolean,
) {
  with(builder) {
    renderAnnotations(annotations, short, isClass = false)
    append(kind.codeRepresentation)
    append(' ')
    if (underlineTypeKey) {
      appendLineWithUnderlinedContent(name.asString())
    } else {
      append(name.asString())
    }
  }
}

internal enum class Format {
  DECLARATION,
  CALL;

  val isDeclaration: Boolean
    get() = this == DECLARATION

  val isCall: Boolean
    get() = this == CALL
}

internal fun StringBuilder.renderForDiagnostic(
  declaration: IrDeclarationParent,
  short: Boolean,
  typeKey: IrTypeKey,
  annotations: MetroAnnotations<IrAnnotation>?,
  parameters: Parameters,
  isProperty: Boolean?,
  underlineTypeKey: Boolean,
  format: Format = Format.DECLARATION,
) {
  return renderForDiagnosticImpl(
    declaration = declaration,
    short = short,
    typeKey = typeKey,
    annotations = annotations,
    parameters = parameters,
    isProperty = isProperty,
    underlineTypeKey = underlineTypeKey,
    format = format,
  )
}

private fun StringBuilder.renderForDiagnosticImpl(
  declaration: IrDeclarationParent,
  short: Boolean,
  typeKey: IrTypeKey? = null,
  annotations: MetroAnnotations<IrAnnotation>? = null,
  parameters: Parameters = Parameters.empty(),
  isProperty: Boolean? = null,
  underlineTypeKey: Boolean = false,
  format: Format = Format.DECLARATION,
) {
  val property: IrProperty?
  val name: Name
  val type: IrType
  when (declaration) {
    is IrField -> {
      property =
        if (declaration.isPropertyField) {
          declaration.correspondingPropertySymbol?.owner
        } else {
          null
        }
      name = declaration.name
      type = declaration.type
    }
    is IrFunction -> {
      property = declaration.propertyIfAccessorCompat.expectAsOrNull<IrProperty>()
      name = (property ?: declaration).name
      type = declaration.returnType
    }
    else -> {
      reportCompilerBug("Unsupported declaration type: ${declaration.dumpKotlinLike()}")
    }
  }

  val isProperty = isProperty == true || property != null

  if (format.isDeclaration) {
    val lengthBeforeAnnotations = length
    annotations?.let { renderAnnotations(it, short, isClass = false) }

    // Context parameters go on their own line between the annotations and `fun` or `val`.
    if (parameters.contextParameters.isNotEmpty()) {
      val renderedAnnotations = length > lengthBeforeAnnotations
      if (renderedAnnotations) {
        // Annotations end with a space or a newline. Swap a trailing space for a newline.
        if (last() == ' ') {
          setLength(length - 1)
        }
        if (last() != '\n') {
          appendLine()
        }
      }
      parameters.contextParameters.joinTo(this, ", ", prefix = "context(", postfix = ")\n") {
        it.name.asString() +
          ": " +
          it.typeKey.renderForDiagnostic(
            short = short,
            includeQualifier = true,
            useOriginalQualifier = true,
          )
      }
    }

    if (isProperty) {
      if (property != null) {
        if (property.isVar) {
          if (property.isLateinit) {
            append("lateinit ")
          }
          append("var ")
        } else {
          append("val ")
        }
      } else {
        append("val ")
      }
    } else {
      append("fun ")
    }
  }

  val dispatchReceiverName =
    declaration.parentClassOrNull?.sourceGraphIfMetroGraph?.name?.asString()
  var hasReceiver = false

  if (format.isCall) {
    dispatchReceiverName?.let {
      append(it)
      hasReceiver = true
    }
  }

  parameters.extensionReceiverParameter?.let {
    if (format.isCall) {
      // Put the receiver in parens for context
      append('(')
    }
    it.typeKey.qualifier?.let { qualifier ->
      append(qualifier.render(short = short, "receiver"))
      append(' ')
    }
    append(
      it.typeKey.renderForDiagnostic(
        short = short,
        includeQualifier = true,
        useOriginalQualifier = true,
      ),
    )
    if (format.isCall) {
      // Put the receiver in parens for context
      append(')')
    }
    hasReceiver = true
  }

  if (hasReceiver) {
    append('.')
  }

  append(name.asString())

  val paramsToDisplay =
    if (format.isCall) {
      // Likely member inject() call
      parameters.regularParameters.filterNot { it.isAssisted }
    } else {
      parameters.regularParameters
    }
  if (paramsToDisplay.isNotEmpty()) {
    paramsToDisplay.joinTo(this, ", ", prefix = "(", postfix = ")") {
      it.name.asString() +
        ": " +
        it.typeKey.renderForDiagnostic(
          short = short,
          includeQualifier = true,
          useOriginalQualifier = true,
        )
    }
  } else if (!isProperty) {
    append("()")
  }

  if (typeKey != null && !(declaration is IrFunction && type.isUnit())) {
    append(": ")
    val returnTypeString =
      typeKey.renderForDiagnostic(
        short = short,
        includeQualifier = false,
        useOriginalQualifier = true,
      )
    if (underlineTypeKey) {
      appendLineWithUnderlinedContent(returnTypeString)
    } else {
      append(returnTypeString)
    }
  }
}

/**
 * Renders an [IrOverridableDeclaration] (function or property) for diagnostics. This is a
 * convenience overload that works directly with IR declarations without requiring binding-level
 * types like [IrTypeKey] or [Parameters], rendering the return type from the IR type directly.
 */
internal fun StringBuilder.renderForDiagnostic(
  declaration: IrOverridableDeclaration<*>,
  short: Boolean = false,
  annotations: MetroAnnotations<IrAnnotation>? = null,
) {
  val function =
    when (declaration) {
      is IrSimpleFunction -> declaration
      is IrProperty -> declaration.getter ?: return
    }
  val isProperty = declaration is IrProperty || function.correspondingPropertySymbol != null
  // Render annotations, val/fun keyword, and name using existing infra
  renderForDiagnosticImpl(
    declaration = function,
    short = short,
    annotations = annotations,
    isProperty = isProperty,
  )
  // Render return type from IR type since we don't have an IrTypeKey
  val returnType = function.returnType
  if (!returnType.isUnit()) {
    append(": ")
    append(returnType.render(short = short))
  }
}

/**
 * Creates a [LocationDiagnostic] for an [IrOverridableDeclaration]. Uses [renderSourceLocation] for
 * the location (respecting [MetroOptions.SystemProperties.SHORTEN_LOCATIONS]) and
 * [renderForDiagnostic] for the description.
 */
internal fun IrOverridableDeclaration<*>.renderLocationDiagnostic(
  shortLocation: Boolean = MetroOptions.SystemProperties.SHORTEN_LOCATIONS,
  annotations: MetroAnnotations<IrAnnotation>? = null,
  short: Boolean = false,
): LocationDiagnostic {
  val sourceDeclaration = sourceDeclarationForDiagnostic()

  val location = sourceDeclaration.renderSourceLocation(short = shortLocation)
  val unknownLocationContext =
    if (location == null) sourceDeclaration.toUnknownLocationContext() else null

  val description = buildString {
    renderForDiagnostic(
      declaration = this@renderLocationDiagnostic,
      short = short,
      annotations = annotations,
    )
  }

  return LocationDiagnostic(
    location = location ?: LocationDiagnostic.NO_SOURCE_LOCATION,
    description = description,
    span = sourceDeclaration.toDiagnosticSpan(shortDisplayPath = shortLocation),
    locationContext = unknownLocationContext?.description,
    notes = unknownLocationContext?.notes.orEmpty(),
  )
}

/**
 * Resolves this declaration's source location into a [DiagnosticSpan] for source-frame rendering,
 * or null when no source is available (cross-module declarations, synthetics).
 */
internal fun IrDeclaration.toDiagnosticSpan(
  shortDisplayPath: Boolean = MetroOptions.SystemProperties.SHORTEN_LOCATIONS,
): DiagnosticSpan? {
  val location = locationOrNull() ?: return null
  if (location.line < 1 || location.column < 1) return null
  return DiagnosticSpan(
    filePath = location.path,
    line = location.line,
    column = location.column,
    endLine = (location as? CompilerMessageLocationWithRange)?.lineEnd ?: location.line,
    endColumn = (location as? CompilerMessageLocationWithRange)?.columnEnd ?: location.column,
    displayPath =
      if (shortDisplayPath) location.path.substringAfterLast(File.separatorChar) else location.path,
  )
}

internal fun IrDeclaration.toTypeDiagnosticSpan(
  shortDisplayPath: Boolean = MetroOptions.SystemProperties.SHORTEN_LOCATIONS,
): DiagnosticSpan? {
  val fallback = toDiagnosticSpan(shortDisplayPath)
  val sourceElement = sourceElement() as? KtPsiSourceElement ?: return fallback
  val sourceDeclaration = sourceElement.psi as? KtDeclaration ?: return fallback
  val textRange =
    PositioningStrategies.DECLARATION_RETURN_TYPE.mark(sourceDeclaration).firstOrNull()
      ?: return fallback
  return toDiagnosticSpan(textRange, shortDisplayPath) ?: fallback
}

internal fun IrDeclaration.toNameDiagnosticSpan(
  shortDisplayPath: Boolean = MetroOptions.SystemProperties.SHORTEN_LOCATIONS,
): DiagnosticSpan? {
  val fallback = toDiagnosticSpan(shortDisplayPath)
  val sourceElement = sourceElement() as? KtPsiSourceElement ?: return fallback
  val sourceDeclaration = sourceElement.psi as? KtDeclaration ?: return fallback
  val textRange =
    PositioningStrategies.DECLARATION_NAME.mark(sourceDeclaration).firstOrNull() ?: return fallback
  return toDiagnosticSpan(textRange, shortDisplayPath) ?: fallback
}

private fun IrDeclaration.toDiagnosticSpan(
  textRange: TextRange,
  shortDisplayPath: Boolean,
): DiagnosticSpan? {
  val file = fileOrNull ?: return null
  val sourceRangeInfo =
    file.fileEntry.getSourceRangeInfo(
      beginOffset = textRange.startOffset,
      endOffset = textRange.endOffset,
    )
  val path = sourceRangeInfo.filePath
  return DiagnosticSpan(
    filePath = path,
    line = sourceRangeInfo.startLineNumber + 1,
    column = sourceRangeInfo.startColumnNumber + 1,
    endLine = sourceRangeInfo.endLineNumber + 1,
    endColumn = sourceRangeInfo.endColumnNumber + 1,
    displayPath = if (shortDisplayPath) path.substringAfterLast(File.separatorChar) else path,
  )
}

private fun IrOverridableDeclaration<*>.sourceDeclarationForDiagnostic(): IrDeclarationWithName {
  val parentClass = parentAsClass
  if (!parentClass.hasAnnotation(MetroIds.FqNames.MetroContribution)) {
    return this
  }

  val sourceClass = parentClass.parent as? IrClass ?: return this
  return when (this) {
    is IrProperty -> sourceClass.properties.firstOrNull { it.name == name }
    is IrSimpleFunction -> {
      val property = propertyIfAccessorCompat.expectAsOrNull<IrProperty>()
      if (property != null) {
        sourceClass.properties.firstOrNull { it.name == property.name }
      } else {
        sourceClass.functions.firstOrNull {
          it.name == name && it.regularParameters.size == regularParameters.size
        }
      }
    }
  } ?: this
}

private fun StringBuilder.renderAnnotations(
  annotations: MetroAnnotations<IrAnnotation>,
  short: Boolean,
  isClass: Boolean,
) {
  val annotationStrings =
    with(annotations) {
      buildList {
        qualifier?.let { add(it.render(short = short)) }
        if (isBinds) add("@Binds")
        if (isProvides) add("@Provides")
        if (isIntoSet) add("@IntoSet")
        if (isElementsIntoSet) add("@ElementsIntoSet")
        if (isMultibinds) add("@Multibinds")
        if (isBindsOptionalOf) add("@BindsOptionalOf")
        scope?.let { add(it.render(short = short)) }
        if (isIntoMap) add("@IntoMap")
        mapKey?.let { add(it.render(short = short)) }
        if (isClass) {
          if (isInject) add("@Inject")
        }
      }
    }
  when (annotationStrings.size) {
    0 -> {
      // do nothing
    }
    1,
    2 -> {
      annotationStrings.joinTo(this, " ")
      append(' ')
    }
    else -> {
      annotationStrings.joinTo(this, "\n")
      appendLine()
    }
  }
}
