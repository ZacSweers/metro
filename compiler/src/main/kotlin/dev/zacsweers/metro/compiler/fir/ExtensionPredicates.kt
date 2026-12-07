// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.ClassIds
import dev.zacsweers.metro.compiler.asFqNames
import dev.zacsweers.metro.compiler.circuit.CircuitClassIds
import dev.zacsweers.metro.compiler.circuit.CircuitCodegenTarget
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.hilt.HiltSymbols
import dev.zacsweers.metro.compiler.mapToSet
import dev.zacsweers.metro.compiler.symbols.DaggerSymbols
import dev.zacsweers.metro.compiler.symbols.Symbols
import org.jetbrains.kotlin.compiler.plugin.devkit.matchingCompat
import org.jetbrains.kotlin.fir.extensions.predicate.DeclarationPredicate
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate.BuilderContext.annotated
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate.BuilderContext.or
import org.jetbrains.kotlin.fir.extensions.predicate.LookupPredicate.BuilderContext.parentAnnotated

internal class ExtensionPredicates(private val classIds: ClassIds, compatContext: CompatContext) {

  // Hilt and Circuit predicates live here because their declaration filters need a CompatContext.
  internal val installInPredicate = LookupPredicate.create {
    annotated(HiltSymbols.InstallIn.asSingleFqName()).matchingCompat(CLASS)
  }

  internal val circuitInjectPredicate = run {
    val predicate =
      annotated(CircuitCodegenTarget.entries.mapToSet { it.injectAnnotation.asSingleFqName() })
    LookupPredicate.create {
      predicate.matchingCompat(CLASS)
    } or
      LookupPredicate.create {
        predicate.matchingCompat(TOP_LEVEL_FUNCTION)
      }
  }

  internal val circuitSerializablePredicate = LookupPredicate.create {
    annotated(CircuitClassIds.CircuitSerializable.asSingleFqName()).matchingCompat(CLASS)
  }

  // Lets us register and resolve any annotations that are qualifiers
  internal val qualifiersPredicate = DeclarationPredicate.create {
    metaAnnotated(classIds.qualifierAnnotations.asFqNames(), includeItself = false)
  }
  internal val mapKeysPredicate = DeclarationPredicate.create {
    metaAnnotated(classIds.mapKeyAnnotations.asFqNames(), includeItself = false)
  }

  internal val bindingContainerPredicate =
    annotated(classIds.bindingContainerAnnotations.asFqNames())
  internal val originPredicate = annotated(classIds.originAnnotations.asFqNames())
  internal val dependencyGraphPredicate = annotated(classIds.dependencyGraphAnnotations.asFqNames())
  internal val graphExtensionPredicate = LookupPredicate.create {
    annotated(classIds.graphExtensionAnnotations.asFqNames()).matchingCompat(CLASS)
  }
  internal val graphExtensionFactoryPredicate =
    annotated(classIds.graphExtensionFactoryAnnotations.asFqNames())

  internal val dependencyGraphAndFactoryPredicate =
    annotated(
      (classIds.dependencyGraphAnnotations + classIds.dependencyGraphFactoryAnnotations)
        .asFqNames(),
    )

  internal val dependencyGraphCompanionPredicate =
    parentAnnotated(classIds.dependencyGraphAnnotations.asFqNames())

  internal val contributesAnnotationPredicate = LookupPredicate.create {
    annotated(classIds.allContributesAnnotations.asFqNames()).matchingCompat(CLASS)
  }

  internal val contributesBindingLikeAnnotationsPredicate = LookupPredicate.create {
    annotated(classIds.contributesBindingLikeAnnotationsWithContainers.asFqNames())
      .matchingCompat(CLASS)
  }

  internal val providesAnnotationPredicate = annotated(classIds.providesAnnotations.asFqNames())

  internal val topLevelFunctionInjectPredicate =
    if (classIds.topLevelFunctionInjectAnnotations.isEmpty()) {
      null
    } else {
      LookupPredicate.create {
        annotated(classIds.topLevelFunctionInjectAnnotations.asFqNames())
          .matchingCompat(TOP_LEVEL_FUNCTION)
      }
    }

  internal val injectLikeAnnotationsPredicate =
    annotated(classIds.injectLikeAnnotations.asFqNames())

  internal val assistedAnnotationPredicate = annotated(classIds.assistedAnnotations.asFqNames())

  internal val hasMemberInjectionsAnnotationPredicate =
    annotated(Symbols.ClassIds.HasMemberInjections.asSingleFqName())

  internal val exposeImplBindingPredicate =
    annotated(Symbols.ClassIds.ExposeImplBinding.asSingleFqName())

  internal val assistedFactoryAnnotationPredicate =
    annotated(classIds.assistedFactoryAnnotations.asFqNames())

  internal val bindsAnnotationPredicate = annotated(classIds.bindsAnnotations.asFqNames())

  internal val multibindsAnnotationPredicate = annotated(classIds.multibindsAnnotations.asFqNames())

  internal val bindsOptionalOfAnnotationPredicate =
    annotated(DaggerSymbols.ClassIds.DAGGER_BINDS_OPTIONAL_OF.asSingleFqName())

  internal val defaultBindingAnnotationPredicate =
    annotated(classIds.defaultBindingAnnotation.asSingleFqName())

  internal val mergeContributionsInIrPredicate =
    annotated(Symbols.ClassIds.mergeContributionsInIr.asSingleFqName())
}
