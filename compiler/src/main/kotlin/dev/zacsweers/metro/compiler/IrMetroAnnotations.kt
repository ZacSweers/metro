// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.MetroAnnotations.Kind
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.allAnnotations
import dev.zacsweers.metro.compiler.ir.annotationClass
import dev.zacsweers.metro.compiler.ir.annotationsCompat
import dev.zacsweers.metro.compiler.ir.asIrAnnotation
import dev.zacsweers.metro.compiler.ir.buildAnnotation
import dev.zacsweers.metro.compiler.ir.deepCopyWithSymbols
import dev.zacsweers.metro.compiler.ir.findInjectableConstructor
import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.name.ClassId

/** Other plugins can move, replace or remove the marker after FIR. */
private fun IrClass.markerFromFir(annotations: List<IrConstructorCall>): ClassId? {
  if (annotations.size < 2) {
    return null
  }

  val source = (metadata as? FirMetadataSource.Class)?.fir ?: return null
  val index = source.metroMarkerIndex ?: return null
  return annotations.getOrNull(index)?.annotationClass?.classId
}

context(context: IrMetroContext)
internal fun IrAnnotationContainer.metroAnnotations(
  ids: ClassIds,
  vararg kinds: Kind,
): MetroAnnotations<IrAnnotation> {
  return metroAnnotations(ids, kindSetOf(*kinds))
}

context(context: IrMetroContext)
internal fun IrAnnotationContainer.metroAnnotations(
  ids: ClassIds,
  kinds: Set<Kind> = MetroAnnotations.ALL_KINDS,
): MetroAnnotations<IrAnnotation> {
  val collector = AnnotationCollector<IrAnnotation>()

  fun read(site: AnnotationSite, annotations: List<IrConstructorCall>) {
    for (annotation in annotations) {
      val annotationClass = annotation.type.classOrNull?.owner ?: continue
      val classId = annotationClass.classId ?: continue

      // Kotlin 2.4+ copies the annotation list when we read it through annotationsCompat().
      var markers: List<IrConstructorCall>? = null
      var firstMarker: ClassId? = null
      val kind =
        ids.annotationClassifier.classify(site, classId, kinds) { requested ->
          val current =
            markers
              ?: annotationClass.annotationsCompat().also {
                markers = it
                firstMarker = annotationClass.markerFromFir(it)
              }

          val knownMarker = firstMarker
          val matches = knownMarker != null && knownMarker in requested
          matches || current.any { it.annotationClass.classId in requested }
        } ?: continue

      collector.add(kind) { annotation.asIrAnnotation() }
    }
  }

  // Start with the property even when IR hands us its getter or backing field.
  val property =
    when (this) {
      is IrProperty -> this
      is IrSimpleFunction -> correspondingPropertySymbol?.owner
      is IrField -> correspondingPropertySymbol?.owner
      else -> null
    }

  when {
    property != null -> read(AnnotationSite.Callable, property.allAnnotations)
    this is IrSimpleFunction -> read(AnnotationSite.Callable, annotationsCompat())
    this is IrValueParameter -> read(AnnotationSite.Parameter, annotationsCompat())
    this is IrConstructor -> {
      read(AnnotationSite.Other, annotationsCompat())
      read(AnnotationSite.Class, parentAsClass.annotationsCompat())
    }

    this is IrClass -> {
      read(AnnotationSite.Class, annotationsCompat())
      val constructor =
        findInjectableConstructor(onlyUsePrimaryConstructor = false, ids.injectAnnotations)
      if (constructor != null) {
        read(AnnotationSite.Other, constructor.annotationsCompat())
      }
    }

    else -> read(AnnotationSite.Other, annotationsCompat())
  }

  return collector.result()
}

/** Returns a list of annotations for copying to mirror functions. */
context(context: IrMetroContext)
internal fun MetroAnnotations<IrAnnotation>.mirrorIrConstructorCalls(
  symbol: IrSymbol,
): List<IrConstructorCall> {
  return buildList {
    if (isProvides) {
      add(buildAnnotation(symbol, context.metroSymbols.providesConstructor))
    } else if (isBinds) {
      add(buildAnnotation(symbol, context.metroSymbols.bindsConstructor))
    }
    if (isGraphPrivate) {
      add(buildAnnotation(symbol, context.metroSymbols.graphPrivateConstructor))
    }
    if (isIntoSet) {
      add(buildAnnotation(symbol, context.metroSymbols.intoSetConstructor))
    } else if (isElementsIntoSet) {
      add(buildAnnotation(symbol, context.metroSymbols.elementsIntoSetConstructor))
    } else if (isIntoMap) {
      add(buildAnnotation(symbol, context.metroSymbols.intoMapConstructor))
    } else if (isBindsOptionalOf) {
      add(buildAnnotation(symbol, context.metroSymbols.bindsOptionalConstructor))
    }
    scope?.let { add(it.ir.deepCopyWithSymbols()) }
    qualifier?.let { add(it.ir.deepCopyWithSymbols()) }
    multibinds?.let { add(it.ir.deepCopyWithSymbols()) }
    mapKey?.let { add(it.ir.deepCopyWithSymbols()) }
  }
}
