// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import org.jetbrains.kotlin.backend.jvm.ir.fileParentOrNull
import org.jetbrains.kotlin.backend.jvm.ir.getIoFile
import org.jetbrains.kotlin.backend.jvm.ir.getKtFile
import org.jetbrains.kotlin.incremental.components.ExpectActualTracker
import org.jetbrains.kotlin.incremental.components.LocationInfo
import org.jetbrains.kotlin.incremental.components.LookupTracker
import org.jetbrains.kotlin.incremental.components.Position
import org.jetbrains.kotlin.incremental.components.ScopeKind
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrOverridableDeclaration
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrVararg
import org.jetbrains.kotlin.ir.util.callableId
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.resolveFakeOverrideMaybeAbstract
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.psi.doNotAnalyze
import org.jetbrains.kotlin.resolve.sam.SAM_LOOKUP_NAME

/** Records the dependencies that Kotlin needs to invalidate callers in the next compilation. */
internal interface IcTracker {
  val icCapabilities: IcCapabilities
  val lookupTracker: LookupTracker?
  val expectActualTracker: ExpectActualTracker

  /**
   * Flushes any buffered IC tracking (lookups + expect/actual links) to the underlying trackers.
   * No-op unless [MetroOptions.bufferedIcTracking] is on. Call once after IR/graph validation
   * completes.
   */
  fun flushIcTracking()
}

/**
 * Recompile [callingDeclaration] when [calleeClass] gains or loses members.
 *
 * Link source files so the graph and extension compile together. An unrelated edit can cause FIR to
 * recompile the extension alone and drop that link. Also record [SAM_LOOKUP_NAME] so Kotlin
 * invalidates the graph when members change, even on interfaces that aren't SAMs. This lookup also
 * covers classpath extensions where we have no source file to link.
 *
 * See https://github.com/ZacSweers/metro/issues/3252
 */
context(context: IrMetroContext)
internal fun trackClassMemberChanges(callingDeclaration: IrDeclaration, calleeClass: IrClass) {
  if (calleeClass.fileOrNull != null) {
    linkDeclarationsInCompilation(callingDeclaration, calleeClass)
  }

  val members = CallableId(calleeClass.classIdOrFail, SAM_LOOKUP_NAME)
  trackCallableLookup(callingDeclaration, members)
}

context(context: IrMetroContext)
internal fun trackContributionHint(
  hint: IrSimpleFunction,
  sourceClass: IrClass,
  sourceFunction: IrSimpleFunction?,
  metadataSourceClass: IrClass = sourceClass,
) {
  // A change to the contribution must invalidate its hint.
  // https://github.com/ZacSweers/metro/pull/1349
  if (sourceFunction != null) {
    trackCallableLookup(hint, sourceFunction.callableId)
  } else {
    trackClassLookup(hint, sourceClass)
  }

  // Link the files so Kotlin also removes old hints when a scope changes or disappears.
  // https://github.com/ZacSweers/metro/pull/1637
  // https://github.com/ZacSweers/metro/issues/1393
  linkDeclarationsInCompilation(hint.fileOrNull, metadataSourceClass, sourceFunction)
}

/**
 * This is a hack for IC using the [IcTracker.expectActualTracker] to link the [callingDeclaration]
 * file's compilation to the [calleeDeclaration]. This (ab)uses the expect/actual IC support for
 * cases where the standard [IcTracker.lookupTracker] would not suffice.
 *
 * The standard example for this is binding containers, where we may reference a class from a graph
 * but we also want to recompile the graph if _new_ binding declarations are added to the container.
 *
 * See `BindingContainerICTests.addingNewBindingToExistingBindingContainer()` for an example.
 */
context(context: IrMetroContext)
internal fun linkDeclarationsInCompilation(
  callingDeclaration: IrDeclaration,
  calleeDeclaration: IrClass,
) {
  val file = callingDeclaration.fileOrNull ?: return
  linkDeclarationsInCompilation(file, calleeDeclaration)
}

