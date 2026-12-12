// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.generators

import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import dev.zacsweers.metro.compiler.compat.FirSupertypeGenerator
import dev.zacsweers.metro.compiler.fir.expandedClassId
import dev.zacsweers.metro.compiler.fir.isDependencyGraph
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.predicates
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirClassLikeDeclaration
import org.jetbrains.kotlin.fir.declarations.utils.isCompanion
import org.jetbrains.kotlin.fir.declarations.utils.isInterface
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.resolve.defaultType
import org.jetbrains.kotlin.fir.resolve.getContainingClassSymbol
import org.jetbrains.kotlin.fir.resolve.getContainingDeclaration
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.types.ConeClassLikeType
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.classId

/**
 * Generates factory supertypes onto companion objects of `@DependencyGraph` types IFF the graph has
 * a factory creator that is an interface.
 *
 * Given this example:
 * ```kotlin
 * @DependencyGraph
 * interface AppGraph {
 *   @DependencyGraph.Factory
 *   fun interface Factory {
 *     operator fun invoke(@Provides int: Int, analyticsGraph: AnalyticsGraph): AppGraph
 *   }
 * }
 * ```
 *
 * This will generate the following:
 * ```kotlin
 * @DependencyGraph
 * interface AppGraph {
 *
 *   @DependencyGraph.Factory
 *   fun interface Factory {
 *     // ...
 *   }
 *
 *   // ----------------vv
 *   companion object : AppGraph.Factory {
 *     // ...
 *   }
 * }
 * ```
 */
internal class GraphFactoryFirSupertypeGenerator(
  private val session: FirSession,
) : FirSupertypeGenerator {

  override fun FirDeclarationPredicateRegistrar.registerPredicates() {
    register(session.predicates.dependencyGraphPredicate)
    register(session.predicates.dependencyGraphCompanionPredicate)
  }

  override fun needTransformSupertypes(declaration: FirClassLikeDeclaration): Boolean {
    if (!session.metroFirBuiltIns.options.companionMode.generatesCompanionCreators) {
      return false
    }
    return declaration.symbol.isCompanion &&
      declaration.getContainingClassSymbol()?.isDependencyGraph(session) == true
  }

  override fun computeAdditionalSupertypes(
    classLikeDeclaration: FirClassLikeDeclaration,
    resolvedSupertypes: List<FirResolvedTypeRef>,
    typeResolver: CompatTypeResolver?,
  ): List<ConeKotlinType> {
    val graph =
      classLikeDeclaration.getContainingDeclaration(session) as? FirClass ?: return emptyList()
    val creator = graph.symbol.creatorInterfaceType(session) ?: return emptyList()

    // Check for existing supertype?
    for (supertype in resolvedSupertypes) {
      val classId = supertype.coneType.classId?.expandedClassId(session) ?: continue
      if (classId == graph.symbol.classId || classId == creator.lookupTag.classId) {
        // Already implements it in source, assume the user knows what they're doing here
        return emptyList()
      }
    }

    return listOf(creator)
  }
}

/**
 * Returns the type of this graph's declared factory if it's an interface, or null otherwise. The
 * graph's companion object implements this type.
 */
internal fun FirClassSymbol<*>.creatorInterfaceType(session: FirSession): ConeClassLikeType? {
  val graph = DependencyGraphFirGenerator.GraphObject(this)
  val creator = graph.findDeclaredCreator(session) ?: return null
  if (!creator.isInterface) {
    return null
  }

  // TODO Preserve type arguments when building the graph companion's supertype.
  return creator.classSymbol.defaultType()
}
