// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.ClassIds
import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.computeMetroDefault
import dev.zacsweers.metro.compiler.exitProcessing
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.filterToSet
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.generators.firInjectedConstructor
import dev.zacsweers.metro.compiler.fir.injectedFunctionSource
import dev.zacsweers.metro.compiler.fir.isExtensionGenerated
import dev.zacsweers.metro.compiler.graph.SuspendDiagnosticMessages
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.ifNotEmpty
import dev.zacsweers.metro.compiler.ir.graph.IrBinding
import dev.zacsweers.metro.compiler.ir.graph.expressions.BindingExpressionGenerator.AccessType
import dev.zacsweers.metro.compiler.ir.graph.generatedGraphExtensionData
import dev.zacsweers.metro.compiler.ir.parameters.Parameter
import dev.zacsweers.metro.compiler.ir.parameters.Parameters
import dev.zacsweers.metro.compiler.ir.parameters.parameters
import dev.zacsweers.metro.compiler.ir.parameters.toFactoryProviderKey
import dev.zacsweers.metro.compiler.ir.parameters.wrapInLazy
import dev.zacsweers.metro.compiler.ir.parameters.wrapInProvider
import dev.zacsweers.metro.compiler.isGraphImpl
import dev.zacsweers.metro.compiler.letIf
import dev.zacsweers.metro.compiler.mapToSet
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.singleOrError
import dev.zacsweers.metro.compiler.symbols.Symbols
import dev.zacsweers.metro.compiler.toSafeIdentifier
import java.io.File
import kotlin.io.path.name
import org.jetbrains.kotlin.DeprecatedForRemovalCompilerApi
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.backend.common.ir.createExtensionReceiver
import org.jetbrains.kotlin.backend.common.lower.DeclarationIrBuilder
import org.jetbrains.kotlin.backend.jvm.ir.isEffectivelyInlineOnly
import org.jetbrains.kotlin.backend.jvm.ir.isWithFlexibleNullability
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageLocationWithRange
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.config.LanguageFeature
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.DescriptorVisibility
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.isObject
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.lazy.AbstractFir2IrLazyDeclaration
import org.jetbrains.kotlin.ir.IrBuiltIns
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import org.jetbrains.kotlin.ir.builders.IrBlockBodyBuilder
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.IrGeneratorContext
import org.jetbrains.kotlin.ir.builders.IrStatementsBuilder
import org.jetbrains.kotlin.ir.builders.declarations.addConstructor
import org.jetbrains.kotlin.ir.builders.declarations.addField
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.declarations.buildFun
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irCallWithSubstitutedType
import org.jetbrains.kotlin.ir.builders.irDelegatingConstructorCall
import org.jetbrains.kotlin.ir.builders.irExprBody
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetField
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.builders.irIfNull
import org.jetbrains.kotlin.ir.builders.irInt
import org.jetbrains.kotlin.ir.builders.irNull
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.builders.irVararg
import org.jetbrains.kotlin.ir.builders.parent
import org.jetbrains.kotlin.ir.declarations.DelicateIrParameterIndexSetter
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrDeclarationParent
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithVisibility
import org.jetbrains.kotlin.ir.declarations.IrExternalPackageFragment
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrOverridableDeclaration
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrTypeParameter
import org.jetbrains.kotlin.ir.declarations.IrTypeParametersContainer
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrBody
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstKind
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionExpression
import org.jetbrains.kotlin.ir.expressions.IrGetObjectValue
import org.jetbrains.kotlin.ir.expressions.IrMemberAccessExpression
import org.jetbrains.kotlin.ir.expressions.IrStatementOrigin
import org.jetbrains.kotlin.ir.expressions.IrTypeOperator
import org.jetbrains.kotlin.ir.expressions.IrVararg
import org.jetbrains.kotlin.ir.expressions.impl.IrClassReferenceImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstructorCallImplWithShape
import org.jetbrains.kotlin.ir.expressions.impl.IrFunctionExpressionImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetEnumValueImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrInstanceInitializerCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrTypeOperatorCallImpl
import org.jetbrains.kotlin.ir.irAttribute
import org.jetbrains.kotlin.ir.overrides.isEffectivelyPrivate
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.symbols.IrFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrPropertySymbol
import org.jetbrains.kotlin.ir.symbols.IrScriptSymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.types.IrDynamicType
import org.jetbrains.kotlin.ir.types.IrErrorType
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrStarProjection
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.IrTypeArgument
import org.jetbrains.kotlin.ir.types.IrTypeProjection
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.classifierOrNull
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.impl.buildSimpleType
import org.jetbrains.kotlin.ir.types.impl.makeTypeProjection
import org.jetbrains.kotlin.ir.types.isAny
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.makeNotNull
import org.jetbrains.kotlin.ir.types.mergeNullability
import org.jetbrains.kotlin.ir.types.removeAnnotations
import org.jetbrains.kotlin.ir.types.starProjectedType
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.types.typeWithArguments
import org.jetbrains.kotlin.ir.types.typeWithParameters
import org.jetbrains.kotlin.ir.util.NaiveSourceBasedFileEntryImpl
import org.jetbrains.kotlin.ir.util.SYNTHETIC_OFFSET
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.allParameters
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.companionObject
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.dumpKotlinLike
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.getPackageFragment
import org.jetbrains.kotlin.ir.util.getSimpleFunction
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.hasEqualFqName
import org.jetbrains.kotlin.ir.util.hasShape
import org.jetbrains.kotlin.ir.util.isFromJava
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.isPropertyAccessor
import org.jetbrains.kotlin.ir.util.isStatic
import org.jetbrains.kotlin.ir.util.isTopLevelDeclaration
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.packageFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.util.remapTypes
import org.jetbrains.kotlin.ir.util.simpleFunctions
import org.jetbrains.kotlin.ir.util.superClass
import org.jetbrains.kotlin.load.java.JavaDescriptorVisibilities
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames
import org.jetbrains.kotlin.name.StandardClassIds
import org.jetbrains.kotlin.platform.TargetPlatform
import org.jetbrains.kotlin.platform.isJs
import org.jetbrains.kotlin.platform.isWasm
import org.jetbrains.kotlin.platform.jvm.isJvm
import org.jetbrains.kotlin.platform.konan.isNative

/**
 * Creates an unsynchronized lazy for IR state. IR state belongs to the thread that runs the
 * pipeline, so it doesn't need locking.
 */
internal fun <T> irLazy(initializer: () -> T): Lazy<T> =
  lazy(LazyThreadSafetyMode.NONE, initializer)

/** Finds the line and column of [this] within its file. */
internal fun IrDeclaration.location(): CompilerMessageSourceLocation {
  return locationOrNull() ?: reportCompilerBug("No location found for ${dumpKotlinLike()}!")
}

/**
 * Gives synthetic files a line table to prevent empty SMAP ranges (`1#1,0:1`) during inlining in
 * Kotlin < 2.4.20. These ranges crash R8 9.5 when it generates a mapping file.
 *
 * - Kotlin issue: https://youtrack.jetbrains.com/issue/KT-91212
 * - R8 fix: https://r8-review.googlesource.com/c/r8/+/138963
 */
// TODO this can be removed after moving to 2.4.20 as a minimum
internal fun IrFile.ensureSyntheticFileHasLineTable() {
  val entry = fileEntry as? NaiveSourceBasedFileEntryImpl ?: return
  if (!entry.lineStartOffsetsAreEmpty) {
    return
  }
  fileEntry =
    NaiveSourceBasedFileEntryImpl(
      name = entry.name,
      lineStartOffsets = intArrayOf(0),
      maxOffset = 0,
      firstRelevantLineIndex = 0,
    )
}

/** Finds the line and column of [this] within its file or returns null if this has no location. */
internal fun IrDeclaration.locationOrNull(): CompilerMessageSourceLocation? {
  return fileOrNull?.let(::locationIn)
}

/** Finds the line and column of [this] within this [file]. */
internal fun IrElement?.locationIn(file: IrFile): CompilerMessageSourceLocation {
  val sourceRangeInfo =
    file.fileEntry.getSourceRangeInfo(
      beginOffset = this?.startOffset ?: SYNTHETIC_OFFSET,
      endOffset = this?.endOffset ?: SYNTHETIC_OFFSET,
    )
  return CompilerMessageLocationWithRange.create(
    path = sourceRangeInfo.filePath,
    lineStart = sourceRangeInfo.startLineNumber + 1,
    columnStart = sourceRangeInfo.startColumnNumber + 1,
    lineEnd = sourceRangeInfo.endLineNumber + 1,
    columnEnd = sourceRangeInfo.endColumnNumber + 1,
    lineContent = null,
  )!!
}

internal fun CompilerMessageSourceLocation.render(short: Boolean): String? {
  return buildString {
    // Just for use in testing
    val path = File(path).toPath()
    if (short) {
      append(path.name)
    } else {
      val fileUri = path.toUri()
      append(fileUri)
    }
    if (line > 0 && column > 0) {
      append(':')
      append(line)
      append(':')
      append(column)
    } else {
      // No line or column numbers makes this kind of useless so return null
      return null
    }
  }
}

/**
 * Renders the source location of this [IrDeclaration] as a string, or returns null if no location
 * is available. Respects [MetroOptions.SystemProperties.SHORTEN_LOCATIONS] by default.
 */
internal fun IrDeclaration.renderSourceLocation(
  short: Boolean = MetroOptions.SystemProperties.SHORTEN_LOCATIONS,
): String? = locationOrNull()?.render(short = short)

/** Returns the raw [IrClass] of this [IrType] or throws. */
internal fun IrType.rawType(): IrClass {
  return rawTypeOrNull()
    ?: run {
      val message =
        when {
          this is IrErrorType -> "Error type encountered: ${dumpKotlinLike()}"
          classifierOrNull is IrTypeParameterSymbol ->
            "Unexpected type parameter encountered: ${dumpKotlinLike()}"

          else -> "Unrecognized type! ${dumpKotlinLike()} (${classifierOrNull?.javaClass})"
        }
      reportCompilerBug(message)
    }
}

/** Returns the raw [IrClass] of this [IrType] or null. */
internal fun IrType.rawTypeOrNull(): IrClass? {
  return when (val classifier = classifierOrNull) {
    is IrClassSymbol -> classifier.owner
    is IrTypeParameterSymbol -> null
    else -> null
  }
}

context(context: IrAnnotationContext)
internal fun IrValueParameter.copyTo(owner: IrFunction, type: IrType? = null): IrValueParameter =
  with(context.compatContext) { copyToCompat(owner, type) }

/**
 * Replaces Kotlin's inline `deepCopyWithSymbols`. Kotlin's version inlines a call to the
 * `DeepCopySymbolRemapper` constructor, and that constructor's signature differs across compilers.
 */
context(context: IrAnnotationContext)
internal inline fun <reified T : IrElement> T.deepCopyWithSymbols(
  initialParent: IrDeclarationParent? = null,
  remapper: TypeRemapper? = null,
): T {
  return with(context.compatContext) {
    this@deepCopyWithSymbols.deepCopyWithSymbolsCompat(initialParent, remapper) as T
  }
}