context(context: IrMetroContext)
private fun linkDeclarationsInCompilation(
  callingFile: IrFile?,
  calleeDeclaration: IrClass,
  sourceFunction: IrSimpleFunction? = calleeDeclaration.contributionSourceFunction(),
) {
  val actualFile = callingFile?.getIoFile() ?: return
  val source = sourceFunction ?: calleeDeclaration
  val expectedFile = source.fileOrNull?.getIoFile() ?: return
  if (expectedFile == actualFile) {
    return
  }

  if (!expectedFile.isAbsolute) {
    // This is a generated declaration!
    // Does it have an origin?
    val origin = calleeDeclaration.originClassId()
    if (origin != null) {
      val finder =
        with(context.compatContext) { context.pluginContext.finderForSourceCompat(callingFile) }
      val originClass = finder.findClass(origin)?.owner
      if (originClass != null) {
        linkDeclarationsInCompilation(callingFile = callingFile, calleeDeclaration = originClass)
      }
    }
    return
  }
  withExpectActualTracker { report(expectedFile = expectedFile, actualFile = actualFile) }
}

/**
 * Tracks a call from one [callingDeclaration] to a [calleeClass] to inform incremental compilation.
 */
context(context: IcTracker)
internal fun trackClassLookup(callingDeclaration: IrDeclaration, calleeClass: IrClass) {
  trackClassLookup(callingDeclaration, calleeClass.classId!!)
}

/**
 * Tracks a call from one [callingDeclaration] to a [calleeClassId] to inform incremental
 * compilation.
 */
context(context: IcTracker)
internal fun trackClassLookup(callingDeclaration: IrDeclaration, calleeClassId: ClassId) {
  val container = calleeClassId.outerClassId?.asSingleFqName() ?: calleeClassId.packageFqName
  trackClassLookup(callingDeclaration, container, calleeClassId.shortClassName.asString())
}

/**
 * Tracks a call from one [callingDeclaration] to a [declarationName] in [container] to inform
 * incremental compilation.
 */
context(context: IcTracker)
internal fun trackClassLookup(
  callingDeclaration: IrDeclaration,
  container: FqName,
  declarationName: String,
) {
  callingDeclaration.withAnalyzableKtFile { filePath ->
    trackLookup(
      container = container,
      declarationName = declarationName,
      scopeKind = ScopeKind.PACKAGE,
      location =
        object : LocationInfo {
          override val filePath = filePath
          override val position: Position = Position.NO_POSITION
        },
    )
  }
}

/**
 * Omitted arguments take their values from the annotation declaration. Those values can change
 * without changing the annotated class. Follow nested annotations just as annotation identity does.
 */
context(context: IcTracker)
internal fun trackAnnotationDefaults(caller: IrDeclaration, annotation: IrAnnotation) {
  fun visit(value: IrElement?) {
    when (value) {
      is IrConstructorCall -> {
        if (value.arguments.any { it == null }) {
          trackClassLookup(caller, value.annotationClass)
        }

        for (index in value.arguments.indices) {
          visit(value.annotationArgumentOrDefault(index))
        }
      }

      is IrVararg -> value.elements.forEach(::visit)
    }
  }

  visit(annotation.ir)
}

/** Records the legacy fallback for a source-aware callable lookup. */
context(context: IcTracker)
internal fun trackCallableLookup(callingDeclaration: IrDeclaration, callableId: CallableId) {
  val classId = callableId.classId
  val container = classId?.asSingleFqName() ?: callableId.packageName
  val scopeKind = if (classId == null) ScopeKind.PACKAGE else ScopeKind.CLASSIFIER
  callingDeclaration.withAnalyzableKtFile { filePath ->
    trackLookup(
      container = container,
      declarationName = callableId.callableName.asString(),
      scopeKind = scopeKind,
      location =
        object : LocationInfo {
          override val filePath = filePath
          override val position: Position = Position.NO_POSITION
        },
    )
  }
}

/**
 * Tracks a call from one [callingDeclaration] to a [calleeFunction] to inform incremental
 * compilation.
 *
 * If the [calleeFunction] is a property getter, the corresponding property will be recorded
 * instead.
 */
