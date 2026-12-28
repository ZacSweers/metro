// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.hilt

import dev.zacsweers.metro.compiler.api.ContributionHint
import dev.zacsweers.metro.compiler.api.ContributionProvider
import dev.zacsweers.metro.compiler.api.GraphContribution
import dev.zacsweers.metro.compiler.getAndAdd
import dev.zacsweers.metro.compiler.ir.IrAnnotationContext
import dev.zacsweers.metro.compiler.ir.IrContributionScopes
import dev.zacsweers.metro.compiler.ir.annotationClass
import dev.zacsweers.metro.compiler.ir.annotationsCompat
import dev.zacsweers.metro.compiler.ir.classReferenceArrayArgument
import dev.zacsweers.metro.compiler.ir.findAnnotations
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName

/** Only Hilt entry points make the graph implement the hinted interface. */
internal interface HiltContributionProvider : ContributionProvider {
  override fun isHintedSupertype(
    hint: ContributionHint,
    hasAnnotation: (ClassId) -> Boolean,
  ): Boolean {
    return hasAnnotation(HiltSymbols.EntryPoint) && hasAnnotation(HiltSymbols.InstallIn)
  }
}

/** The contributions and incremental lookup names discovered in one source set. */
internal class HiltContributions(sharedLookups: Set<FqName>) :
  HiltContributionProvider, IrContributionScopes {
  private val byScope = mutableMapOf<ClassId, MutableSet<GraphContribution>>()
  private val markers = mutableMapOf<ClassId, MutableSet<FqName>>()
  private val sharedLookups = sharedLookups.toMutableSet()

  fun add(scope: ClassId, contribution: GraphContribution) {
    byScope.getAndAdd(scope, contribution)
  }

  fun track(scope: ClassId, name: FqName) {
    markers.getAndAdd(scope, name)
  }

  fun trackComponent(component: ClassId) {
    // A custom component can switch scopes without changing its aggregation marker.
    if (component !in HiltComponentScopeMapping.BUILT_INS) {
      sharedLookups += component.asSingleFqName()
    }
  }

  override fun getContributions(scopeClassId: ClassId): List<GraphContribution> =
    byScope[scopeClassId].orEmpty().toList()

  override fun lookupFqNames(scopeClassId: ClassId): Collection<FqName> {
    val scoped = markers[scopeClassId].orEmpty()
    if (sharedLookups.isEmpty()) {
      return scoped
    }

    return scoped + sharedLookups
  }

  context(context: IrAnnotationContext)
  override fun matchesHint(declaration: IrClass, scope: ClassId): Boolean? {
    val installIn = declaration.findAnnotations(HiltSymbols.InstallIn).firstOrNull() ?: return null
    val components = installIn.classReferenceArrayArgument(StandardNames.DEFAULT_VALUE_PARAMETER, 0)
    return components.any { reference ->
      val component = reference.classType.classOrNull?.owner ?: return@any false
      val builtIn = HiltComponentScopeMapping.BUILT_INS[component.classIdOrFail]
      if (builtIn != null) {
        return@any builtIn == scope
      }

      component.annotationsCompat().any { annotation ->
        val type = annotation.annotationClass
        type.classIdOrFail == scope && type.findAnnotations(HiltSymbols.JavaxScope).any()
      }
    }
  }
}