context(context: IrAnnotationContext)
internal fun IrAnnotationContainer.annotationsCompat(): List<IrConstructorCall> {
  return with(context.compatContext) { this@annotationsCompat.annotationsCompat() }
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.getAnnotationArgument(name: Name): IrExpression? {
  return with(context.compatContext) {
    this@getAnnotationArgument.getAnnotationArgumentCompat(name)
  }
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.classReferenceArgument(
  name: Name,
  fallbackIndex: Int,
): IrClassReference? {
  val argument = getAnnotationArgument(name) ?: arguments.getOrNull(fallbackIndex)
  return argument as? IrClassReference
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.classReferenceArrayArgument(
  name: Name,
  fallbackIndex: Int,
): List<IrClassReference> {
  val argument = getAnnotationArgument(name) ?: arguments.getOrNull(fallbackIndex)
  val vararg = argument as? IrVararg ?: return emptyList()
  return vararg.elements.filterIsInstance<IrClassReference>()
}

internal fun IrAnnotationContainer.getAnnotation(name: FqName): IrConstructorCall? {
  // Widen the element type before iterating. Kotlin before 2.4 has no IrAnnotation class.
  val calls: List<IrConstructorCall> = annotations
  return calls.find { it.isAnnotationWithEqualFqName(name) }
}

private fun IrConstructorCall.isAnnotationWithEqualFqName(fqName: FqName): Boolean =
  if (symbol.isBound) {
    annotationClass.hasEqualFqName(fqName)
  } else {
    symbol.hasEqualFqName(fqName.child(SpecialNames.INIT))
  }

internal fun IrConstructorCall.getAnnotationStringValue() =
  (arguments[0] as? IrConst)?.value as String?

internal fun IrConstructorCall.getAnnotationStringValue(name: String): String {
  val parameter = symbol.owner.parameters.single { it.name.asString() == name }
  return (arguments[parameter.indexInParameters] as IrConst).value as String
}

context(context: IrAnnotationContext)
internal fun IrAnnotationContainer.isAnnotatedWithAny(names: Collection<ClassId>): Boolean {
  return annotationsIn(names.toSet()).any()
}

/**
 * Returns `true` if factory generation should be skipped for this class because
 * [generateContributionProviders][MetroOptions.generateContributionProviders] is enabled and the
 * class has `@Contributes*` annotations (unless the class is annotated with `@ExposeImplBinding` or
 * is an extension-generated top-level class, which opt out of the skip).
 */
context(context: IrAnnotationContext)
internal fun IrClass.usesContributionProviderPath(
  options: MetroOptions,
  classIds: ClassIds,
): Boolean {
  if (!options.generateContributionProviders) return false
  if (isExtensionGenerated) return false
  if (annotationsIn(classIds.contributionProviderExclusionAnnotations).any()) return false
  if (!annotationsIn(classIds.contributesBindingLikeAnnotationsWithContainers).any()) return false
  // Can't generate a contribution provider if the inject constructor is private
  // Object providers access the singleton instance, so its constructor visibility is irrelevant.
  if (kind == ClassKind.CLASS) {
    val injectCtor =
      findInjectableConstructor(onlyUsePrimaryConstructor = false, classIds.injectLikeAnnotations)
    if (injectCtor?.visibility == DescriptorVisibilities.PRIVATE) return false
  }
  return true
}

context(context: IrAnnotationContext)
internal fun IrAnnotationContainer.annotationsIn(names: Set<ClassId>): Sequence<IrConstructorCall> {
  return annotationsCompat().asSequence().filter { it.symbol.owner.parentAsClass.classId in names }
}

/**
 * [IrAnnotationContainer.annotations] does not expose generated .Container annotations (which house
 * repeated annotations on the JVM). So e.g. if you have one @ContributesBinding, it will show up in
 * [IrAnnotationContainer.annotations], but if you have two @ContributesBinding, then neither will
 * be included, nor will their associated .Container annotation. This is only for JVM platforms.
 *
 * TODO: Go back to pure IR handling once https://youtrack.jetbrains.com/issue/KT-83185 is resolved.
 */
context(context: IrMetroContext)
internal fun <Container, T> Container.repeatableAnnotationsIn(
  names: Set<ClassId>,
  irBody: (Sequence<IrConstructorCall>) -> Sequence<T>,
  firBody: (FirSession, Sequence<FirAnnotation>) -> Sequence<T>,
): Sequence<T> where Container : IrAnnotationContainer, Container : IrDeclarationParent {
  val useFir =
    !context.compatContext.supportsExternalRepeatableAnnotations && context.platform.isJvm()
  return if (useFir && isExternalParent && this is AbstractFir2IrLazyDeclaration<*>) {
    fir.symbol.annotationsIn(session, names).let { firBody(session, it) }
  } else {
    annotationsIn(names).let(irBody)
  }
}

context(context: IrAnnotationContext)
internal fun IrAnnotationContainer.findAnnotations(classId: ClassId): Sequence<IrConstructorCall> {
  return annotationsCompat().asSequence().filter {
    it.symbol.owner.parentAsClass.classId == classId
  }
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.isAnnotatedWithAny(names: Set<ClassId>): Boolean {
  val annotationClass = this.symbol.owner.parentAsClass
  return annotationClass.annotationsIn(names).any()
}

context(context: IrMetroContext)
internal fun IrClass.isBindingContainer(): Boolean {
  return when {
    isAnnotatedWithAny(context.metroSymbols.classIds.bindingContainerAnnotations) -> true
    context.options.enableGuiceRuntimeInterop -> {
      // Guice interop
      implements(MetroIds.ClassIds.guiceModule)
    }
    else -> false
  }
}

internal fun <T> IrConstructorCall.constArgumentOfTypeAt(position: Int): T? {
  return (arguments.getOrNull(position) as? IrConst)?.valueAs()
}

internal fun <T> IrConst.valueAs(): T {
  @Suppress("UNCHECKED_CAST")
  return value as T
}

internal fun IrGeneratorContext.createIrBuilder(symbol: IrSymbol): DeclarationIrBuilder {
  return DeclarationIrBuilder(this, symbol, symbol.owner.startOffset, symbol.owner.endOffset)
}

/**
 * Invokes [callee]. [args] fill the remaining parameters in [IrFunction.parameters] order. When
 * [contextArgs] is null, context parameters also come from [args]. Object dispatch receivers are
 * inferred, so leave them out of [args].
 */
internal fun IrBuilderWithScope.irInvoke(
  dispatchReceiver: IrExpression? = null,
  extensionReceiver: IrExpression? = null,
  callee: IrFunctionSymbol,
  typeHint: IrType? = null,
  typeArgs: List<IrType>? = null,
  contextArgs: List<IrExpression?>? = null,
  args: List<IrExpression?> = emptyList(),
): IrMemberAccessExpression<*> {
  assert(callee.isBound) { "Symbol $callee expected to be bound" }
  val target = callee.owner
  check(dispatchReceiver == null || target.dispatchReceiverParameter != null) {
    "Dispatch receiver supplied for receiverless function ${target.kotlinFqName}"
  }
  check(extensionReceiver == null || target.extensionReceiverParameterCompat != null) {
    "Extension receiver supplied for function ${target.kotlinFqName} without an extension receiver"
  }
  val objectReceiverExpression =
    when {
      dispatchReceiver != null -> dispatchReceiver
      target.dispatchReceiverParameter == null -> null
      else -> {
        target.dispatchReceiverParameter?.type?.rawTypeOrNull()?.let {
          if (it.isObject) {
            irGetObject(it.symbol)
          } else {
            null
          }
        }
      }
    }
  // Calls to `@JvmStatic` object members can skip the object instance on JVM.
  val staticCallee = jvmStaticCalleeOrNull(callee, objectReceiverExpression)
  return irInvokeResolved(
    finalReceiverExpression =
      if (staticCallee != null) {
        null
      } else {
        objectReceiverExpression
      },
    extensionReceiver = extensionReceiver,
    callee = staticCallee ?: callee,
    typeHint = typeHint,
    typeArgs = typeArgs,
    contextArgs = contextArgs,
    args = args,
  )
}

private fun IrBuilderWithScope.jvmStaticCalleeOrNull(
  callee: IrFunctionSymbol,
  receiver: IrExpression?,
): IrFunctionSymbol? {
  if (receiver !is IrGetObjectValue) return null
  if (callee !is IrSimpleFunctionSymbol) return null
  if (callee.owner.parent != receiver.symbol.owner) return null
  val metroContext = context as? IrMetroContext ?: return null
  val staticCallee = with(metroContext) { callee.jvmStaticOrSelf() }
  // A compatibility bridge delegates to its companion helper, so it must not call itself.
  if (staticCallee == scope.scopeOwnerSymbol) {
    return null
  }
  return staticCallee.takeIf { it != callee }
}

private fun IrBuilderWithScope.irInvokeResolved(
  finalReceiverExpression: IrExpression?,
  extensionReceiver: IrExpression?,
  callee: IrFunctionSymbol,
  typeHint: IrType?,
  typeArgs: List<IrType>?,
  contextArgs: List<IrExpression?>?,
  args: List<IrExpression?>,
): IrMemberAccessExpression<*> {
  val target = callee.owner
  val call =
    when {
      typeHint != null -> irCall(callee, type = typeHint)
      typeArgs != null -> irCallWithSubstitutedType(callee, typeArgs)
      else -> irCall(callee, type = callee.owner.returnType)
    }

  typeArgs?.let {
    for ((i = index, typeArg = value) in typeArgs.withIndex()) {
      if (i >= call.typeArguments.size) {
        reportCompilerBug(
          "Invalid type arg $typeArg at index $i for callee ${callee.owner.dumpKotlinLike()}",
        )
      }
      call.typeArguments[i] = typeArg
    }
  }

  var argSize = args.size + (contextArgs?.size ?: 0)
  if (finalReceiverExpression != null) {
    argSize++
  }
  if (extensionReceiver != null) {
    argSize++
  }
  val hasExpectedContextArgs =
    contextArgs == null || target.contextParameters.size == contextArgs.size
  check(target.parameters.size == argSize && hasExpectedContextArgs) {
    """
      Expected ${target.parameters.size} arguments but got $argSize for function: ${target.kotlinFqName}
      Expected: ${target.allParameters.joinToKotlinLike(", ")}
      Actual: receiver=${finalReceiverExpression?.dumpKotlinLike()} contextArgs=${contextArgs?.joinToKotlinLike(", ")} extension=${extensionReceiver?.dumpKotlinLike()} args=${args.joinToKotlinLike(", ")}
    """
      .trimIndent()
  }

  // Place each argument by parameter kind. Positional placement breaks when context parameters
  // come from [args] and an extension receiver is passed separately.
  var argumentIndex = 0
  var contextIndex = 0
  for (parameter in target.parameters) {
    val argument =
      when (parameter.kind) {
        IrParameterKind.DispatchReceiver -> finalReceiverExpression ?: args[argumentIndex++]
        IrParameterKind.ExtensionReceiver -> extensionReceiver ?: args[argumentIndex++]
        IrParameterKind.Context ->
          if (contextArgs != null) {
            contextArgs[contextIndex++]
          } else {
            args[argumentIndex++]
          }
        IrParameterKind.Regular -> args[argumentIndex++]
      }
    val isReceiver =
      parameter.kind == IrParameterKind.DispatchReceiver ||
        parameter.kind == IrParameterKind.ExtensionReceiver
    if (isReceiver) {
      checkNotNull(argument) { "Missing ${parameter.kind} for function ${target.kotlinFqName}" }
    }
    call.arguments[parameter.indexInParameters] = argument
  }
  return call
}

internal fun IrStatementsBuilder<*>.createAndAddTemporaryVariable(
  value: IrExpression? = null,
  nameHint: String? = null,
  irType: IrType = value?.type!!, // either value or irType should be supplied at callsite
  isMutable: Boolean = false,
  origin: IrDeclarationOrigin = Origins.FirstParty.IR_TEMPORARY_VARIABLE,
): IrVariable {
  val temporary =
    irTemporaryVariable(
      value = value,
      nameHint = nameHint,
      irType = irType,
      isMutable = isMutable,
      origin = origin,
    )
  +temporary

  return temporary
}

internal fun IrBuilderWithScope.irTemporaryVariable(
  value: IrExpression? = null,
  nameHint: String? = null,
  irType: IrType = value?.type!!, // either value or irType should be supplied at callsite
  isMutable: Boolean = false,
  origin: IrDeclarationOrigin = Origins.FirstParty.IR_TEMPORARY_VARIABLE,
): IrVariable {
  val temporary =
    scope.createTemporaryVariableDeclaration(
      irType,
      nameHint,
      isMutable,
      startOffset = startOffset,
      endOffset = endOffset,
      origin = origin,
    )
  value?.let { temporary.initializer = it }
  return temporary
}

// TODO Cache declared and inherited callable-member lookups.
context(context: IrMetroContext)
internal fun IrClass.declaredCallableMembers(
  functionFilter: (IrSimpleFunction) -> Boolean = { true },
  propertyFilter: (IrProperty) -> Boolean = { true },
  preserveDeclarationOrder: Boolean = false,
): Sequence<MetroSimpleFunction> =
  allCallableMembers(
    excludeAnyFunctions = true,
    excludeInheritedMembers = true,
    excludeCompanionObjectMembers = true,
    functionFilter = functionFilter,
    propertyFilter = propertyFilter,
    preserveDeclarationOrder = preserveDeclarationOrder,
  )

context(context: IrMetroContext)
internal fun IrClass.allCallableMembers(
  excludeAnyFunctions: Boolean = true,
  excludeInheritedMembers: Boolean = false,
  excludeCompanionObjectMembers: Boolean = false,
  functionFilter: (IrSimpleFunction) -> Boolean = { true },
  propertyFilter: (IrProperty) -> Boolean = { true },
  preserveDeclarationOrder: Boolean = false,
): Sequence<MetroSimpleFunction> {
  val declaredCallables =
    if (preserveDeclarationOrder) {
      declarations.asSequence().mapNotNull { declaration ->
        when (declaration) {
          is IrSimpleFunction -> {
            if (
              excludeAnyFunctions &&
                declaration.isCompilerIntrinsicOrAny(context.irBuiltIns, isData)
            ) {
              null
            } else {
              declaration.takeIf(functionFilter)
            }
          }
          is IrProperty -> declaration.takeIf(propertyFilter)?.getter
          else -> null
        }
      }
    } else {
      functions
        .letIf(excludeAnyFunctions) {
          it.filterNot { function -> function.isCompilerIntrinsicOrAny(context.irBuiltIns, isData) }
        }
        .filter(functionFilter)
        .plus(properties.filter(propertyFilter).mapNotNull { property -> property.getter })
    }
  return declaredCallables
    .letIf(excludeInheritedMembers) { it.filterNot { function -> function.isFakeOverride } }
    .let { parentClassCallables ->
      val asFunctions = parentClassCallables.map { metroFunctionOf(it) }
      if (excludeCompanionObjectMembers) {
        asFunctions
      } else {
        companionObject()?.let { companionObject ->
          asFunctions +
            companionObject.allCallableMembers(
              excludeAnyFunctions = excludeAnyFunctions,
              excludeInheritedMembers = excludeInheritedMembers,
              excludeCompanionObjectMembers = false,
              preserveDeclarationOrder = preserveDeclarationOrder,
            )
        } ?: asFunctions
      }
    }
}

// From
// https://kotlinlang.slack.com/archives/C7L3JB43G/p1672258639333069?thread_ts=1672258597.659509&cid=C7L3JB43G
context(context: IrPluginContext)
internal fun irLambda(
  parent: IrDeclarationParent,
  receiverParameter: IrType?,
  valueParameters: List<IrType>,
  returnType: IrType,
  suspend: Boolean = false,
  content: IrBlockBodyBuilder.(IrSimpleFunction) -> Unit,
): IrFunctionExpression {
  val lambda =
    context.irFactory
      .buildFun {
        startOffset = SYNTHETIC_OFFSET
        endOffset = SYNTHETIC_OFFSET
        origin = Origins.FirstParty.LOCAL_FUNCTION_FOR_LAMBDA
        name = Name.special("<anonymous>")
        visibility = DescriptorVisibilities.LOCAL
        isSuspend = suspend
        this.returnType = returnType
      }
      .apply {
        this.parent = parent
        receiverParameter?.let { setExtensionReceiver(createExtensionReceiver(it)) }
        valueParameters.forEachIndexed { index, type -> addValueParameter("arg$index", type) }
        body = context.createIrBuilder(this.symbol).irBlockBody { content(this@apply) }
      }
  val parameterTypes = listOfNotNull(receiverParameter) + valueParameters
  return IrFunctionExpressionImpl(
    startOffset = SYNTHETIC_OFFSET,
    endOffset = SYNTHETIC_OFFSET,
    type =
      run {
        when (suspend) {
          false -> context.irBuiltIns.functionN(parameterTypes.size)
          else -> context.irBuiltIns.suspendFunctionN(parameterTypes.size)
        }.typeWith(*parameterTypes.toTypedArray(), returnType)
      },
    origin = IrStatementOrigin.LAMBDA,
    function = lambda,
  )
}

internal val IrClass.isCompanionObject: Boolean
  get() = isObject && isCompanion

internal fun IrBuilderWithScope.irCallConstructorWithSameParameters(
  source: IrSimpleFunction,
  constructor: IrConstructorSymbol,
): IrConstructorCall {
  val constructedClass = constructor.owner.parentAsClass
  val constructedType = constructedClass.symbol.typeWithParameters(source.typeParameters)
  return IrConstructorCallImplWithShape(
      startOffset = startOffset,
      endOffset = endOffset,
      type = constructedType,
      symbol = constructor,
      typeArgumentsCount =
        constructor.owner.typeParameters.size + constructedClass.typeParameters.size,
      constructorTypeArgumentsCount = constructor.owner.typeParameters.size,
      valueArgumentsCount = source.nonDispatchParameters.size,
      contextParameterCount = 0,
      hasDispatchReceiver = false,
      hasExtensionReceiver = false,
    )
    .apply {
      for ((i = index, parameter = value) in source.nonDispatchParameters.withIndex()) {
        arguments[i] = irGet(parameter)
      }
    }
    .apply {
      for (typeParameter in source.typeParameters) {
        val index = constructor.owner.typeParameters.size + typeParameter.index
        typeArguments[index] = typeParameter.defaultType
      }
    }
}

internal data class FactoryParameterField(
  val param: Parameter,
  val field: IrField,
  val access: AccessType,
)

/** For use with generated factory creator functions, converts parameters to Provider<T> types. */
// TODO this is only left over for member injectors. Should migrate that to the typekey fields
//  overload
context(context: IrMetroContext)
internal fun IrBuilderWithScope.parametersAsProviderArguments(
  parameters: Parameters,
  receiver: IrValueParameter,
  parametersToFields: Map<Parameter, FactoryParameterField>,
  typeRemapper: TypeRemapper? = null,
): List<IrExpression?> {
  return buildList {
    addAll(
      parameters.allParameters
        .filterNot { it.isAssisted }
        .map { parameter ->
          // When calling value getter on Provider<T>, make sure the dispatch
          // receiver is the Provider instance itself
          val (field, access) = parametersToFields.getValue(parameter)
          val providerInstance = irGetField(irGet(receiver), field)
          val typeMetadata =
            typeRemapper?.let { parameter.contextualTypeKey.remapType(it) }
              ?: parameter.contextualTypeKey
          typeAsProviderArgument(
            typeMetadata,
            providerInstance,
            isAssisted = parameter.isAssisted,
            isGraphInstance = parameter.isGraphInstance,
            actualAccess = access,
          )
        },
    )
  }
}

/**
 * Converts generated factory fields identified by [Parameter.toFactoryProviderKey] to the requested
 * argument types.
 */
context(context: IrMetroContext)
internal fun IrBuilderWithScope.parametersAsProviderArguments(
  parameters: Parameters,
  receiver: IrValueParameter,
  providerFieldsByKey: Map<IrContextualTypeKey, IrField>,
  nameToField: Map<Name, IrField>? = null,
  calleeParameters: Parameters = parameters,
  defaultUsesSuspendProvider: Boolean = false,
  typeRemapper: TypeRemapper? = null,
): List<IrExpression?> {
  return buildList {
    addAll(
      calleeParameters.allParameters
        .filterNot { it.isAssisted }
        .map { parameter ->
          val providerKey = parameter.toFactoryProviderKey(defaultUsesSuspendProvider)
          // Names distinguish parameters that have different defaults for the same binding.
          val field =
            if (parameter.hasDefault) {
              nameToField?.get(parameter.name) ?: providerFieldsByKey.getValue(providerKey)
            } else {
              providerFieldsByKey.getValue(providerKey)
            }
          val providerInstance = irGetField(irGet(receiver), field)
          val contextKey =
            typeRemapper?.let { parameter.contextualTypeKey.remapType(it) }
              ?: parameter.contextualTypeKey
          typeAsProviderArgument(
            contextKey,
            providerInstance,
            isAssisted = parameter.isAssisted,
            isGraphInstance = parameter.isGraphInstance,
            actualAccess = AccessType.of(providerKey),
          )
        },
    )
  }
}

context(context: IrMetroContext)
internal fun IrBuilderWithScope.typeAsProviderArgument(
  contextKey: IrContextualTypeKey,
  bindingCode: IrExpression,
  isAssisted: Boolean,
  isGraphInstance: Boolean,
  actualAccess: AccessType,
): IrExpression {
  val symbols = context.metroSymbols

  // Assisted values and graph receivers already have the requested type. This includes assisted
  // lazy values. A graph can itself implement a provider interface without being a provider field
  // that Metro should invoke.
  if (isAssisted || isGraphInstance) {
    return bindingCode
  }

  // Included graph accessors can already return the complete requested wrapper stack. Preserve
  // that value as-is rather than treating it as the canonical provider stored by this graph.
  if (bindingCode.type == contextKey.toIrType()) {
    return bindingCode
  }

  if (
    !context.coroutinesRuntimeAvailability.isAvailable &&
      contextKey.wrappedType.containsSuspendLazy()
  ) {
    // Source transformers report the missing optional artifact on their original declaration.
    // Keep generating well-formed, unreachable IR so graph validation can collect its remaining
    // diagnostics and stop before code generation.
    return stubExpression(SuspendDiagnosticMessages.MISSING_RUNTIME_COROUTINES_FIX)
  }

  val bindingType = bindingCode.type
  val resolvedIsSuspendProvider =
    when (actualAccess) {
      // A direct instance can implement a provider interface even when bound to another supertype.
      AccessType.INSTANCE -> return bindingCode
      AccessType.PROVIDER -> false
      AccessType.SUSPEND_PROVIDER -> true
    }

  val requestedUsesSuspendProvider =
    contextKey.wrappedType.usesSuspendProvider(resolvedIsSuspendProvider)
  if (resolvedIsSuspendProvider && !requestedUsesSuspendProvider) {
    reportCompilerBug(
      "Cannot materialize a synchronous provider from ${bindingType.dumpKotlinLike()} for context key $contextKey",
    )
  }

  val leafType = contextKey.wrappedType.scalarLeaf()
  val leafIrType = leafType.toIrType()
  val canonicalProvider =
    if (resolvedIsSuspendProvider) {
      val metroProviderType =
        WrappedType.SuspendProvider(leafType, MetroIds.ClassIds.metroSuspendProvider)
      val metroProviderKey = contextKey.withWrappedType(metroProviderType)
      with(symbols.providerTypeConverter) { bindingCode.convertTo(metroProviderKey) }
    } else {
      val metroProviderType = WrappedType.Provider(leafType, MetroIds.ClassIds.metroProvider)
      val metroProviderKey = contextKey.withWrappedType(metroProviderType)
      with(symbols.providerTypeConverter) { bindingCode.convertTo(metroProviderKey) }
    }
  val materializationProvider =
    if (!resolvedIsSuspendProvider && requestedUsesSuspendProvider) {
      irCallConstructor(symbols.metroSyncSuspendProviderConstructor, listOf(leafIrType)).apply {
        type = symbols.metroSyncSuspendProvider.typeWith(leafIrType)
        arguments[0] = canonicalProvider
      }
    } else {
      canonicalProvider
    }

  if (!contextKey.wrappedType.requiresProviderCapture()) {
    return materializeWrappedType(
      contextKey = contextKey,
      wrappedType = contextKey.wrappedType,
      rawType = contextKey.rawType,
      provider = { materializationProvider },
      usesSuspendProvider = requestedUsesSuspendProvider,
    )
  }

  return irBlock(resultType = contextKey.toIrType()) {
    val capturedProvider =
      createAndAddTemporaryVariable(materializationProvider, nameHint = "provider")
    +materializeWrappedType(
      contextKey = contextKey,
      wrappedType = contextKey.wrappedType,
      rawType = contextKey.rawType,
      provider = { irGet(capturedProvider) },
      usesSuspendProvider = requestedUsesSuspendProvider,
    )
  }
}

context(context: IrMetroContext)
private fun IrBuilderWithScope.materializeWrappedType(
  contextKey: IrContextualTypeKey,
  wrappedType: WrappedType<IrType>,
  rawType: IrType?,
  provider: IrBuilderWithScope.() -> IrExpression,
  usesSuspendProvider: Boolean,
): IrExpression {
  val symbols = context.metroSymbols
  val currentKey = contextKey.withWrappedType(wrappedType, rawType)
  val leafType = wrappedType.scalarLeaf().toIrType()
  val canonicalProviderType =
    if (usesSuspendProvider) {
      symbols.metroSuspendProvider.typeWith(leafType)
    } else {
      leafType.wrapInProvider(symbols.metroProvider)
    }

  return when (wrappedType) {
    is WrappedType.Canonical,
    is WrappedType.Map -> {
      val valueType = wrappedType.toIrType()
      if (usesSuspendProvider) {
        irInvoke(
          dispatchReceiver = provider(),
          callee = symbols.suspendProviderInvoke,
          typeHint = valueType,
        )
      } else {
        irInvoke(
          dispatchReceiver = provider(),
          callee = symbols.providerInvoke,
          typeHint = valueType,
        )
      }
    }
    is WrappedType.Provider -> {
      val innerType = wrappedType.immediateInnerType()!!
      if (wrappedType.isExactProviderOfKotlinLazy()) {
        val valueType = (innerType as WrappedType.Lazy).innerType.canonicalType()
        val metroProviderOfLazy =
          irInvoke(
            dispatchReceiver =
              irGetObject(symbols.metroFrameworkSymbols.providerOfLazyCompanionObject),
            callee = symbols.metroFrameworkSymbols.providerOfLazyCreate,
            typeArgs = listOf(valueType),
            args = listOf(provider()),
            typeHint = valueType.wrapInLazy(symbols).wrapInProvider(symbols.metroProvider),
          )
        with(symbols.providerTypeConverter) { metroProviderOfLazy.convertTo(currentKey) }
      } else if (innerType.isScalarLeaf()) {
        check(!usesSuspendProvider)
        with(symbols.providerTypeConverter) {
          provider().convertTo(currentKey, providerType = canonicalProviderType)
        }
      } else {
        val innerIrType = innerType.toIrType()
        val innerRawType = rawType.wrapperValueTypeOrNull() ?: innerIrType
        val metroProvider =
          metroProviderReturning(innerIrType) {
            materializeWrappedType(
              contextKey,
              innerType,
              innerRawType,
              provider,
              usesSuspendProvider,
            )
          }
        with(symbols.providerTypeConverter) { metroProvider.convertTo(currentKey) }
      }
    }
    is WrappedType.Lazy -> {
      val innerType = wrappedType.immediateInnerType()!!
      if (innerType.isScalarLeaf()) {
        check(!usesSuspendProvider)
        with(symbols.providerTypeConverter) {
          provider().convertTo(currentKey, providerType = canonicalProviderType)
        }
      } else {
        val innerIrType = innerType.toIrType()
        val innerRawType = rawType.wrapperValueTypeOrNull() ?: innerIrType
        val metroProvider =
          metroProviderReturning(innerIrType) {
            materializeWrappedType(
              contextKey,
              innerType,
              innerRawType,
              provider,
              usesSuspendProvider,
            )
          }
        with(symbols.providerTypeConverter) { metroProvider.convertTo(currentKey) }
      }
    }
    is WrappedType.SuspendProvider -> {
      val innerType = wrappedType.immediateInnerType()!!
      if (innerType.isScalarLeaf()) {
        check(usesSuspendProvider)
        with(symbols.providerTypeConverter) {
          provider().convertTo(currentKey, providerType = canonicalProviderType)
        }
      } else {
        val innerIrType = innerType.toIrType()
        val innerRawType = rawType.wrapperValueTypeOrNull() ?: innerIrType
        val metroProvider =
          metroSuspendProviderReturning(innerIrType) {
            materializeWrappedType(
              contextKey,
              innerType,
              innerRawType,
              provider,
              usesSuspendProvider,
            )
          }
        with(symbols.providerTypeConverter) { metroProvider.convertTo(currentKey) }
      }
    }
    is WrappedType.SuspendLazy -> {
      val innerType = wrappedType.immediateInnerType()!!
      val innerIrType = innerType.toIrType()
      if (innerType.isScalarLeaf()) {
        check(usesSuspendProvider)
        provider().suspendDoubleCheckLazy(symbols, innerIrType)
      } else {
        val innerRawType = rawType.wrapperValueTypeOrNull() ?: innerIrType
        metroSuspendProviderReturning(innerIrType) {
            materializeWrappedType(
              contextKey,
              innerType,
              innerRawType,
              provider,
              usesSuspendProvider,
            )
          }
          .suspendDoubleCheckLazy(symbols, innerIrType)
      }
    }
  }
}

private fun WrappedType<IrType>.requiresProviderCapture(): Boolean {
  if (this is WrappedType.Provider && isExactProviderOfKotlinLazy()) {
    return false
  }

  return immediateInnerType()?.isScalarLeaf() == false
}

context(context: IrMetroContext)
private fun IrBuilderWithScope.metroProviderReturning(
  valueType: IrType,
  value: IrBuilderWithScope.() -> IrExpression,
): IrExpression {
  val lambda =
    irLambda(
      parent = parent,
      receiverParameter = null,
      valueParameters = emptyList(),
      returnType = valueType,
    ) {
      +irReturn(value())
    }
  return irLambdaAsMetroProvider(lambda, valueType)
}

/**
 * Converts a lambda that Metro just built into a Metro `Provider<T>`.
 *
 * This is a plain SAM conversion. The runtime `provider()` function also checks whether its
 * argument is already a `Provider`, which a fresh lambda never is. Skipping it avoids inlining that
 * check and boxing the lambda in a second wrapper object.
 */
context(context: IrMetroContext)
internal fun IrBuilderWithScope.irLambdaAsMetroProvider(
  lambda: IrExpression,
  valueType: IrType,
): IrExpression {
  val providerType = valueType.wrapInProvider(context.metroSymbols.metroProvider)
  return IrTypeOperatorCallImpl(
    startOffset = startOffset,
    endOffset = endOffset,
    type = providerType,
    operator = IrTypeOperator.SAM_CONVERSION,
    typeOperand = providerType,
    argument = lambda,
  )
}

context(context: IrMetroContext)
private fun IrBuilderWithScope.metroSuspendProviderReturning(
  valueType: IrType,
  value: IrBuilderWithScope.() -> IrExpression,
): IrExpression {
  val lambda =
    irLambda(
      parent = parent,
      receiverParameter = null,
      valueParameters = emptyList(),
      returnType = valueType,
      suspend = true,
    ) {
      +irReturn(value())
    }
  return irInvoke(
    callee = context.metroSymbols.metroSuspendProviderFunction,
    typeHint = context.metroSymbols.metroSuspendProvider.typeWith(valueType),
    typeArgs = listOf(valueType),
    args = listOf(lambda),
  )
}

context(context: IrMetroContext)
private fun IrContextualTypeKey.withWrappedType(
  wrappedType: WrappedType<IrType>,
  rawType: IrType? = null,
): IrContextualTypeKey {
  return IrContextualTypeKey(
    typeKey = typeKey,
    wrappedType = wrappedType,
    hasDefault = hasDefault,
    rawType = rawType ?: wrappedType.toIrType(),
  )
}

private fun WrappedType.Provider<IrType>.isExactProviderOfKotlinLazy(): Boolean {
  val lazy = innerType as? WrappedType.Lazy ?: return false
  if (lazy.innerType !is WrappedType.Canonical) return false
  return lazy.lazyType == ClassId(FqName("kotlin"), Name.identifier("Lazy"))
}

private fun IrType?.wrapperValueTypeOrNull(): IrType? {
  val simpleType = this as? IrSimpleType ?: return null
  return simpleType.arguments.singleOrNull()?.typeOrNull
}

/** Emits `map.mapKeys { it.key.java }` for a Java class map backed by a Kotlin class map. */
context(context: IrMetroContext, scope: IrBuilderWithScope)
internal fun convertKClassMapToClassMap(
  bindingCode: IrExpression,
  requested: IrContextualTypeKey,
): IrExpression {
  val rawType = requested.toIrType().requireSimpleType()
  val keyType = rawType.arguments[0].typeOrFail
  val kclassKeyType = keyType.normalizeToKClassIfJavaClass()
  val valueType = rawType.arguments[1]
  val mapKeysFunction = context.metroSymbols.mapKeysFunction
  val mapEntryKeyGetter = context.metroSymbols.mapEntryKeyGetter
  val kClassJavaGetter =
    context.metroSymbols.kClassJavaPropertyGetter
      ?: reportCompilerBug(
        "KClass.java property getter not found but enableKClassClassInterop is enabled",
      )

  // Build Map.Entry<KClass<*>, V> type for the lambda parameter
  val entryType =
    context.metroSymbols.mapEntryClassSymbol.typeWithArguments(listOf(kclassKeyType, valueType))

  // Lambda: { entry -> entry.key.java }
  val lambda =
    irLambda(
      parent = scope.parent,
      receiverParameter = null,
      valueParameters = listOf(entryType),
      returnType = keyType,
    ) { function ->
      val key =
        irInvoke(
          dispatchReceiver = irGet(function.regularParameters[0]),
          callee = mapEntryKeyGetter,
          typeHint = kclassKeyType,
        )
      +irReturn(
        convertNonNull(key, keyType) { receiver ->
          irInvoke(
            extensionReceiver = receiver,
            callee = kClassJavaGetter,
            typeHint = keyType,
            typeArgs = listOf(kclassKeyType.requireSimpleType().arguments[0].typeOrNullableAny),
          )
        },
      )
    }

  // map.mapKeys(lambda) —> mapKeys<K, V, R>(transform)
  return scope.convertNonNull(bindingCode, rawType) { receiver ->
    scope.irInvoke(
      extensionReceiver = receiver,
      callee = mapKeysFunction,
      typeArgs = listOf(kclassKeyType, valueType.typeOrNullableAny, keyType),
      args = listOf(lambda),
      typeHint = rawType,
    )
  }
}

/** Preserves null maps and null keys while evaluating each source once. */
context(context: IrMetroContext)
private fun IrBuilderWithScope.convertNonNull(
  value: IrExpression,
  targetType: IrType,
  convert: (IrExpression) -> IrExpression,
): IrExpression {
  if (!targetType.isMarkedNullable()) {
    return convert(value)
  }

  return irBlock(resultType = targetType) {
    val source = createAndAddTemporaryVariable(value, nameHint = "source")
    +irIfNull(targetType, irGet(source), irNull(), convert(irGet(source)))
  }
}

/**
 * Normalizes `java.lang.Class<T>` -> `kotlin.reflect.KClass<T>` in a map key type. This ensures
 * that `@ClassKey` annotations compiled from Kotlin (which use `KClass` in source but `Class` in
 * bytecode) produce the same binding IDs regardless of whether the consumer sees `Class` or
 * `KClass`.
 */
context(context: IrMetroContext)
internal fun IrType.normalizeToKClassIfJavaClass(): IrType {
  if (!context.options.enableKClassToClassInterop) return this
  val simpleType = this as? IrSimpleType ?: return this
  val classSymbol = simpleType.classifierOrNull as? IrClassSymbol ?: return this
  return if (classSymbol.owner.classId == MetroIds.ClassIds.JavaLangClass) {
    context.irBuiltIns.kClassClass.typeWithArguments(simpleType.arguments).mergeNullability(this)
  } else {
    this
  }
}

/** Keeps the requested value wrappers on the Kotlin map used for class interop. */
internal fun IrContextualTypeKey.classMapSource(sourceKey: IrTypeKey): IrContextualTypeKey {
  val map = wrappedType.scalarLeaf().withCanonicalType(sourceKey.type)
  return IrContextualTypeKey(sourceKey, map)
}

/** Returns the Kotlin-keyed map that can back this Java-keyed request when interop is enabled. */
context(context: IrMetroContext)
internal fun IrTypeKey.kotlinClassMapKey(): IrTypeKey? {
  if (!context.options.enableKClassToClassInterop || classId != StandardClassIds.Map) {
    return null
  }

  val mapType = type.requireSimpleType()
  val key = mapType.arguments[0].typeOrNull ?: return null
  val normalized = key.normalizeToKClassIfJavaClass()
  if (normalized === key) {
    return null
  }

  val normalizedMap =
    context.irBuiltIns.mapClass.typeWithArguments(listOf(normalized, mapType.arguments[1]))
  return copy(type = normalizedMap.mergeNullability(mapType))
}

context(context: IrMetroContext)
internal fun IrValueParameter.addBackingFieldTo(
  clazz: IrClass,
  name: String = toSafeIdentifier(this.name.asString()),
): IrField {
  return clazz.addField(name, type, DescriptorVisibilities.PRIVATE).apply {
    isFinal = true
    initializer = context.createIrBuilder(symbol).run { irExprBody(irGet(this@addBackingFieldTo)) }
  }
}

// TODO eventually just return a Map<TypeKey, IrField>
context(context: IrMetroContext)
internal fun assignConstructorParamsToFields(
  constructor: IrConstructor,
  clazz: IrClass = constructor.parentAsClass,
  namer: MemberNamer = MemberNamer.Descriptive,
  kind: MemberNamer.Kind = MemberNamer.Kind.PROVIDER,
): Map<IrValueParameter, IrField> {
  val allocator = NameAllocator(mode = NameAllocator.Mode.COUNT)
  return buildMap {
    for (irParameter in constructor.regularParameters) {
      val fieldName = allocator.allocateName(namer, kind) { irParameter.name.asString() }
      put(irParameter, irParameter.addBackingFieldTo(clazz, fieldName))
    }
  }
}

context(context: IrMetroContext)
internal fun assignConstructorParamsToFields(
  parameters: Parameters,
  clazz: IrClass,
  namer: MemberNamer = MemberNamer.Descriptive,
  kind: MemberNamer.Kind = MemberNamer.Kind.PROVIDER,
): Map<Parameter, IrField> {
  val allocator = NameAllocator(mode = NameAllocator.Mode.COUNT)
  return buildMap {
    for (irParameter in parameters.regularParameters) {
      val valueParam = irParameter.asValueParameter
      val fieldName = allocator.allocateName(namer, kind) { valueParam.name.asString() }
      put(irParameter, valueParam.addBackingFieldTo(clazz, fieldName))
    }
  }
}

/**
 * Returns the receiver for calling [function]. Returns null when [function] has no dispatch
 * receiver, like a companion-block member.
 */
internal fun IrBuilderWithScope.dispatchReceiverFor(function: IrFunction): IrExpression? {
  if (function.dispatchReceiverParameter == null) {
    return null
  }
  val parent = function.parentAsClass
  return if (parent.isObject) {
    irGetObject(parent.symbol)
  } else {
    irGet(parent.thisReceiverOrFail)
  }
}

internal val IrClass.thisReceiverOrFail: IrValueParameter
  get() = this.thisReceiver ?: reportCompilerBug("No thisReceiver for $classId")

context(scope: IrBuilderWithScope)
internal fun IrExpression.doubleCheck(symbols: Symbols, valueType: IrType): IrExpression =
  with(scope) {
    val providerType = valueType.wrapInProvider(symbols.metroProvider)
    irInvoke(
      dispatchReceiver = irGetObject(symbols.metroFrameworkSymbols.doubleCheckCompanionObject),
      callee = symbols.metroFrameworkSymbols.doubleCheckProvider,
      typeHint = providerType,
      typeArgs = listOf(providerType, valueType),
      args = listOf(this@doubleCheck),
    )
  }

/** Assisted factories can race on first use. Scoped values require exclusive initialization. */
context(scope: IrBuilderWithScope)
internal fun IrExpression.memoizingSwitchingProvider(
  symbols: Symbols,
  binding: IrBinding,
  valueType: IrType,
  id: Int,
  isSuspend: Boolean,
): IrExpression {
  val factory =
    when {
      binding is IrBinding.AssistedFactory ->
        symbols.metroFrameworkSymbols.singleCheckSwitchingProvider
      isSuspend ->
        symbols.suspendDoubleCheckSwitchingProvider
          ?: reportCompilerBug(
            "SuspendDoubleCheck.switchingProvider not found. Ensure the metro-runtime-coroutines dependency is on the classpath.",
          )
      else -> symbols.metroFrameworkSymbols.doubleCheckSwitchingProvider
    }

  return scope.irInvoke(
    callee = factory,
    typeHint = factory.owner.returnType.rawType().typeWith(valueType),
    typeArgs = listOf(valueType),
    args = listOf(this, scope.irInt(id)),
  )
}

context(context: IrMetroContext, scope: IrBuilderWithScope)
internal fun IrExpression.suspendDoubleCheckLazy(
  symbols: Symbols,
  typeKey: IrTypeKey,
): IrExpression = suspendDoubleCheckLazy(symbols, typeKey.type)

context(scope: IrBuilderWithScope)
internal fun IrExpression.suspendDoubleCheckLazy(
  symbols: Symbols,
  valueType: IrType,
): IrExpression =
  with(scope) {
    val companionObject =
      symbols.suspendDoubleCheckCompanionObject
        ?: reportCompilerBug(
          "SuspendDoubleCheck not found. Ensure the metro-runtime-coroutines dependency is on the classpath.",
        )
    val lazyFun =
      symbols.suspendDoubleCheckLazy
        ?: reportCompilerBug(
          "SuspendDoubleCheck.lazy not found. Ensure the metro-runtime-coroutines dependency is on the classpath.",
        )
    val suspendLazyType = symbols.metroSuspendLazy.typeWith(valueType)
    irInvoke(
      dispatchReceiver = irGetObject(companionObject),
      callee = lazyFun,
      typeHint = suspendLazyType,
      typeArgs = listOf(valueType),
      args = listOf(this@suspendDoubleCheckLazy),
    )
  }

context(scope: IrBuilderWithScope)
internal fun IrExpression.suspendDoubleCheck(symbols: Symbols, valueType: IrType): IrExpression =
  with(scope) {
    val companionObject =
      symbols.suspendDoubleCheckCompanionObject
        ?: reportCompilerBug(
          "SuspendDoubleCheck not found. Ensure the metro-runtime-coroutines dependency is on the classpath.",
        )
    val providerFun =
      symbols.suspendDoubleCheckProvider
        ?: reportCompilerBug(
          "SuspendDoubleCheck.provider not found. Ensure the metro-runtime-coroutines dependency is on the classpath.",
        )
    val suspendProviderType = symbols.metroSuspendProvider.typeWith(valueType)
    irInvoke(
      dispatchReceiver = irGetObject(companionObject),
      callee = providerFun,
      typeHint = suspendProviderType,
      typeArgs = listOf(valueType),
      args = listOf(this@suspendDoubleCheck),
    )
  }

context(context: IrMetroContext)
internal fun IrClass.singleAbstractFunction(): IrSimpleFunction {
  val functions = abstractFunctions().toList()
  return functions.singleOrError {
    buildString {
      append("Required a single abstract function for ")
      append(kotlinFqName)
      if (this@singleOrError.isEmpty()) {
        appendLine(" but found none.")
      } else {
        appendLine(" but found multiple:")
        this@singleOrError.joinTo(this, "\n") { function ->
          "- " +
            function.kotlinFqName.asString() +
            "\n  - " +
            function.computeJvmDescriptorIsh(includeReturnType = false)
        }
      }
    }
  }
}

internal fun IrSimpleFunction.isAbstractAndVisible(): Boolean {
  return modality == Modality.ABSTRACT &&
    body == null &&
    (visibility == DescriptorVisibilities.PUBLIC || visibility == DescriptorVisibilities.PROTECTED)
}

internal fun IrClass.abstractFunctions(): Sequence<IrSimpleFunction> {
  return functions.filter { it.isAbstractAndVisible() }
}

/**
 * Returns the single const boolean argument of this constructor call or null if...
 * - The number of arguments is not 1
 * - The argument is not a const boolean
 */
internal fun IrConstructorCall.getSingleConstBooleanArgumentOrNull(): Boolean? {
  return constArgumentOfTypeAt<Boolean>(0)
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.getConstBooleanArgumentOrNull(name: Name): Boolean? =
  (getAnnotationArgument(name) as IrConst?)?.value as Boolean?

context(context: IrAnnotationContext)
internal fun IrConstructorCall.replacesArgument() =
  (getAnnotationArgument(MetroIds.Names.replaces) ?: arguments.getOrNull(replacesArgumentIndex()))
    ?.expectAsOrNull<IrVararg>()

private fun IrConstructorCall.replacesArgumentIndex(): Int {
  // ContributesTo(scope, replaces) has two parameters. Binding-like Metro contribution annotations
  // have scope/binding/replaces. Prefer the name-based lookup above, but fall back to the stable
  // runtime constructor order for compiler versions that don't preserve value argument names in IR.
  return if (arguments.size > 2) 2 else 1
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.replacedClasses(): Set<IrClassReference> {
  return replacesArgument().toClassReferences()
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.subcomponentsArgument() =
  getAnnotationArgument(MetroIds.Names.subcomponents)?.expectAsOrNull<IrVararg>()

context(context: IrAnnotationContext)
internal fun IrConstructorCall.excludesArgument() =
  (getAnnotationArgument(MetroIds.Names.excludes) ?: getAnnotationArgument(MetroIds.Names.exclude))
    ?.expectAsOrNull<IrVararg>()

context(context: IrAnnotationContext)
internal fun IrConstructorCall.additionalScopesArgument() =
  getAnnotationArgument(MetroIds.Names.additionalScopes)?.expectAsOrNull<IrVararg>()

context(context: IrAnnotationContext)
internal fun IrConstructorCall.excludedClasses(): Set<IrClassReference> {
  return excludesArgument().toClassReferences()
}

internal fun Set<IrClassReference>.mapToClassIds(): Set<ClassId> {
  return mapToSet { it.classType.rawType().classIdOrFail }
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.additionalScopes(): Set<IrClassReference> {
  return classReferenceArrayArgument(MetroIds.Names.additionalScopes, fallbackIndex = 1).toSet()
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.includesArgument() =
  getAnnotationArgument(MetroIds.Names.includes)?.expectAsOrNull<IrVararg>()

context(context: IrAnnotationContext)
internal fun IrConstructorCall.includedClasses(): Set<IrClassReference> {
  return includesArgument().toClassReferences()
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.bindingContainersArgument() =
  getAnnotationArgument(MetroIds.Names.bindingContainers)?.expectAsOrNull<IrVararg>()

context(context: IrAnnotationContext)
internal fun IrConstructorCall.modulesArgument() =
  getAnnotationArgument(MetroIds.Names.modules)?.expectAsOrNull<IrVararg>()

context(context: IrAnnotationContext)
internal fun IrConstructorCall.bindingContainerClasses(
  includeModulesArg: Boolean,
): Set<IrClassReference> {
  // Check both
  val argument =
    bindingContainersArgument() ?: if (includeModulesArg) modulesArgument() else return emptySet()
  return argument.toClassReferences()
}

internal fun IrVararg?.toClassReferences(): Set<IrClassReference> {
  return this?.elements?.filterIsInstance<IrClassReference>()?.toSet().orEmpty()
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.requireScope(): ClassId {
  return scopeOrNull() ?: reportCompilerBug("No scope found for ${dumpKotlinLike()}")
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.scopeOrNull(): ClassId? {
  return scopeClassOrNull()?.classIdOrFail
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.scopeClassOrNull(): IrClass? {
  return classReferenceArgument(MetroIds.Names.scope, fallbackIndex = 0)?.classType?.rawTypeOrNull()
}

context(context: IrMetroContext)
internal fun IrClass.originClassId(): ClassId? {
  return annotationsIn(context.metroSymbols.classIds.originAnnotations)
    .firstOrNull()
    ?.originOrNull()
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.originOrNull(): ClassId? {
  return originClassOrNull()?.classIdOrFail
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.originClassOrNull(): IrClass? {
  return classReferenceArgument(StandardNames.DEFAULT_VALUE_PARAMETER, fallbackIndex = 0)
    ?.classType
    ?.rawTypeOrNull()
}

/** Reads the `context` argument of an `@Origin` annotation, or `null` if unset. */
context(context: IrAnnotationContext)
internal fun IrConstructorCall.originContextOrNull(): String? {
  return (getAnnotationArgument(MetroIds.Names.context) as? IrConst)?.value as? String
}

internal fun IrBuilderWithScope.kClassReference(symbol: IrClassSymbol): IrClassReference {
  val classType = symbol.starProjectedType
  return IrClassReferenceImpl(
    startOffset,
    endOffset,
    // KClass<T>
    context.irBuiltIns.kClassClass.typeWith(classType),
    symbol,
    // T
    classType,
  )
}

internal fun Collection<IrElement?>.joinToKotlinLike(separator: String = "\n"): String {
  return joinToString(separator = separator) { it?.dumpKotlinLike() ?: "<null element>" }
}

internal fun Sequence<IrElement?>.joinToKotlinLike(separator: String = "\n"): String {
  return joinToString(separator = separator) { it?.dumpKotlinLike() ?: "<null element>" }
}

internal val IrDeclarationParent.isExternalParent: Boolean
  get() = this is AbstractFir2IrLazyDeclaration<*> || this is IrExternalPackageFragment

/**
 * An [irBlockBody] with a single [expression]. This is useful because [irExprBody] is not
 * serializable in IR and cannot be used in some places like function bodies. This replicates that
 * ease of use.
 */
internal fun IrBuilderWithScope.irExprBodySafe(
  expression: IrExpression,
  symbol: IrSymbol = scope.scopeOwnerSymbol,
) = context.createIrBuilder(symbol).irBlockBody { +irReturn(expression) }

context(context: IrPluginContext)
internal fun IrFunction.buildBlockBody(blockBody: IrBlockBodyBuilder.() -> Unit) {
  body = context.createIrBuilder(symbol).irBlockBody(body = blockBody)
}

internal fun IrType.render(
  short: Boolean,
  includeAnnotations: Boolean = false,
  useRelativeClassNames: Boolean = false,
): String {
  return buildString { renderTo(this, short, includeAnnotations, useRelativeClassNames) }
}

internal fun IrTypeArgument.render(
  short: Boolean,
  includeAnnotations: Boolean = false,
  useRelativeClassNames: Boolean = false,
): String {
  return buildString {
    renderTo(this, short, includeAnnotations, useRelativeClassNames)
  }
}

internal fun IrTypeArgument.renderTo(
  appendable: Appendable,
  short: Boolean,
  includeAnnotations: Boolean = false,
  useRelativeClassNames: Boolean = false,
) {
  when (this) {
    is IrStarProjection -> appendable.append("*")
    is IrTypeProjection ->
      type.renderTo(appendable, short, includeAnnotations, useRelativeClassNames)
  }
}

internal fun IrType.renderTo(
  appendable: Appendable,
  short: Boolean,
  includeAnnotations: Boolean = false,
  useRelativeClassNames: Boolean = false,
) {
  val type = this
  if (includeAnnotations && type.annotations.isNotEmpty()) {
    type.annotations.joinTo(appendable, separator = " ", postfix = " ") {
      it.renderAnnotation(short, useRelativeClassNames = useRelativeClassNames)
    }
  }
  when (type) {
    is IrDynamicType -> appendable.append("dynamic")
    is IrErrorType -> {
      // TODO IrErrorType.symbol?
      appendable.append("<error>")
    }

    is IrSimpleType -> {
      val name =
        when (val classifier = type.classifier) {
          is IrClassSymbol ->
            when {
              !short -> classifier.owner.kotlinFqName.asString()
              useRelativeClassNames ->
                classifier.owner.classId?.relativeClassName?.asString()
                  ?: classifier.owner.name.asString()
              else -> classifier.owner.name.asString()
            }

          is IrScriptSymbol ->
            reportCompilerBug("No simple name for script symbol: ${type.dumpKotlinLike()}")

          is IrTypeParameterSymbol -> {
            classifier.owner.name.asString()
          }
        }
      appendable.append(name)
      if (type.arguments.isNotEmpty()) {
        var first = true
        appendable.append('<')
        for (typeArg in type.arguments) {
          if (first) {
            first = false
          } else {
            appendable.append(", ")
          }
          when (typeArg) {
            is IrStarProjection -> appendable.append("*")
            is IrTypeProjection -> {
              when (typeArg.variance) {
                INVARIANT -> {
                  // do nothing
                }

                IN_VARIANCE -> appendable.append("in ")
                OUT_VARIANCE -> appendable.append("out ")
              }
              typeArg.type.renderTo(
                appendable,
                short,
                useRelativeClassNames = useRelativeClassNames,
              )
            }
          }
        }
        appendable.append('>')
      }
    }
  }
  if (type.isMarkedNullable()) {
    appendable.append("?")
  }
}

/**
 * Canonicalizes an [IrType].
 * - If it's seen as a flexible nullable type from java, assume not null here
 * - If it's a flexible mutable type from java, patch to immutable if [patchMutableCollections] is
 *   true
 * - Remove annotations
 */
internal fun IrType.canonicalize(
  patchMutableCollections: Boolean,
  context: IrMetroContext?,
): IrType {
  return type
    .letIf(type.isWithFlexibleNullability()) {
      // Java types may be "Flexible" nullable types, assume not null here
      type.makeNotNull()
    }
    .letIf(patchMutableCollections) {
      context?.let { metroContext ->
        context(metroContext) { (it as? IrSimpleType)?.patchMutableCollections() }
      } ?: it
    }
    .removeAnnotations()
    .let {
      if (it is IrSimpleType && it.arguments.isNotEmpty()) {
        // Canonicalize the args too
        it.classifier
          .typeWithArguments(
            // Defensive copy since kotlinc trims these without copies
            it.arguments.toList().map { arg ->
              when (arg) {
                is IrStarProjection -> arg
                is IrTypeProjection -> {
                  makeTypeProjection(
                    arg.type.canonicalize(patchMutableCollections, context),
                    arg.variance,
                  )
                }
              }
            },
          )
          // Preserve nullability
          .mergeNullability(it)
      } else {
        it
      }
    }
}

/**
 * Sources from Java will have FlexibleMutability up to `MutableSet` or `MutableMap` types, so we
 * patch them here.
 */
context(context: IrMetroContext)
internal fun IrSimpleType.patchMutableCollections(): IrSimpleType {
  return if (type.hasAnnotation(StandardClassIds.Annotations.FlexibleMutability)) {
    val classifier = type.classifierOrNull
    val fixedType =
      when (classifier) {
        context.irBuiltIns.mutableSetClass -> context.irBuiltIns.setClass
        context.irBuiltIns.mutableMapClass -> context.irBuiltIns.mapClass
        else ->
          reportCompilerBug(
            "Unexpected multibinds collection type: ${type.render(short = false, includeAnnotations = true)}",
          )
      }
    fixedType.typeWithArguments(type.requireSimpleType().arguments)
  } else {
    this
  }
}

context(context: IrAnnotationContext)
internal val IrProperty.allAnnotations: List<IrConstructorCall>
  get() {
    return buildList {
      addAll(annotationsCompat())
      getter?.let { addAll(it.annotationsCompat()) }
      setter?.let { addAll(it.annotationsCompat()) }
      backingField?.let { addAll(it.annotationsCompat()) }
    }
      .distinct()
  }

context(context: IrMetroContext)
internal fun metroAnnotationsOf(
  ir: IrAnnotationContainer,
  kinds: Set<MetroAnnotations.Kind> = MetroAnnotations.ALL_KINDS,
) = ir.metroAnnotations(context.metroSymbols.classIds, kinds)

internal fun IrClass.requireSimpleFunction(name: String) =
  getSimpleFunction(name)
    ?: reportCompilerBug(
      "No function $name in class $classId. Available: ${functions.joinToString { it.name.asString() }}",
    )

/**
 * Finds a static-ish helper named [name] in this static-ish declaration container. Companion-block
 * helpers share their class with instance members, like a factory's `invoke()` override. A provider
 * named `invoke` gets a helper with that same name.
 */
internal fun IrClass.requireStaticIshFunction(name: String): IrSimpleFunction {
  return simpleFunctions().firstOrNull { it.isStaticIsh && it.name.asString() == name }
    ?: reportCompilerBug(
      "No static-ish function $name in class $classId. Available: ${functions.joinToString { it.name.asString() }}",
    )
}

/**
 * Returns the generated `factory()` accessor for [factoryClass] in a graph's companion object.
 *
 * Users can declare their own `factory` overloads in the companion, so this uses
 * [graphFactoryGetterOrNull] to match the no-arg signature. It doesn't check the origin because
 * graphs from other modules have stub origins.
 */
internal fun IrClass.requireGraphFactoryAccessor(factoryClass: IrClass): IrSimpleFunction =
  graphFactoryGetterOrNull(factoryClass)
    ?: reportCompilerBug(
      "No factory() function in class $classId. Available: ${functions.joinToString { it.name.asString() }}",
    )

internal fun IrClass.declarationMirrorFunctionOrNull(): IrSimpleFunction? {
  val declaration =
    declarations.filterIsInstance<IrDeclarationWithName>().singleOrNull {
      it.name == MetroIds.Names.declarationMirror
    } ?: return null
  return when (declaration) {
    is IrProperty ->
      declaration.getter
        ?: reportCompilerBug("Declaration mirror property in class $classId has no getter.")
    is IrSimpleFunction -> declaration
    else ->
      reportCompilerBug(
        "Declaration mirror in class $classId is neither a property nor a function: $declaration",
      )
  }
}

internal fun IrClass.requireDeclarationMirrorFunction(): IrSimpleFunction {
  return declarationMirrorFunctionOrNull()
    ?: reportCompilerBug("No declaration mirror found in class $classId.")
}

internal fun IrClassSymbol.requireSimpleFunction(name: String) =
  getSimpleFunction(name)
    ?: reportCompilerBug(
      "No function $name in class ${owner.classId}. Available: ${functions.joinToString { it.owner.name.asString() }}",
    )

internal fun IrClass.requireNestedClass(name: Name): IrClass {
  return nestedClassOrNull(name)
    ?: reportCompilerBug(
      "No nested class $name in $classId. Found ${nestedClasses.map { it.name }}",
    )
}

internal fun IrClass.requireNestedClass(origin: IrDeclarationOrigin): IrClass {
  return nestedClassOrNull(origin)
    ?: reportCompilerBug(
      "No nested class with origin '$origin' in $classId. Found ${nestedClasses.map { it.name }}",
    )
}

internal fun IrClass.nestedClassOrNull(name: Name): IrClass? {
  return nestedClasses.firstOrNull { it.name == name }
}

internal fun IrClass.nestedClassOrNull(origin: IrDeclarationOrigin): IrClass? {
  return nestedClasses.firstOrNull { it.origin == origin }
}

internal fun <T : IrOverridableDeclaration<*>> T.resolveOverriddenTypeIfAny(): T {
  @Suppress("UNCHECKED_CAST")
  return overriddenSymbols.singleOrNull()?.owner as? T? ?: this
}

context(_: IrAnnotationContext)
internal fun IrOverridableDeclaration<*>.finalizeFakeOverride(
  dispatchReceiverParameter: IrValueParameter,
) {
  check(isFakeOverride) { "Function $name is not a fake override!" }
  isFakeOverride = false
  origin = Origins.FirstParty.DEFINED
  modality = Modality.FINAL
  if (this is IrSimpleFunction) {
    setDispatchReceiver(
      dispatchReceiverParameter.copyTo(this, type = dispatchReceiverParameter.type),
    )
  } else if (this is IrProperty) {
    this.getter?.finalizeFakeOverride(dispatchReceiverParameter)
    this.setter?.finalizeFakeOverride(dispatchReceiverParameter)
  }
}

// TODO is there a faster way to do this use case?
internal fun <S> IrOverridableDeclaration<S>.overriddenSymbolsSequence(): Sequence<S>
  where S : IrSymbol {
  return sequence { yieldAll(overriddenSymbolsSequence(mutableSetOf())) }
}

private fun <S> IrOverridableDeclaration<S>.overriddenSymbolsSequence(
  visited: MutableSet<S>,
): Sequence<S> where S : IrSymbol {
  return sequence {
    for (overridden in overriddenSymbols) {
      if (!visited.add(overridden)) {
        continue
      }

      yield(overridden)
      val owner = overridden.owner
      if (owner is IrOverridableDeclaration<*>) {
        @Suppress("UNCHECKED_CAST")
        yieldAll((owner as IrOverridableDeclaration<S>).overriddenSymbolsSequence(visited))
      }
    }
  }
}

context(context: IrMetroContext)
internal fun IrFunction.stubExpressionBody(message: String = "Never called"): IrBlockBody {
  return context.createIrBuilder(symbol).run { irExprBodySafe(stubExpression(message)) }
}

context(context: IrMetroContext)
internal fun IrBuilderWithScope.stubExpression(
  message: String = "Never called",
): IrMemberAccessExpression<*> {
  return irInvoke(
    callee = context.metroSymbols.stdlibErrorFunction,
    args = listOf(irString(message)),
  )
}

context(context: IrPluginContext, annotations: IrAnnotationContext)
internal fun buildAnnotation(
  symbol: IrSymbol,
  callee: IrConstructorSymbol,
  body: IrBuilderWithScope.(IrConstructorCall) -> Unit = {},
): IrConstructorCall {
  return context.createIrBuilder(symbol).run {
    with(annotations.compatContext) {
      irAnnotationCompat(callee = callee, typeArguments = emptyList()).also { body(it) }
    }
  }
}

context(context: IrAnnotationContext)
internal fun IrAnnotationContainer.addAnnotationCompat(annotation: IrConstructorCall) {
  with(context.compatContext) { this@addAnnotationCompat.addAnnotationCompat(annotation) }
}

context(context: IrMetroContext)
internal fun IrAnnotationContainer.addAnnotationsCompat(annotations: List<IrConstructorCall>) {
  with(context.compatContext) { this@addAnnotationsCompat.addAnnotationsCompat(annotations) }
}

context(context: IrMetroContext)
internal fun IrAnnotationContainer.replaceAnnotationsCompat(annotations: List<IrConstructorCall>) {
  with(context.compatContext) {
    this@replaceAnnotationsCompat.replaceAnnotationsCompat(annotations)
  }
}

/**
 * Adds `@HiddenFromObjC` to [function] if the annotation is available (K/N only).
 *
 * We do this because there's a bunch of places where K/N linking breaks on generated symbols.
 *
 * https://github.com/ZacSweers/metro/issues/2137
 */
context(context: IrMetroContext)
internal fun addHiddenFromObjCAnnotation(function: IrFunction) {
  val ctor = context.metroSymbols.hiddenFromObjCAnnotationConstructor ?: return
  function.addAnnotationCompat(buildAnnotation(function.symbol, ctor))
}

context(context: IrMetroContext)
internal fun IrClass.addDeprecatedHiddenAnnotation() {
  addAnnotationCompat(
    buildAnnotation(symbol, context.metroSymbols.deprecatedAnnotationConstructor) { annotation ->
      annotation.arguments[0] = irString("This synthesized declaration should not be used directly")
      annotation.arguments[2] =
        IrGetEnumValueImpl(
          SYNTHETIC_OFFSET,
          SYNTHETIC_OFFSET,
          context.metroSymbols.deprecationLevel.defaultType,
          context.metroSymbols.hiddenDeprecationLevel,
        )
    },
  )
}

context(context: IrMetroContext)
internal fun IrClass.addMetroImplMarkerAnnotation() {
  addAnnotationCompat(buildAnnotation(symbol, context.metroSymbols.metroImplMarkerConstructor))
}

/**
 * Adds `@JvmStatic` and `@JsStatic` to [function] when [MetroOptions.generateStaticAnnotations] is
 * enabled and the annotations are available on the current classpath.
 *
 * Receiverless class functions are already static. In compatibility mode, the receiverless bridge
 * is the static entry point. A static companion helper would clash with it on the JVM.
 */
context(context: IrMetroContext)
internal fun addStaticAnnotations(function: IrFunction) {
  if (!context.options.generateStaticAnnotations) {
    return
  }
  val owner = function.parent as? IrClass
  if (owner?.isCompanion == true && context.options.companionMode.addsStaticHelperBridges) {
    return
  }
  val isReceiverlessClassFunction =
    owner?.isObject == false && function.dispatchReceiverParameter == null
  if (isReceiverlessClassFunction) {
    return
  }
  context.metroSymbols.jvmStaticAnnotationConstructor?.let { ctor ->
    function.addAnnotationCompat(buildAnnotation(function.symbol, ctor))
  }
  context.metroSymbols.jsStaticAnnotationConstructor?.let { ctor ->
    function.addAnnotationCompat(buildAnnotation(function.symbol, ctor))
  }
}

internal val IrClass.metroGraphOrFail: IrClass
  get() = metroGraphOrNull ?: reportCompilerBug("No generated MetroGraph found: $classId")

internal val IrClass.metroGraphOrNull: IrClass?
  get() {
    return if (isExternalParent) {
      if (hasAnnotation(MetroIds.ClassIds.metroImplMarker)) {
        this
      } else {
        nestedClasses.firstOrNull { it.hasAnnotation(MetroIds.ClassIds.metroImplMarker) }
      }
    } else {
      if (origin.isGraphImpl) {
        this
      } else {
        nestedClassOrNull(Origins.GraphImplClassDeclaration)
      }
    }
  }

internal val IrClass.sourceGraphIfMetroGraph: IrClass
  get() {
    val isGeneratedGraph =
      if (isExternalParent) {
        hasAnnotation(MetroIds.ClassIds.metroImplMarker)
      } else {
        origin.isGraphImpl
      }
    return if (isGeneratedGraph) {
      // Filter out Any which is always added as the first supertype for classes
      // Previously we didn't need to filter Any when these were inner classes,
      // but now we do!
      superTypes.filterNot { it.isAny() }.firstOrNull()?.rawTypeOrNull()
        ?: reportCompilerBug("No super type found for $kotlinFqName")
    } else {
      this
    }
  }

internal val IrFunction.extensionReceiverParameterCompat: IrValueParameter?
  get() {
    return parameters.firstOrNull { it.kind == IrParameterKind.ExtensionReceiver }
  }

internal fun IrFunction.setExtensionReceiver(value: IrValueParameter?) {
  setReceiverParameter(IrParameterKind.ExtensionReceiver, value)
}

internal fun IrFunction.setDispatchReceiver(value: IrValueParameter?) {
  setReceiverParameter(IrParameterKind.DispatchReceiver, value)
}

@OptIn(DelicateIrParameterIndexSetter::class, DeprecatedForRemovalCompilerApi::class)
private fun IrFunction.setReceiverParameter(kind: IrParameterKind, value: IrValueParameter?) {
  val parameters = parameters.toMutableList()

  var index = parameters.indexOfFirst { it.kind == kind }
  var reindexSubsequent = false
  if (index >= 0) {
    val old = parameters[index]
    old.indexInParameters = -1

    if (value != null) {
      parameters[index] = value
    } else {
      parameters.removeAt(index)
      reindexSubsequent = true
    }
  } else {
    if (value != null) {
      index = parameters.indexOfLast { it.kind < kind } + 1
      parameters.add(index, value)
      reindexSubsequent = true
    } else {
      // nothing
    }
  }

  if (value != null) {
    value.indexInParameters = index
    value.kind = kind
  }

  if (reindexSubsequent) {
    for (i in index..<parameters.size) {
      parameters[i].indexInParameters = i
    }
  }
  this.parameters = parameters
}

internal val IrFunction.contextParameters: List<IrValueParameter>
  get() {
    return parameters.filter { it.kind == IrParameterKind.Context }
  }

internal val IrFunction.regularParameters: List<IrValueParameter>
  get() {
    return parameters.filter { it.kind == IrParameterKind.Regular }
  }

internal fun IrFunction.isCompilerIntrinsicOrAny(
  irBuiltIns: IrBuiltIns,
  isDataClass: Boolean,
): Boolean {
  return isEqualsOnAny(irBuiltIns) ||
    isHashCodeOnAny() ||
    isToStringOnAny() ||
    isComponentOperator ||
    (isDataClass && isNamedCopy)
}

internal fun IrFunction.isEqualsOnAny(irBuiltIns: IrBuiltIns): Boolean {
  return name == StandardNames.EQUALS_NAME &&
    hasShape(
      dispatchReceiver = true,
      regularParameters = 1,
      parameterTypes = listOf(null, irBuiltIns.anyNType),
    )
}

internal fun IrFunction.isHashCodeOnAny(): Boolean {
  return name == StandardNames.HASHCODE_NAME &&
    hasShape(dispatchReceiver = true, regularParameters = 0)
}

internal fun IrFunction.isToStringOnAny(): Boolean {
  return name == StandardNames.TO_STRING_NAME &&
    hasShape(dispatchReceiver = true, regularParameters = 0)
}

internal val IrFunction.isNamedCopy: Boolean
  get() = name == StandardNames.DATA_CLASS_COPY

private val COMPONENT_FUNCTION_REGEX = Regex(StandardNames.DATA_CLASS_COMPONENT_PREFIX + "[0-9]*")

// private fun isComponentNMethod(method: CallableMemberDescriptor): Boolean {
//    if ((method as? FunctionDescriptor)?.isOperator != true) return false
//    val parent = method.containingDeclaration
//    if (parent is ClassDescriptor && parent.isData &&
// DataClassResolver.isComponentLike(method.name)) {
//        // componentN method of data class.
//        return true
//    }
//    return false
// }
internal val IrFunction.isComponentOperator: Boolean
  get() {
    return this is IrSimpleFunction &&
      isOperator &&
      COMPONENT_FUNCTION_REGEX.matches(name.asString()) &&
      hasShape(dispatchReceiver = true, regularParameters = 0)
  }

internal val NOOP_TYPE_REMAPPER =
  object : TypeRemapper {
    override fun enterScope(irTypeParametersContainer: IrTypeParametersContainer) {}

    override fun leaveScope() {}

    override fun remapType(type: IrType): IrType {
      return type
    }
  }

internal fun IrTypeParametersContainer.buildSubstitutionMapFor(
  type: IrType,
): Map<IrTypeParameterSymbol, IrType> {
  return if (type is IrSimpleType && type.arguments.isNotEmpty()) {
    buildMap {
      typeParameters.zip(type.arguments).forEach { [param, arg] ->
        when (arg) {
          is IrTypeProjection -> put(param.symbol, arg.type)
          else -> {}
        }
      }
    }
  } else {
    emptyMap()
  }
}

internal fun IrTypeParametersContainer.typeRemapperFor(type: IrType): TypeRemapper {
  return if (this is IrClass) {
    deepRemapperFor(type)
  } else {
    // TODO can we consolidate function logic?
    val substitutionMap = buildSubstitutionMapFor(type)
    typeRemapperFor(substitutionMap)
  }
}

internal fun typeRemapperFor(substitutionMap: Map<IrTypeParameterSymbol, IrType>): TypeRemapper {
  val remapper =
    object : TypeRemapper {
      override fun enterScope(irTypeParametersContainer: IrTypeParametersContainer) {}

      override fun leaveScope() {}

      override fun remapType(type: IrType): IrType {
        return when (type) {
          is IrSimpleType -> {
            val classifier = type.classifier
            if (classifier is IrTypeParameterSymbol) {
              substitutionMap[classifier]?.let { substitutedType ->
                if (substitutedType is IrSimpleType && substitutedType.classifier == classifier) {
                  return type
                }
                // Preserve nullability
                when (val remapped = remapType(substitutedType)) {
                  // Java type args always come with @FlexibleNullability, which we choose to
                  // interpret as strictly not null
                  is IrSimpleType if (!type.isWithFlexibleNullability()) -> {
                    remapped.mergeNullability(type)
                  }

                  else -> remapped
                }
              } ?: type
            } else if (type.arguments.isEmpty()) {
              type
            } else {
              val newArguments =
                type.arguments.map { arg ->
                  when (arg) {
                    is IrTypeProjection -> makeTypeProjection(remapType(arg.type), arg.variance)
                    else -> arg
                  }
                }
              type.buildSimpleType { arguments = newArguments }
            }
          }

          else -> type
        }
      }
    }

  return remapper
}

internal fun typeRemapperFor(
  concreteTypes: List<IrType>,
  vararg typeParameterOwners: IrTypeParametersContainer,
): TypeRemapper {
  if (concreteTypes.isEmpty()) return NOOP_TYPE_REMAPPER

  return typeRemapperFor(
    buildMap {
      // Extensions copy their parent's parameters in order. Inherited bindings can still
      // reference any ancestor's copy when we emit a shard or a switching provider.
      fun addOwner(owner: IrTypeParametersContainer) {
        owner.typeParameters.zip(concreteTypes).forEach { [parameter, concreteType] ->
          put(parameter.symbol, concreteType)
        }

        (owner as? IrClass)?.generatedGraphExtensionData?.parentGraph?.let(::addOwner)
      }

      typeParameterOwners.forEach(::addOwner)
    },
  )
}

/**
 * Returns a (possibly new) [IrSimpleFunction] with any generic parameters and return type
 * substituted appropriately as they would be materialized in the [subtype].
 */
context(_: IrAnnotationContext)
internal fun IrSimpleFunction.asMemberOf(subtype: IrType): IrSimpleFunction {
  // Should be caught in FIR
  check(typeParameters.isEmpty()) { "Generic functions are not supported: ${dumpKotlinLike()}" }

  val containingClass =
    parent as? IrClass ?: throw IllegalArgumentException("Function must be declared in a class")

  // If the containingClass has no type parameters, nothing to substitute
  if (containingClass.typeParameters.isEmpty()) {
    return this
  }

  val remapper = containingClass.deepRemapperFor(subtype)

  // Apply transformation if needed
  return if (remapper === NOOP_TYPE_REMAPPER) {
    this
  } else {
    deepCopyWithSymbols(initialParent = parent).apply {
      this.parent = this@asMemberOf.parent
      remapTypes(remapper)
    }
  }
}

/** Reads first-party contribution priority, or Anvil's numeric rank when interoperability is on. */
context(context: IrMetroContext)
internal fun IrConstructorCall.priority(): Int {
  val priority = (getAnnotationArgument(MetroIds.Names.priority) as? IrConst)?.value as? Int
  if (priority != null) return priority

  if (!context.options.enableDaggerAnvilInterop) return Int.MIN_VALUE

  return (getAnnotationArgument(MetroIds.Names.rank) as? IrConst)?.value as? Int ?: Int.MIN_VALUE
}

context(context: IrMetroContext)
internal fun IrProperty?.qualifierAnnotation(): IrAnnotation? {
  if (this == null) {
    return null
  }
  return allAnnotations
    .annotationsAnnotatedWith(context.metroSymbols.qualifierAnnotations)
    .singleOrNull()
    ?.let(context::createIrAnnotation)
}

context(context: IrMetroContext)
internal fun IrAnnotationContainer?.qualifierAnnotation() =
  annotationsAnnotatedWith(context.metroSymbols.qualifierAnnotations)
    .singleOrNull()
    ?.takeIf {
      // Guice's `@Assisted` annoyingly annotates itself as a qualifier too, so we catch that here
      it.annotationClass.classId != MetroIds.ClassIds.guiceAssisted
    }
    ?.let(context::createIrAnnotation)

context(context: IrMetroContext)
internal fun IrAnnotationContainer?.scopeAnnotations() =
  annotationsAnnotatedWith(context.metroSymbols.scopeAnnotations)
    .mapToSet(context::createIrAnnotation)

/** Returns the `@MapKey` annotation itself, not any annotations annotated _with_ `@MapKey`. */
context(context: IrMetroContext)
internal fun IrAnnotationContainer.explicitMapKeyAnnotation() =
  annotationsIn(context.metroSymbols.mapKeyAnnotations)
    .singleOrNull()
    ?.let(context::createIrAnnotation)

context(context: IrMetroContext)
internal fun IrAnnotationContainer.mapKeyAnnotation() =
  annotationsAnnotatedWith(context.metroSymbols.mapKeyAnnotations)
    .singleOrNull()
    ?.let(context::createIrAnnotation)

context(context: IrAnnotationContext)
private fun IrAnnotationContainer?.annotationsAnnotatedWith(
  annotationsToLookFor: Collection<ClassId>,
): Set<IrConstructorCall> {
  if (this == null) return emptySet()
  return annotations.annotationsAnnotatedWith(annotationsToLookFor)
}

context(context: IrAnnotationContext)
private fun List<IrConstructorCall>?.annotationsAnnotatedWith(
  annotationsToLookFor: Collection<ClassId>,
): Set<IrConstructorCall> {
  if (this == null) return emptySet()
  return filterToSet {
    it.type.classOrNull?.owner?.isAnnotatedWithAny(annotationsToLookFor) == true
  }
}

/**
 * Patches the qualifier annotation on an [IrValueParameter] to match the correct one.
 *
 * This is used to work around https://github.com/ZacSweers/metro/issues/1556 where klib
 * deserialization can produce incorrect qualifier annotations on parameters.
 */
context(context: IrMetroContext)
internal fun patchQualifierAnnotation(
  parameter: IrValueParameter,
  correctQualifier: IrConstructorCall?,
) {
  // Remove any existing qualifier annotations
  val annotationsToRemove =
    parameter.annotationsAnnotatedWith(context.metroSymbols.classIds.qualifierAnnotations).toSet()
  parameter.replaceAnnotationsCompat(parameter.annotationsCompat() - annotationsToRemove)
  // Add the correct qualifier if present
  correctQualifier?.let { parameter.addAnnotationCompat(it) }
}

/**
 * Checks and optionally patches mismatches between signature-carrier parameters and their
 * corresponding generated function parameters.
 *
 * This is used to work around https://github.com/ZacSweers/metro/issues/1556 where klib
 * deserialization can produce incorrect qualifier annotations on parameters.
 *
 * @param factoryClass the factory class whose primary constructor may need patching
 * @param helperOwner the class containing the create/newInstance functions
 * @param newInstanceFunctionName the name of the newInstance function to look up
 * @param signatureParams the parameters from the signature carrier to compare against
 * @param reportingFunction the function to report diagnostics on (for error messages)
 * @param primaryConstructorParamOffset offset when indexing into primary constructor params
 * @param signatureTypeParameters the type parameters that [signatureParams] mention, in the same
 *   order as the `create()` function's. Each `create()` type parameter is compared as its
 *   counterpart here. Generic providers need this because each function owns its own copies.
 * @param extractParams function to extract the list of [Parameter]s from a function
 * @return true if there was an unpatched mismatch, false otherwise
 */
context(context: IrMetroContext)
internal fun checkSignatureCarrierParamMismatches(
  factoryClass: IrClass,
  helperOwner: IrClass,
  newInstanceFunctionName: String,
  signatureFunction: IrSimpleFunction,
  signatureParams: () -> List<Parameter>,
  reportingFunction: IrFunction?,
  primaryConstructorParamOffset: Int,
  signatureTypeParameters: () -> List<IrTypeParameter> = { emptyList() },
  extractParams: (IrFunction) -> List<Parameter>,
): Boolean {
  if (!factoryClass.shouldCheckSignatureCarrierParamMismatches()) return false

  val newInstanceFunction by irLazy {
    helperOwner.requireStaticIshFunction(newInstanceFunctionName)
  }
  val newInstanceFunctionParams by irLazy { extractParams(newInstanceFunction) }

  val createFunction = helperOwner.requireStaticIshFunction(MetroIds.StringNames.CREATE)
  val createFunctionParams = extractParams(createFunction)

  val typeParameterPairs = createFunction.typeParameters.zip(signatureTypeParameters())
  val createTypeParameterRemapper =
    if (typeParameterPairs.isEmpty()) {
      NOOP_TYPE_REMAPPER
    } else {
      typeRemapperFor(
        typeParameterPairs.associate { [create, signature] ->
          create.symbol to signature.defaultType
        },
      )
    }

  var hadUnpatchedMismatch = false
  for ((i = index, signatureParameter = value) in signatureParams().withIndex()) {
    val createP = createFunctionParams[i]
    val createTypeKey =
      if (createTypeParameterRemapper === NOOP_TYPE_REMAPPER) {
        createP.typeKey
      } else {
        createP.typeKey.remapTypes(createTypeParameterRemapper)
      }
    if (createTypeKey != signatureParameter.typeKey) {
      reportSignatureCarrierParamMismatch(
        reportingFunction ?: signatureFunction,
        signatureParameter,
        createP,
      )

      if (context.options.patchKlibParams) {
        val correctQualifier = signatureParameter.contextualTypeKey.typeKey.qualifier?.ir
        patchQualifierAnnotation(createFunctionParams[i].asValueParameter, correctQualifier)
        patchQualifierAnnotation(newInstanceFunctionParams[i].asValueParameter, correctQualifier)
        factoryClass.primaryConstructor
          ?.parameters()
          ?.regularParameters
          ?.getOrNull(i + primaryConstructorParamOffset)
          ?.asValueParameter
          ?.let { patchQualifierAnnotation(it, correctQualifier) }
      } else {
        hadUnpatchedMismatch = true
      }
    }
  }
  return hadUnpatchedMismatch
}

context(context: IrMetroContext)
internal fun IrDeclarationParent.shouldCheckSignatureCarrierParamMismatches(): Boolean {
  return isExternalParent &&
    shouldCheckSignatureCarrierParamMismatches(context.options, context.platform) {
      context.languageVersionSettings.supportsFeature(LanguageFeature.AnnotationsInMetadata)
    }
}

internal inline fun shouldCheckSignatureCarrierParamMismatches(
  options: MetroOptions,
  platform: TargetPlatform?,
  annotationsInMetadataEnabled: () -> Boolean,
): Boolean {
  return options.enableKlibParamsCheck &&
    // Only on klib platforms by default
    (platform.usesKlib() ||
      // Enabled on JVM IFF the AnnotationsInMetadata flag is enabled
      (platform.isJvm() && annotationsInMetadataEnabled()))
}

internal fun TargetPlatform?.usesKlib(): Boolean {
  return this != null && (isNative() || isWasm() || isJs())
}

internal fun TargetPlatform?.supportsTracing(): Boolean {
  return this == null || isJvm()
}

context(context: IrMetroContext)
private fun reportSignatureCarrierParamMismatch(
  function: IrFunction?,
  signatureParameter: Parameter,
  createParameter: Parameter,
): Unit =
  with(context) {
    val diagnostic =
      if (options.patchKlibParams) {
        metroDiagnostics.KNOWN_KOTLINC_BUG_WARNING
      } else {
        metroDiagnostics.KNOWN_KOTLINC_BUG_ERROR
      }

    val message = buildString {
      appendLine("Signature carrier/create function parameter type mismatch:")
      appendLine("  - Source:                  ${function?.kotlinFqName?.asString()}")
      appendLine(
        "  - Signature carrier param: ${signatureParameter.typeKey.renderDiagnostic(short = false)}",
      )
      appendLine(
        "  - create() param:          ${createParameter.typeKey.renderDiagnostic(short = false)}",
      )
      appendLine()
      appendLine(
        "This is a known bug in the Kotlin compiler, follow https://github.com/ZacSweers/metro/issues/1556",
      )
    }

    reportCompat(function, diagnostic, message)
  }

context(context: IrMetroContext)
internal fun IrClass.findInjectableConstructor(onlyUsePrimaryConstructor: Boolean): IrConstructor? {
  if (kind != ClassKind.CLASS) {
    // No constructor for this one but can be annotated with Contributes*
    return null
  } else if (modality != Modality.FINAL && modality != Modality.OPEN) {
    return null
  }

  // FIR uses the full set of inject-like annotations. Narrower lookups select independently.
  if (!onlyUsePrimaryConstructor && !context.options.generateClassesInIr) {
    val selected = firInjectedConstructor
    if (selected != null) {
      constructors
        .firstOrNull { selected.matches(it) }
        ?.let {
          return it
        }
    }
  }

  return findInjectableConstructor(
    onlyUsePrimaryConstructor,
    if (onlyUsePrimaryConstructor) {
      context.metroSymbols.classIds.allInjectAnnotations
    } else {
      context.metroSymbols.classIds.injectLikeAnnotations
    },
  )
}

context(context: IrAnnotationContext)
internal fun IrClass.findInjectableConstructor(
  onlyUsePrimaryConstructor: Boolean,
  injectAnnotations: Set<ClassId>,
): IrConstructor? {
  val isClassAnnotatedInject by irLazy { isAnnotatedWithAny(injectAnnotations) }
  return if (onlyUsePrimaryConstructor && isClassAnnotatedInject) {
    primaryConstructor
  } else {
    // Always check for an annotated constructor first even if the annotated. Otherwise something
    // annotated with `@Contributes*` with contributesAsInject enabled may fall back to just using
    // the primary constructor
    constructors
      .singleOrNull { constructor -> constructor.isAnnotatedWithAny(injectAnnotations) }
      ?.let {
        return it
      }
    if (isClassAnnotatedInject) {
      primaryConstructor
    } else {
      null
    }
  }
}

// providerOf(...), or a primitive factory for primitives
context(context: IrMetroContext)
internal fun IrBuilderWithScope.instanceFactory(
  type: IrType,
  arg: IrExpression,
  allowPropertyGetter: Boolean = false,
): IrExpression {
  assert(allowPropertyGetter || !(arg is IrCall && arg.symbol.owner.isPropertyAccessor)) {
    reportCompilerBug(
      "Metro compiler attempted to wrap a call to a property getter in an InstanceFactory. This is probably a bug because it'll likely eagerly init that getter!",
    )
  }

  val primitiveFactoryCidOrNull = primitiveFactoryClassId(type, arg)
  if (primitiveFactoryCidOrNull == MetroIds.ClassIds.BooleanFactory) {
    context
      .builtinsFinderCompat()
      .findClass(MetroIds.ClassIds.BooleanFactory)
      ?.owner
      ?.companionObject()
      ?.let { companionObject ->
        return irInvoke(
          irGetObject(companionObject.symbol),
          callee = companionObject.requireSimpleFunction(MetroIds.StringNames.INVOKE).owner.symbol,
          args = listOf(arg),
        )
      }
  }

  primitiveFactoryCidOrNull?.let { primitiveFactoryClassId ->
    val constructor =
      context.builtinsFinderCompat().findClass(primitiveFactoryClassId)?.owner?.primaryConstructor
    if (constructor != null) {
      return irCallConstructor(constructor.symbol, emptyList()).apply { arguments[0] = arg }
    }
  }

  // providerOf() is a single top-level call that returns the boxed InstanceFactory. Calling
  // InstanceFactory.invoke() directly would also load its companion and box the value class.
  return irInvoke(
    callee = context.metroSymbols.metroProviderOfFunction,
    typeHint = type.wrapInProvider(context.metroSymbols.metroProvider),
    typeArgs = listOf(type),
    args = listOf(arg),
  )
}

private fun primitiveFactoryClassId(type: IrType, arg: IrExpression?): ClassId? {
  if (!type.isMarkedNullable()) {
    val typeClassId = type.classOrNull?.owner?.classId
    when (typeClassId) {
      StandardClassIds.Byte -> return MetroIds.ClassIds.ByteFactory
      StandardClassIds.Short -> return MetroIds.ClassIds.ShortFactory
      StandardClassIds.Int -> return MetroIds.ClassIds.IntFactory
      StandardClassIds.Long -> return MetroIds.ClassIds.LongFactory
      StandardClassIds.Boolean -> return MetroIds.ClassIds.BooleanFactory
      StandardClassIds.Char -> return MetroIds.ClassIds.CharFactory
      StandardClassIds.Float -> return MetroIds.ClassIds.FloatFactory
      StandardClassIds.Double -> return MetroIds.ClassIds.DoubleFactory
    }
  }

  val const = arg as? IrConst ?: return null
  return when (const.kind) {
    IrConstKind.Byte -> MetroIds.ClassIds.ByteFactory
    IrConstKind.Short -> MetroIds.ClassIds.ShortFactory
    IrConstKind.Int -> MetroIds.ClassIds.IntFactory
    IrConstKind.Long -> MetroIds.ClassIds.LongFactory
    IrConstKind.Boolean -> MetroIds.ClassIds.BooleanFactory
    IrConstKind.Char -> MetroIds.ClassIds.CharFactory
    IrConstKind.Float -> MetroIds.ClassIds.FloatFactory
    IrConstKind.Double -> MetroIds.ClassIds.DoubleFactory
    else -> null
  }
}

context(context: IrMetroContext)
internal fun IrAnnotation.allowEmpty(): Boolean {
  ir.getSingleConstBooleanArgumentOrNull()?.let {
    // Explicit, return it
    return it
  }
  // Retain Dagger's behavior in interop if using their annotation
  val assumeAllowEmpty =
    context.options.enableDaggerRuntimeInterop &&
      ir.annotationClass.classId == MetroIds.ClassIds.daggerMultibinds
  return assumeAllowEmpty
}

context(scope: IrBuilderWithScope, _: IrAnnotationContext)
internal fun Collection<IrClassReference>.copyToIrVararg() = ifNotEmpty {
  scope.irVararg(first().type, map { value -> value.deepCopyWithSymbols() })
}

context(scope: IrBuilderWithScope)
internal fun Collection<IrClass>.toIrVararg() = ifNotEmpty {
  scope.irVararg(first().defaultType, map { value -> scope.kClassReference(value.symbol) })
}

/** Reads Metro's `binding<T>()` or Anvil's `boundType` class literal. */
context(context: IrMetroContext)
internal fun IrConstructorCall.bindingTypeOrNull(): IrType? {
  val binding = getAnnotationArgument(MetroIds.Names.binding)?.expectAsOrNull<IrConstructorCall>()
  val type = binding?.typeArguments?.getOrNull(0)
  if (type != null && type != context.irBuiltIns.nothingType) {
    return type
  }

  return classReferenceArgument(MetroIds.Names.boundType, fallbackIndex = 1)?.classType
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.anvilIgnoreQualifier(): Boolean {
  return getConstBooleanArgumentOrNull(MetroIds.Names.ignoreQualifier) ?: false
}

context(context: IrAnnotationContext)
internal fun IrConstructorCall.isKiaIntoMultibinding(): Boolean =
  getConstBooleanArgumentOrNull(MetroIds.Names.multibinding) ?: false

context(context: IrPluginContext)
@IgnorableReturnValue
internal fun IrClass.addDefaultConstructor(): IrConstructor {
  val owner = this
  return addConstructor {
    startOffset = owner.startOffset
    endOffset = owner.endOffset
    origin = owner.origin
    visibility = DescriptorVisibilities.PUBLIC
    isPrimary = true
  }
    .apply { body = generateDefaultConstructorBody() }
}

// public for test extension use
context(context: IrPluginContext)
public fun IrConstructor.generateDefaultConstructorBody(
  body: IrBlockBodyBuilder.() -> Unit = {},
): IrBody? {
  val returnType = returnType as? IrSimpleType ?: return null
  val parentClass = parent as? IrClass ?: return null
  val superClassConstructor =
    parentClass.superClass?.primaryConstructor
      ?: context.irBuiltIns.anyClass.owner.primaryConstructor
      ?: return null

  return context.createIrBuilder(symbol).irBlockBody {
    // Call the super constructor
    +irDelegatingConstructorCall(superClassConstructor)
    // Initialize the instance
    +IrInstanceInitializerCallImpl(
      UNDEFINED_OFFSET,
      UNDEFINED_OFFSET,
      parentClass.symbol,
      returnType,
    )
    body()
  }
}

context(context: IrAnnotationContext)
internal fun IrDeclarationWithVisibility.isVisibleAsInternal(file: IrFile): Boolean {
  return with(context.compatContext) { file.canSeeInternalsOfCompat(getPackageFragment()) }
}

context(context: IrAnnotationContext)
internal fun IrDeclarationWithVisibility.isVisibleAsInternalTo(
  declaration: IrDeclaration,
): Boolean {
  return with(context.compatContext) {
    declaration.getPackageFragment().canSeeInternalsOfCompat(getPackageFragment())
  }
}

/** Graph code must be able to access the declaration from the generated implementation. */
context(_: IrAnnotationContext)
internal fun IrDeclarationWithVisibility.isVisibleTo(other: IrDeclarationWithVisibility): Boolean {
  val isJavaProtected =
    visibility == JavaDescriptorVisibilities.PROTECTED_AND_PACKAGE ||
      visibility == JavaDescriptorVisibilities.PROTECTED_STATIC_VISIBILITY
  val requiresPackageAccess = isJavaProtected && this is IrFunction

  // Kotlin can treat Java package-private and protected declarations as effectively private.
  // A JVM cast checks access to the nested class itself. A graph in the same package can
  // cast to that class even if its enclosing class is private in Java source.
  if (visibility == JavaDescriptorVisibilities.PACKAGE_VISIBILITY || requiresPackageAccess) {
    return getPackageFragment().packageFqName == other.getPackageFragment().packageFqName
  }

  if (isEffectivelyPrivate() || isEffectivelyInlineOnly()) {
    return false
  }

  return when (visibility) {
    DescriptorVisibilities.PUBLIC -> true
    DescriptorVisibilities.INTERNAL -> isVisibleAsInternal(other.file)
    JavaDescriptorVisibilities.PROTECTED_AND_PACKAGE,
    JavaDescriptorVisibilities.PROTECTED_STATIC_VISIBILITY,
    DescriptorVisibilities.PROTECTED -> {
      if (getPackageFragment().packageFqName == other.getPackageFragment().packageFqName) {
        return true
      }

      // Graph calls use the declaring type as the receiver. A protected call needs a subclass
      // receiver, and constructing a new instance can't use subclass access either.
      if (this is IrFunction) {
        return false
      }

      // Protected types are visible to the declaring class and its subclasses.
      val owner = parent as? IrClass ?: return false
      var current = other.parent as? IrClass
      while (current != null) {
        if (current.classId == owner.classId) {
          return true
        }
        current = current.superClass
      }
      false
    }
    else -> false
  }
}

context(context: IrMetroContext)
internal fun IrType.requireSimpleType(
  declaration: IrDeclaration? = null,
  extraContext: StringBuilder.() -> Unit = {},
): IrSimpleType {
  return requireSimpleType(declaration, context, extraContext)
}

internal fun IrType.requireSimpleType(
  declaration: IrDeclaration? = null,
  context: IrMetroContext? = null,
  extraContext: StringBuilder.() -> Unit = {},
): IrSimpleType {
  // Check for error types in any type args and error early if so
  // This can happen if an upstream factory exposes a type that is not visible in the public API
  if (hasErrorTypes()) {
    val isExternalStub =
      declaration?.origin == IrDeclarationOrigin.IR_EXTERNAL_DECLARATION_STUB ||
        declaration?.origin == IrDeclarationOrigin.IR_EXTERNAL_JAVA_DECLARATION_STUB
    val message = buildString {
      appendLine(
        "Encountered an unexpected error while processing type: '${render(short = false)}'",
      )
      if (isExternalStub) {
        appendLine(
          "- Note: the IR compiler may be omitting required generic arguments from the render",
        )
      }
      appendLine("- Make sure you don't have any missing dependencies or imports")
      if (isExternalStub) {
        appendLine(
          "- This type appears to be from a library. If so, make sure the library exposes this type as a visible dependency (i.e. \"api\" dependency in Gradle).",
        )
      }
    }
      .trimEnd()
    if (context != null) {
      context.reportCompat(declaration, context.metroDiagnostics.METRO_ERROR, message, extraContext)
      // Bomb out early because we don't wanna poison the binding graph construction later
      exitProcessing()
    } else {
      error(message)
    }
  } else if (this is IrSimpleType) {
    return this
  } else {
    reportCompilerBug(
      "Expected $this to be an ${IrSimpleType::class.qualifiedName} but was ${this::class.qualifiedName}",
    )
  }
}

context(context: IrMetroContext)
internal fun IrValueParameter.hasMetroDefault(): Boolean {
  return computeMetroDefault(
    behavior = context.options.optionalBindingBehavior,
    isAnnotatedOptionalDep = {
      isAnnotatedWithAny(context.metroSymbols.classIds.optionalBindingAnnotations)
    },
    hasDefaultValue = { defaultValue != null },
  )
}

internal fun <T : Any> IrPluginContext.withIrBuilder(
  symbol: IrSymbol,
  block: DeclarationIrBuilder.() -> T,
): T {
  return createIrBuilder(symbol).run(block)
}

context(compatContext: CompatContext)
internal fun IrPluginContext.finderFor(from: IrDeclaration): CompatContext.DeclarationFinderCompat {
  return with(compatContext) {
    from.fileOrNull?.let { finderForSourceCompat(it) } ?: finderForBuiltinsCompat()
  }
}

internal fun IrMetroContext.builtinsFinderCompat(): CompatContext.DeclarationFinderCompat {
  return with(compatContext) { pluginContext.finderForBuiltinsCompat() }
}

context(context: IrMetroContext)
internal fun IrDeclaration.lookupClass(classId: ClassId): IrClassSymbol? {
  if (
    context.options.omitRedundantMirrors &&
      !context.icCapabilities.automaticDeclarationFinderTracking
  ) {
    trackClassLookup(this, classId)
  }
  return with(context.compatContext) {
    context.pluginContext.finderFor(this@lookupClass).findClass(classId)
  }
}

context(context: IrMetroContext)
internal fun IrDeclaration.lookupFunctions(
  callableId: CallableId,
): Collection<IrSimpleFunctionSymbol> {
  if (
    context.options.omitRedundantMirrors &&
      !context.icCapabilities.automaticDeclarationFinderTracking
  ) {
    trackCallableLookup(this, callableId)
  }
  return with(context.compatContext) {
    context.pluginContext.finderFor(this@lookupFunctions).findFunctions(callableId)
  }
}

/** Finds the source function for a local contribution wrapper or its provider container. */
context(context: IrMetroContext)
internal fun IrClass.contributionSourceFunction(): IrSimpleFunction? {
  val wrapper =
    if (origin == Origins.MetroContributionClassDeclaration) {
      val annotation = annotationsIn(context.metroSymbols.classIds.originAnnotations).firstOrNull()
      annotation?.originClassOrNull() ?: return null
    } else {
      this
    }

  if (wrapper.injectedFunctionSource == null) {
    return null
  }

  val contributions = context.metroSymbols.classIds.functionContributionAnnotationsWithContainers
  if (!wrapper.isAnnotatedWithAny(contributions)) {
    return null
  }

  return wrapper.injectedFunctionOrNull()?.owner
}

/** The generated wrapper records the source name even when a consumer can't see the function. */
internal fun IrClass.injectedFunctionIdOrNull(): CallableId? {
  val annotation =
    getAnnotation(MetroIds.ClassIds.metroInjectedFunctionClass.asSingleFqName()) ?: return null
  val callableName =
    annotation.getAnnotationStringValue()?.asName()
      ?: reportCompilerBug("Injected function class annotation is missing its callable name")
  return CallableId(packageFqName!!, callableName)
}

/** The generated class owns the tracked lookup and any replacement made by Compose. */
internal var IrClass.injectedFunctionTarget: IrSimpleFunctionSymbol? by
  irAttribute(copyByDefault = false)

context(context: IrMetroContext)
internal fun IrClass.injectedFunctionOrNull(): IrSimpleFunctionSymbol? {
  val source = injectedFunctionSource
  if (source != null) {
    injectedFunctionTarget?.let {
      return it
    }

    // Use the generated class's file for incremental tracking even when FIR picked the overload.
    val candidates = lookupFunctions(source.callableId)
    val match = candidates.firstOrNull {
      (it.owner.metadata as? FirMetadataSource.Function)?.fir?.symbol == source
    }
    val target = match ?: candidates.injectedOverloadOrNull()
    if (target == null) {
      reportCompilerBug("Could not resolve the injected function ${source.callableId}.")
    }

    injectedFunctionTarget = target
    return target
  }

  // The library may use a custom injection annotation unknown to the consumer.
  val callableId = injectedFunctionIdOrNull() ?: return null
  val candidates = lookupFunctions(callableId)
  candidates.singleOrNull()?.let {
    return it
  }

  // The library and the consumer can register different custom set annotations.
  val contributionAnnotations =
    annotationsCompat()
      .asSequence()
      .filter { it.getAnnotationArgument(MetroIds.Names.scope) is IrClassReference }
      .mapToSet { it.annotationClass.classIdOrFail }
      // Older Kotlin versions can hide repeated annotations on the wrapper.
      .ifEmpty { context.metroSymbols.classIds.functionContributionAnnotationsWithContainers }

  val contribution = candidates.singleOrNull {
    it.owner
      .repeatableAnnotationsIn(
        contributionAnnotations,
        irBody = { annotations -> annotations },
        firBody = { _, annotations -> annotations },
      )
      .any()
  }
  return contribution ?: candidates.injectedOverloadOrNull()
}

context(context: IrMetroContext)
private fun Collection<IrSimpleFunctionSymbol>.injectedOverloadOrNull(): IrSimpleFunctionSymbol? =
  singleOrNull {
    it.owner.isAnnotatedWithAny(context.metroSymbols.classIds.topLevelFunctionInjectAnnotations)
  }

context(context: IrMetroContext)
internal fun IrDeclaration.lookupProperties(callableId: CallableId): Collection<IrPropertySymbol> {
  if (
    context.options.omitRedundantMirrors &&
      !context.icCapabilities.automaticDeclarationFinderTracking
  ) {
    trackCallableLookup(this, callableId)
  }
  return with(context.compatContext) {
    context.pluginContext.finderFor(this@lookupProperties).findProperties(callableId)
  }
}

internal fun IrBuilderWithScope.irGetProperty(
  receiver: IrExpression,
  property: IrProperty,
): IrExpression {
  property.backingField?.let {
    return irGetField(receiver, it)
  }
  property.getter?.let {
    return irInvoke(dispatchReceiver = receiver, callee = it.symbol)
  }
  reportCompilerBug("No backing field or getter for property ${property.dumpKotlinLike()}")
}

internal val IrConstructorCall.annotationClass: IrClass
  get() = symbol.owner.parentAsClass

/**
 * Returns the container that can hold static-ish declarations.
 * - Java -> `this`
 * - Kotlin, in order:
 *     - Object -> `this`
 *     - Has a companion object -> that companion object
 *     - Has a receiverless function (including a companion-block member) -> `this`
 *     - Otherwise -> report a compiler bug
 */
internal fun IrClass.requireStaticIshDeclarationContainer(): IrClass {
  return staticIshDeclarationContainerOrNull()
    ?: reportCompilerBug(
      "No contain present that can hold static-ish declarations in ${classId?.asFqNameString()}!",
    )
}

/**
 * Returns the container that can hold static-ish declarations.
 * - Java -> `this`
 * - Kotlin, in order:
 *     - Object -> `this`
 *     - Has a companion object -> that companion object
 *     - Has a receiverless function (including a companion-block member) -> `this`
 *     - Otherwise -> `null`
 */
internal fun IrClass.staticIshDeclarationContainerOrNull(): IrClass? {
  if (isFromJava() || kind.isObject) {
    return this
  }
  val companion = companionObject()
  if (companion != null) {
    return companion
  }
  val hasReceiverlessFunction = functions.any { it.dispatchReceiverParameter == null }
  return if (hasReceiverlessFunction) {
    this
  } else {
    null
  }
}

/** Kotlin compiles companion-block members to static members of their non-object class. */
internal val IrDeclaration.isCompanionBlockMember: Boolean
  get() {
    val owner = parent as? IrClass ?: return false
    val isStaticMember =
      when (this) {
        is IrFunction -> isStatic
        is IrField -> isStatic
        else -> false
      }
    val ownerIsKotlinClass = !owner.isObject && !owner.isFromJava()
    return isStaticMember && ownerIsKotlinClass
  }

/**
 * In cases where we read Anvil-generated kotlin code, "static" may be a function in a companion
 * object, where [IrFunction.dispatchReceiverParameter] isn't quite enough.
 */
internal val IrFunction.isStaticIsh: Boolean
  get() = parent is IrClass && (dispatchReceiverParameter == null || parentAsClass.isObject)

internal fun IrDeclarationWithVisibility.isEffectivelyPublic(): Boolean {
  return effectiveVisibility() == DescriptorVisibilities.PUBLIC
}

// TODO reconcile this with isVisibleTo()?
internal fun IrDeclarationWithVisibility.effectiveVisibility(): DescriptorVisibility {
  if (isTopLevelDeclaration) return visibility
  return generateSequence(this) {
      if (it.isTopLevelDeclaration) null else it.parent as? IrDeclarationWithVisibility?
    }
    .minByOrNull {
      when (it.visibility) {
        DescriptorVisibilities.PRIVATE,
        DescriptorVisibilities.PRIVATE_TO_THIS,
        DescriptorVisibilities.LOCAL -> 0
        DescriptorVisibilities.INTERNAL -> 1
        DescriptorVisibilities.PROTECTED,
        JavaDescriptorVisibilities.PROTECTED_AND_PACKAGE,
        JavaDescriptorVisibilities.PROTECTED_STATIC_VISIBILITY -> 2
        DescriptorVisibilities.PUBLIC -> 3
        else -> 4 // Unknown visibilities are least restrictive
      }
    }
    ?.visibility ?: visibility
}

internal fun IrFunction.canBeInlined(): Boolean {
  if (this !is IrSimpleFunction) return false
  if (!this.isInline) return false
  val effectiveVisibility = effectiveVisibility()
  return when (effectiveVisibility) {
    DescriptorVisibilities.PUBLIC -> true
    DescriptorVisibilities.INTERNAL -> {
      // Check that it's @PublishedApi
      hasAnnotation(StandardNames.FqNames.publishedApi)
    }
    else -> false
  }
}

// Copied from kotlinc because the original is deprecated
fun DescriptorVisibility.isVisibleOutside() =
  this != DescriptorVisibilities.PRIVATE &&
    this != DescriptorVisibilities.PRIVATE_TO_THIS &&
    this != DescriptorVisibilities.INVISIBLE_FAKE