context(context: IcTracker)
internal fun trackFunctionCall(callingDeclaration: IrDeclaration, calleeFunction: IrFunction) {
  callingDeclaration.withAnalyzableKtFile { filePath ->
    val callee =
      if (calleeFunction is IrOverridableDeclaration<*> && calleeFunction.isFakeOverride) {
        calleeFunction.resolveFakeOverrideMaybeAbstract() ?: calleeFunction
      } else {
        calleeFunction
      }
    val declaration: IrDeclarationWithName =
      (callee as? IrSimpleFunction)?.correspondingPropertySymbol?.owner ?: callee

    trackLookup(
      container = callee.parent.kotlinFqName,
      declarationName = declaration.name.asString(),
      scopeKind = ScopeKind.CLASSIFIER,
      location =
        object : LocationInfo {
          override val filePath = filePath
          override val position: Position = Position.NO_POSITION
        },
    )
  }
}

context(context: IcTracker)
internal fun trackLookup(
  container: FqName,
  declarationName: String,
  scopeKind: ScopeKind,
  location: LocationInfo,
) {
  withLookupTracker {
    record(
      filePath = location.filePath,
      position = if (requiresPosition) location.position else Position.NO_POSITION,
      scopeFqName = container.asString(),
      scopeKind = scopeKind,
      name = declarationName,
    )
  }
}

context(context: IcTracker)
internal inline fun withLookupTracker(body: LookupTracker.() -> Unit) {
  context.lookupTracker?.body()
}

context(context: IcTracker)
internal inline fun withExpectActualTracker(body: ExpectActualTracker.() -> Unit) {
  context.expectActualTracker.body()
}

/**
 * Run [body] with a [BindsTrackerScope] that has resolved [callingDeclaration]'s file path once for
 * a tight loop of lookups.
 */
context(context: IcTracker)
internal inline fun batchTrackForCallingDeclaration(
  callingDeclaration: IrDeclaration,
  body: BindsTrackerScope.() -> Unit,
) {
  callingDeclaration.withAnalyzableKtFile { filePath ->
    withLookupTracker { BindsTrackerScope(this, filePath).body() }
  }
}

internal class BindsTrackerScope(private val tracker: LookupTracker, private val filePath: String) {
  fun trackFunctionCall(calleeFunction: IrFunction) {
    val callee =
      if (calleeFunction is IrOverridableDeclaration<*> && calleeFunction.isFakeOverride) {
        calleeFunction.resolveFakeOverrideMaybeAbstract() ?: calleeFunction
      } else {
        calleeFunction
      }
    val declaration: IrDeclarationWithName =
      (callee as? IrSimpleFunction)?.correspondingPropertySymbol?.owner ?: callee
    tracker.record(
      filePath = filePath,
      position = Position.NO_POSITION,
      scopeFqName = callee.parent.kotlinFqName.asString(),
      scopeKind = ScopeKind.CLASSIFIER,
      name = declaration.name.asString(),
    )
  }

  fun trackClassLookup(calleeClass: IrClass) {
    val classId = calleeClass.classId ?: return
    val container = classId.outerClassId?.asSingleFqName() ?: classId.packageFqName
    tracker.record(
      filePath = filePath,
      position = Position.NO_POSITION,
      scopeFqName = container.asString(),
      scopeKind = ScopeKind.PACKAGE,
      name = classId.shortClassName.asString(),
    )
  }
}

private inline fun IrDeclaration.withAnalyzableKtFile(body: (filePath: String) -> Unit) {
  val callingDeclaration = this
  val ktFile = callingDeclaration.fileParentOrNull?.getKtFile()
  if ((ktFile != null && ktFile.doNotAnalyze == null) || ktFile == null) {
    // Not every declaration has a file parent, for example IR-generated accessors
    val filePath =
      ktFile?.virtualFile?.path ?: callingDeclaration.fileParentOrNull?.fileEntry?.name ?: return
    body(filePath)
  }
}
