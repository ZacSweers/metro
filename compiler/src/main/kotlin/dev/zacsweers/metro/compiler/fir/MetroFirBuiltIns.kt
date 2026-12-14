// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.ClassIds
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.api.fir.MetroContributionExtension
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.createCompilerReport
import dev.zacsweers.metro.compiler.createDiagnosticReportPath
import dev.zacsweers.metro.compiler.fir.generators.ContributionSupertypes
import dev.zacsweers.metro.compiler.memoize
import dev.zacsweers.metro.compiler.tracing.TraceContext
import dev.zacsweers.metro.compiler.tracing.TraceScope
import kotlin.io.path.writeText
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.extensions.FirExtensionSessionComponent
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.ir.util.kotlinPackageFqn
import org.jetbrains.kotlin.name.StandardClassIds

internal class MetroFirBuiltIns(
  session: FirSession,
  val classIds: ClassIds,
  val predicates: ExtensionPredicates,
  val options: MetroOptions,
  val compatContext: CompatContext,
  val diagnostics: MetroDiagnostics,
  private val traceContext: TraceContext,
  private val loadExternalContributionExtensions:
    (FirSession, MetroOptions, CompatContext) -> List<MetroContributionExtension>,
) : FirExtensionSessionComponent(session) {

  val typeReader = FirTypeReader(compatContext)

  /** Finds supertypes that Kotlin hasn't resolved yet. */
  val supertypeLookup = FirSupertypeLookup(session)

  /** Resolves contribution annotation arguments in the contributing class's scope. */
  val contributionResolverFactory by lazy { MetroFirTypeResolver.forContributions(session) }

  /** Shared so supertype generation and extension-generated graphs use the same caches. */
  val contributionSupertypes by lazy {
    ContributionSupertypes(session, loadExternalContributionExtensions)
  }

  /** Resolves a typealias RHS in the alias declaration's own file and importing scopes. */
  internal val typeAliasResolverFactory by memoize {
    MetroFirTypeResolver.Factory(session).caching()
  }

  private val firDriver by memoize {
    if (!session.isCli()) null else traceContext.newFirDriverOrNull(rawModuleName)
  }

  private val rawModuleName: String
    get() = session.moduleData.name.asString()

  private val traceCategory: String by memoize {
    val name = rawModuleName.removePrefix("<").removeSuffix(">").ifBlank { "fir" }
    "fir-$name"
  }

  /**
   * Trace scope for this session, or null when tracing is disabled (IDE session or no
   * `traceDestination`). Each FIR session gets its own trace file; the driver is closed by the IR
   * pipeline calling [TraceContext.close] at the start of its run.
   */
  val traceScope: TraceScope?
    get() {
      val driver = firDriver ?: return null
      return TraceScope(driver.tracer, traceCategory)
    }

  val errorFunctionSymbol by memoize {
    session.symbolProvider
      .getTopLevelFunctionSymbols(kotlinPackageFqn, MetroIds.Names.error)
      .first {
        it.valueParameterSymbols.size == 1
      }
  }

  val asContribution by memoize {
    session.symbolProvider
      .getTopLevelFunctionSymbols(
        MetroIds.FqNames.metroRuntimePackage,
        MetroIds.Names.asContribution,
      )
      .first()
  }

  val createGraph by memoize {
    session.symbolProvider
      .getTopLevelFunctionSymbols(MetroIds.FqNames.metroRuntimePackage, MetroIds.Names.createGraph)
      .first()
  }

  val createGraphFactory by memoize {
    session.symbolProvider
      .getTopLevelFunctionSymbols(
        MetroIds.FqNames.metroRuntimePackage,
        MetroIds.Names.createGraphFactory,
      )
      .first()
  }

  val createDynamicGraph by memoize {
    session.symbolProvider
      .getTopLevelFunctionSymbols(
        MetroIds.FqNames.metroRuntimePackage,
        MetroIds.Names.createDynamicGraph,
      )
      .first()
  }

  val createDynamicGraphFactory by memoize {
    session.symbolProvider
      .getTopLevelFunctionSymbols(
        MetroIds.FqNames.metroRuntimePackage,
        MetroIds.Names.createDynamicGraphFactory,
      )
      .first()
  }

  val createGraphIntrinsicCallableIds by memoize {
    listOf(createGraph, createGraphFactory, createDynamicGraph, createDynamicGraphFactory)
      .associateBy { it.callableId }
  }

  val injectedFunctionClassClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.metroInjectedFunctionClass)
      as FirRegularClassSymbol
  }

  val callableMetadataClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.CallableMetadata)
      as FirRegularClassSymbol
  }

  val graphFactoryInvokeFunctionMarkerClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(
      MetroIds.ClassIds.GraphFactoryInvokeFunctionMarkerClass,
    ) as FirRegularClassSymbol
  }

  val composableClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.Composable)
      as FirRegularClassSymbol
  }

  val hiddenFromObjCClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.HiddenFromObjC)
      as FirRegularClassSymbol?
  }

  val jvmStaticClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.JvmStatic)
      as FirRegularClassSymbol?
  }

  val jsStaticClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.JsStatic)
      as FirRegularClassSymbol?
  }

  val stableClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.Stable)
      as FirRegularClassSymbol
  }

  val nonRestartableComposable by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.NonRestartableComposable)
      as FirRegularClassSymbol
  }

  val kClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(StandardClassIds.KClass)
      as FirRegularClassSymbol
  }

  val injectClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.metroInject)
      as FirRegularClassSymbol
  }

  val assistedClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.metroAssisted)
      as FirRegularClassSymbol
  }

  val assistedMarkerClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.metroAssistedMarker)
      as FirRegularClassSymbol
  }

  val providesClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.metroProvides)
      as FirRegularClassSymbol
  }

  val bindsClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.metroBinds)
      as FirRegularClassSymbol
  }

  val intoSetClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.metroIntoSet)
      as FirRegularClassSymbol
  }

  val intoMapClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.metroIntoMap)
      as FirRegularClassSymbol
  }

  val mapClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(StandardClassIds.Map)
      as FirRegularClassSymbol
  }

  val metroContributionClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.metroContribution)
      as FirRegularClassSymbol
  }

  val metroImplMarkerClassSymbol by memoize {
    session.symbolProvider.getClassLikeSymbolByClassId(MetroIds.ClassIds.metroImplMarker)
      as FirRegularClassSymbol
  }

  /**
   * @param diagnosticKey A string identifier for the category of diagnostic being generated. This
   *   will be treated as a prefix path segment. E.g. a key of "keys-populated" will result in
   *   <reports-folder>/keys-populated/<fileName>
   */
  internal inline fun writeDiagnostic(
    diagnosticKey: String,
    fileName: () -> String,
    text: () -> String,
  ) {
    if (session.isCli() && options.reportsEnabled) {
      options.reportsDir.value
        ?.createCompilerReport(createDiagnosticReportPath(diagnosticKey, fileName()))
        ?.writeText(text())
    }
  }

  companion object {
    fun getFactory(
      classIds: ClassIds,
      options: MetroOptions,
      compatContext: CompatContext,
      diagnostics: MetroDiagnostics,
      traceContext: TraceContext,
      loadExternalContributionExtensions:
        (FirSession, MetroOptions, CompatContext) -> List<MetroContributionExtension>,
    ) = Factory { session ->
      MetroFirBuiltIns(
        session,
        classIds,
        ExtensionPredicates(classIds, compatContext),
        options,
        compatContext,
        diagnostics,
        traceContext,
        loadExternalContributionExtensions,
      )
    }
  }
}

internal val FirSession.metroFirBuiltIns: MetroFirBuiltIns by FirSession.sessionComponentAccessor()

internal val FirSession.classIds: ClassIds
  get() = metroFirBuiltIns.classIds

internal val FirSession.predicates: ExtensionPredicates
  get() = metroFirBuiltIns.predicates

internal inline val FirSession.compatContext: CompatContext
  get() = metroFirBuiltIns.compatContext
