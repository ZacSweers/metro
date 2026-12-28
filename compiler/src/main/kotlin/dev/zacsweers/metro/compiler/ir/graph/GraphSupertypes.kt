// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.addAnnotationsCompat
import dev.zacsweers.metro.compiler.ir.annotationsCompat
import dev.zacsweers.metro.compiler.ir.classReferenceArgument
import dev.zacsweers.metro.compiler.ir.classReferenceArrayArgument
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.deepRemapperFor
import dev.zacsweers.metro.compiler.ir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.scopeAnnotations
import dev.zacsweers.metro.compiler.ir.supertypes
import dev.zacsweers.metro.compiler.isPlatformType
import dev.zacsweers.metro.compiler.isSyntheticGeneratedGraph
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.starProjectedType
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.name.ClassId

/**
 * Publishes inherited scopes before a consumer reads this graph from a header or a full library.
 */
internal class GraphSupertypes(
  context: IrMetroContext,
  private val graphDeclaration: IrClass,
  metroGraph: IrClass?,
  private val dependencyGraphAnno: IrConstructorCall?,
) : IrMetroContext by context {
  val scopes = mutableSetOf<IrAnnotation>()
  val aggregationScopes = mutableSetOf<ClassId>()
  val types = buildList {
    val implementation = metroGraph ?: graphDeclaration
    add(implementation.symbol.starProjectedType)
    // Cached supertypes refer to the declaring graph's type parameters. Use the implementation's
    // parameters for inherited receivers so a child can substitute its own copies of them.
    val inherited = implementation.supertypes()
    val hasGenericAncestor = inherited.any { type ->
      val owner = type.classOrFail.owner
      owner != graphDeclaration && owner.typeParameters.isNotEmpty()
    }
    if (hasGenericAncestor) {
      val remapper = implementation.deepRemapperFor(implementation.defaultType)
      inherited.mapTo(this, remapper::remapType)
    } else {
      addAll(inherited)
    }

    // Inherited providers use the source graph's dispatch receiver type.
    if (implementation.typeParameters.isNotEmpty() && graphDeclaration != implementation) {
      add(graphDeclaration.defaultType)
    }
  }

  context(traceScope: TraceScope)
  fun collectAnnotations(): Set<ClassId> {
    val declaredScopes = trace("Compute declared scopes") { computeDeclaredScopes() }
    scopes += declaredScopes
    val graphExtensionSupertypes = mutableSetOf<ClassId>()

    trace("Walk supertype annotations") {
      val graphExtensionFactoryClassIds = metroSymbols.classIds.graphExtensionFactoryAnnotations
      val scopeAnnotationClassIds = metroSymbols.scopeAnnotations
      // Many supertypes share the same annotations. Check each annotation class for a scope once.
      val scopeMarkerCache = HashMap<IrClass, Boolean>()

      types.forEachIndexed { i, type ->
        // Index zero is the graph itself. Its declared scopes are already in the set.
        if (i == 0) {
          return@forEachIndexed
        }

        val clazz = type.classOrFail.owner

        // Platform types cannot declare Metro scopes or graph extension factories.
        if (clazz.classId?.isPlatformType() == true) {
          return@forEachIndexed
        }

        // Collect scopes and detect extension factories in a single pass over the annotations.
        var isExtensionFactory = false
        for (anno in clazz.annotationsCompat()) {
          val annoClass = anno.type.classOrNull?.owner ?: continue
          if (!isExtensionFactory) {
            val annoClassId = annoClass.classId
            if (annoClassId != null && annoClassId in graphExtensionFactoryClassIds) {
              isExtensionFactory = true
            }
          }

          val isScopeMarker =
            scopeMarkerCache.getOrPut(annoClass) {
              annoClass.isAnnotatedWithAny(scopeAnnotationClassIds)
            }
          if (isScopeMarker) {
            scopes += IrAnnotation(anno)
          }
        }

        if (isExtensionFactory) {
          graphExtensionSupertypes += clazz.classIdOrFail
        }
      }
    }

    // Copy scopes from supertypes for faster downstream lookups. Parent graph scopes stay separate.
    val inheritedScopes = (scopes - declaredScopes).map { it.ir }
    if (graphDeclaration.origin.isSyntheticGeneratedGraph) {
      // Synthetic graphs have no downstream metadata.
      graphDeclaration.addAnnotationsCompat(inheritedScopes)
    } else {
      metadataDeclarationRegistrarCompat.addMetadataVisibleAnnotationsToElement(
        graphDeclaration,
        inheritedScopes,
      )
    }

    return graphExtensionSupertypes
  }

  private fun computeDeclaredScopes(): Set<IrAnnotation> {
    return buildSet {
      val implicitScope =
        dependencyGraphAnno?.classReferenceArgument(MetroIds.Names.scope, fallbackIndex = 0)?.let {
          scopeArg ->
          scopeArg.classType.rawTypeOrNull()?.let {
            aggregationScopes += it.classIdOrFail
          }
          // Create a synthetic SingleIn(scope)
          pluginContext.createIrBuilder(graphDeclaration.symbol).run {
            irCall(metroSymbols.metroSingleInConstructor).apply { arguments[0] = scopeArg }
          }
        }

      if (implicitScope != null) {
        add(IrAnnotation(implicitScope))
        val additionalScopeArgs =
          dependencyGraphAnno.classReferenceArrayArgument(
            MetroIds.Names.additionalScopes,
            fallbackIndex = 1,
          )
        for (scopeArg in additionalScopeArgs) {
          scopeArg.classType.rawTypeOrNull()?.let {
            aggregationScopes += it.classIdOrFail
          }
          val newAnno =
            pluginContext.createIrBuilder(graphDeclaration.symbol).run {
              irCall(metroSymbols.metroSingleInConstructor).apply {
                arguments[0] = scopeArg
              }
            }
          add(IrAnnotation(newAnno))
        }
      }
      addAll(graphDeclaration.scopeAnnotations())
    }
  }
}
