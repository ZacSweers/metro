// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.compiler.ExitProcessingException
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.ir.GraphToProcess
import dev.zacsweers.metro.compiler.ir.IrContributionMerger
import dev.zacsweers.metro.compiler.ir.IrContributions
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.NOOP_TYPE_REMAPPER
import dev.zacsweers.metro.compiler.ir.chunkSupertypesIfNeeded
import dev.zacsweers.metro.compiler.ir.computePromotedParents
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.supertypes
import dev.zacsweers.metro.compiler.ir.trackClassLookup
import dev.zacsweers.metro.compiler.ir.trackClassMemberChanges
import dev.zacsweers.metro.compiler.ir.typeRemapperFor
import dev.zacsweers.metro.compiler.tracing.TraceScope
import org.jetbrains.kotlin.descriptors.ModuleDescriptor
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrOverridableDeclaration
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.overrides.FakeOverrideBuilderStrategy
import org.jetbrains.kotlin.ir.overrides.IrFakeOverrideBuilder
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.properties

/** Completes regular graph headers before graph analysis can cache supertype lookups. */
@Inject
internal class GraphHeaderMerger(
  context: IrMetroContext,
  private val contributionMerger: IrContributionMerger,
  traceScope: TraceScope,
) : IrMetroContext by context, TraceScope by traceScope {

  fun merge(roots: List<GraphToProcess>): List<GraphToProcess> =
    roots.filter { (declaration, annotation = dependencyGraphAnno, impl = graphImpl) ->
      try {
        applyIrContributionMergeIfNeeded(declaration, annotation, impl)
        true
      } catch (_: ExitProcessingException) {
        // This root has reported its error. Other roots can still be processed.
        false
      }
    }

  /**
   * For graphs annotated with `@MergeContributionsInIr`, FIR skipped the contribution-supertype
   * merge entirely. IR-only class generation also skips FIR-hidden contribution markers so metadata
   * doesn't reference classes generated later. Run the merger here in IR and append the merged
   * supertypes onto the generated `$$Impl` so the binding graph builder picks them up via
   * `allSupertypesSequence`.
   */
  private fun applyIrContributionMergeIfNeeded(
    graphDeclaration: IrClass,
    graphAnnotation: IrConstructorCall,
    metroGraph: IrClass,
  ) {
    if (
      !options.generateClassesInIr &&
        !graphDeclaration.hasAnnotation(MetroIds.ClassIds.mergeContributionsInIr)
    ) {
      return
    }

    val graphType = metroGraph.superTypes.first { it.classOrNull == graphDeclaration.symbol }
    val contributions =
      contributionMerger.computeContributions(graphAnnotation, graphType, graphDeclaration)
        ?: return
    if (contributions.supertypes.isEmpty()) {
      return
    }

    val promotedParents = computePromotedParents(contributions, metroGraph)
    metroGraph.superTypes +=
      chunkSupertypesIfNeeded(contributions.supertypes, metroGraph, promotedParents)
    // FIR2IR populated metroGraph's fake overrides before this transformer ran, so the contribution
    // accessors we just added through new supertypes (markers, promoted parents, or chunks) are
    // missing. Rebuilding reconciles existing fake overrides with the new supertype hierarchy so
    // Metro's downstream IR pipeline can discover the accessors and synthesize implementations,
    // without producing duplicates for members like equals that already had FIR2IR overrides bound
    // to a different supertype path.
    IrFakeOverrideBuilder(irTypeSystemContext, MetroFakeOverrideBuilderStrategy, emptyList())
      .buildFakeOverridesForClass(metroGraph, oldSignatures = false)
    reconcileContributionOverrides(metroGraph, contributions)

    for (type in contributions.supertypes.asSequence() + promotedParents.values) {
      val contribution = type.rawType()
      trackClassLookup(graphDeclaration, contribution)
      trackClassMemberChanges(graphDeclaration, contribution)

      // Source file links must reach each ancestor that can gain an accessor.
      if (contribution.fileOrNull != null) {
        for (ancestor in contribution.supertypes()) {
          trackClassMemberChanges(graphDeclaration, ancestor.rawType())
        }
      }
    }
  }

  private fun reconcileContributionOverrides(metroGraph: IrClass, contributions: IrContributions) {
    val graphProperties = metroGraph.properties.groupBy { it.name }
    val graphFunctions = metroGraph.functions.groupBy { it.name }

    for (type in contributions.supertypes) {
      // Fake overrides on the graph already have the concrete parameter types.
      val owner = type.rawType()
      val remapper =
        if (owner.typeParameters.isEmpty()) {
          NOOP_TYPE_REMAPPER
        } else {
          owner.typeRemapperFor(type)
        }

      for (contributionProperty in owner.properties) {
        val matchingProperties = graphProperties[contributionProperty.name] ?: continue
        val contributionGetter = contributionProperty.getter ?: continue
        for (graphProperty in matchingProperties) {
          val graphGetter = graphProperty.getter ?: continue
          if (!graphGetter.hasSameParameterSignature(contributionGetter, remapper)) {
            // Matching properties by name alone can add an invalid overriddenSymbols link between
            // getters with different signatures.
            //
            // Example:
            // `val spaces` and `val Database.spaces` have valid overloads `getSpaces()` and
            // `getSpaces(Database)`. The Database extension receiver becomes an extra JVM
            // parameter.
            //
            // Linking these getters as overrides corrupts the IR and can make the JVM backend emit
            // `getSpaces(Database)` twice.
            // https://github.com/ZacSweers/metro/issues/3082
            continue
          }

          graphProperty.addOverriddenSymbol(contributionProperty.symbol)
          graphGetter.addOverriddenSymbol(contributionGetter.symbol)
          graphProperty.setter?.let { graphSetter ->
            contributionProperty.setter?.let { graphSetter.addOverriddenSymbol(it.symbol) }
          }
        }
      }

      for (contributionFunction in owner.functions) {
        val matchingFunctions = graphFunctions[contributionFunction.name] ?: continue
        for (function in matchingFunctions) {
          if (function.hasSameParameterSignature(contributionFunction, remapper)) {
            function.addOverriddenSymbol(contributionFunction.symbol)
          }
        }
      }
    }
  }

  private fun IrSimpleFunction.hasSameParameterSignature(
    other: IrSimpleFunction,
    remapper: TypeRemapper,
  ): Boolean {
    val parameters = nonDispatchParameters
    val otherParameters = other.nonDispatchParameters
    if (parameters.size != otherParameters.size) {
      return false
    }
    return parameters.zip(otherParameters).all { [parameter, otherParameter] ->
      parameter.kind == otherParameter.kind &&
        parameter.type == remapper.remapType(otherParameter.type)
    }
  }

  private fun <S : IrSymbol> IrOverridableDeclaration<S>.addOverriddenSymbol(symbol: S) {
    if (symbol !in overriddenSymbols) {
      overriddenSymbols += symbol
    }
  }
}

private object MetroFakeOverrideBuilderStrategy :
  FakeOverrideBuilderStrategy.BindToPrivateSymbols() {
  override fun postProcessGeneratedFakeOverride(
    fakeOverride: IrOverridableDeclaration<*>,
    clazz: IrClass,
  ) {}

  override fun shouldSeeInternals(
    thisModule: ModuleDescriptor,
    memberModule: ModuleDescriptor,
  ): Boolean = thisModule.shouldSeeInternalsOf(memberModule)
}
