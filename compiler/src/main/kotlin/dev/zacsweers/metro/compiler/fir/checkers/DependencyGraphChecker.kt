// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.checkers

import dev.zacsweers.metro.compiler.ClassIds
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.fir.Keys
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics
import dev.zacsweers.metro.compiler.fir.MetroFirAnnotation
import dev.zacsweers.metro.compiler.fir.additionalScopesArgument
import dev.zacsweers.metro.compiler.fir.allAnnotations
import dev.zacsweers.metro.compiler.fir.allScopeClassIds
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.callableSymbols
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.findAssistedInjectConstructors
import dev.zacsweers.metro.compiler.fir.findInjectLikeConstructors
import dev.zacsweers.metro.compiler.fir.generators.findSamFunction
import dev.zacsweers.metro.compiler.fir.generators.graphCreatorName
import dev.zacsweers.metro.compiler.fir.hasOrigin
import dev.zacsweers.metro.compiler.fir.implements
import dev.zacsweers.metro.compiler.fir.implementsAny
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.isEffectivelyOpen
import dev.zacsweers.metro.compiler.fir.isGraphFactory
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.nestedClasses
import dev.zacsweers.metro.compiler.fir.qualifierAnnotation
import dev.zacsweers.metro.compiler.fir.requireContainingClassSymbol
import dev.zacsweers.metro.compiler.fir.resolvedAdditionalScopesClassIds
import dev.zacsweers.metro.compiler.fir.resolvedScopeClassId
import dev.zacsweers.metro.compiler.fir.scopeAnnotations
import dev.zacsweers.metro.compiler.fir.shouldCheckRuntimeTracingGraphInputs
import dev.zacsweers.metro.compiler.fir.toClassSymbolCompat
import dev.zacsweers.metro.compiler.fir.toSymbolCompat
import dev.zacsweers.metro.compiler.fir.validateApiDeclaration
import dev.zacsweers.metro.compiler.fir.validateBindingRef
import dev.zacsweers.metro.compiler.fir.validateInjectionSiteType
import dev.zacsweers.metro.compiler.graph.LifecycleDiagnosticMessages
import dev.zacsweers.metro.compiler.graph.SuspendDiagnosticMessages
import dev.zacsweers.metro.compiler.mapToSet
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.symbols.Symbols
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.diagnostics.reportOn
import org.jetbrains.kotlin.fir.FirExpectActualMatchingContext
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirClassChecker
import org.jetbrains.kotlin.fir.analysis.checkers.directOverriddenSymbolsSafe
import org.jetbrains.kotlin.fir.declarations.DirectDeclarationsAccess
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.constructors
import org.jetbrains.kotlin.fir.declarations.getAnnotationByClassId
import org.jetbrains.kotlin.fir.declarations.processAllDeclarations
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassIdSafe
import org.jetbrains.kotlin.fir.declarations.utils.classId
import org.jetbrains.kotlin.fir.declarations.utils.isAbstract
import org.jetbrains.kotlin.fir.declarations.utils.isCompanion
import org.jetbrains.kotlin.fir.declarations.utils.isInterface
import org.jetbrains.kotlin.fir.declarations.utils.isOverride
import org.jetbrains.kotlin.fir.declarations.utils.isSuspend
import org.jetbrains.kotlin.fir.dispatchReceiverClassLookupTagOrNull
import org.jetbrains.kotlin.fir.dispatchReceiverClassTypeOrNull
import org.jetbrains.kotlin.fir.expectActualMatchingContextFactory
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.resolve.firClassLike
import org.jetbrains.kotlin.fir.resolve.getContainingClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertySymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.types.ConeClassLikeType
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.fir.types.coneType
import org.jetbrains.kotlin.fir.types.isMarkedNullable
import org.jetbrains.kotlin.fir.types.isNothing
import org.jetbrains.kotlin.fir.types.isUnit
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.JsStandardClassIds
import org.jetbrains.kotlin.name.JvmStandardClassIds
import org.jetbrains.kotlin.name.StandardClassIds
import org.jetbrains.kotlin.platform.isJs
import org.jetbrains.kotlin.platform.jvm.isJvm

// TODO
//  - if graph is scoped, check that accessors have matching scopes
internal object DependencyGraphChecker : FirClassChecker(MppCheckerKind.Common) {

  context(context: CheckerContext, reporter: DiagnosticReporter)
  override fun check(declaration: FirClass) {
    declaration.source ?: return
    val session = context.session
    if (!declaration.isAnnotatedWithAny(session, session.classIds.graphLikeAnnotations)) return
    session.trace(name = { "DependencyGraphChecker(${declaration.classId})" }) {
      context(session.compatContext) { checkImpl(declaration) }
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter, compatContext: CompatContext)
  private fun checkImpl(declaration: FirClass) {
    val graphSource = declaration.source ?: return
    val session = context.session
    val classIds = session.classIds

    val dependencyGraphAnnos =
      declaration.annotationsIn(session, classIds.graphLikeAnnotations).toList().ifEmpty {
        return
      }

    if (dependencyGraphAnnos.size > 1) {
      dependencyGraphAnnos.forEach { anno ->
        reporter.reportOn(
          anno.source,
          MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
          "Only one @DependencyGraph-like annotation is allowed per class but found ${dependencyGraphAnnos.size}. Remove all but one of these annotations.",
        )
      }
      return
    }

    val dependencyGraphAnno = dependencyGraphAnnos.first()
    val graphAnnotationClassId = dependencyGraphAnno.toAnnotationClassIdSafe(session) ?: return
    if (graphAnnotationClassId in classIds.dependencyGraphAnnotations) {
      checkStaticCreatorCollisions(declaration)
    }
    if (
      graphAnnotationClassId in classIds.dependencyGraphAnnotations &&
        session.shouldCheckRuntimeTracingGraphInputs()
    ) {
      val hasFactory =
        declaration.symbol.nestedClasses().any { nestedClass ->
          nestedClass.isAnnotatedWithAny(session, classIds.dependencyGraphFactoryAnnotations)
        }
      if (!hasFactory) {
        reporter.reportOn(
          declaration.source,
          MetroDiagnostics.METRO_TRACE_ERROR,
          "Runtime tracing is enabled, so root dependency graphs must declare a `@DependencyGraph.Factory` that takes a `@Provides tracer: androidx.tracing.Tracer` input.",
        )
      }
    }

    // Ensure scope is defined if any additionalScopes are defined
    val scope =
      dependencyGraphAnno.resolvedScopeClassId(session)?.takeUnless {
        it == StandardClassIds.Nothing
      }
    val additionalScopes = dependencyGraphAnno.resolvedAdditionalScopesClassIds(session).orEmpty()
    if (additionalScopes.isNotEmpty() && scope == null) {
      reporter.reportOn(
        dependencyGraphAnno.additionalScopesArgument(session)?.source ?: dependencyGraphAnno.source,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "@${graphAnnotationClassId.shortClassName.asString()} should have a primary `scope` defined if `additionalScopes` are defined.",
      )
    }

    declaration.validateApiDeclaration(
      "${graphAnnotationClassId.shortClassName.asString()} declarations",
      checkConstructor = true,
    ) {
      return
    }

    // TODO dagger doesn't appear to error for this case to model off of
    for (constructor in declaration.constructors(session)) {
      if (constructor.valueParameterSymbols.isNotEmpty()) {
        reporter.reportOn(
          constructor.source,
          MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
          "Dependency graphs cannot have constructor parameters. Use @DependencyGraph.Factory instead.",
        )
        return
      }
    }

    if (graphAnnotationClassId in classIds.dependencyGraphAnnotations) {
      checkCompanionFactoryAccessor(declaration)
    }

    val aggregationScopes = dependencyGraphAnno.allScopeClassIds(session)
    val scopeAnnotations = mutableSetOf<MetroFirAnnotation>()
    scopeAnnotations += declaration.annotations.scopeAnnotations(session)

    val graphExtensionFactorySupertypes = mutableMapOf<FirTypeRef, FirClassLikeSymbol<*>>()

    // Returns true if checkImpl should bail after the supertype walk.
    fun walkSupertypes(): Boolean {
      for (supertypeRef in declaration.superTypeRefs) {
        val supertype = supertypeRef.coneType as? ConeClassLikeType ?: continue
        val supertypeClass = supertype.lookupTag.toSymbolCompat(session) ?: continue
        // Single-pass annotation walk: one trip resolves both flags instead of calling
        // `isAnnotatedWithAny` twice (once for graph-like, once for graph-extension-factory).
        // Walks `resolvedCompilerAnnotationsWithClassIds` to match `isAnnotatedWithAny`'s view.
        var isGraphLike = false
        var isGraphExtensionFactory = false
        for (anno in supertypeClass.resolvedCompilerAnnotationsWithClassIds) {
          val cid = anno.toAnnotationClassIdSafe(session) ?: continue
          if (cid in classIds.graphLikeAnnotations) {
            isGraphLike = true
          } else if (cid in classIds.graphExtensionFactoryAnnotations) {
            isGraphExtensionFactory = true
          }
        }
        if (isGraphLike) {
          reporter.reportOn(
            supertypeRef.source ?: declaration.source,
            MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
            "Graph class '${declaration.classId.asSingleFqName()}' may not directly extend graph class '${supertypeClass.classId.asSingleFqName()}'. Use @GraphExtension instead.",
          )
          return true
        }
        scopeAnnotations +=
          supertypeClass.resolvedAnnotationsWithArguments.scopeAnnotations(session)
        if (isGraphExtensionFactory) {
          graphExtensionFactorySupertypes[supertypeRef] = supertypeClass
        }
      }
      return false
    }

    val bailFromSupertypeWalk = session.trace({ "Walk supertypes" }) { walkSupertypes() }
    if (bailFromSupertypeWalk) return

    val closeability = declaration.graphCloseability()
    val isCloseable = closeability.isCloseable
    // SuspendCloseableGraph's generated close() awaits callbacks, which needs suspend support.
    val isSuspendCloseable = closeability.isSuspendCloseable
    if (isSuspendCloseable && !session.metroFirBuiltIns.options.enableSuspendProviders) {
      reporter.reportOn(
        declaration.source,
        MetroDiagnostics.SUSPEND_PROVIDERS_NOT_ENABLED,
        SuspendDiagnosticMessages.SUSPEND_PROVIDERS_NOT_ENABLED,
      )
    }

    // Check supertype extensions
    if (graphExtensionFactorySupertypes.isNotEmpty()) {
      fun validateGraphExtensions() {
        for ((supertypeRef, graphExtensionFactoryClass) in graphExtensionFactorySupertypes) {
          // Top-level @GraphExtension.Factory classes have no containing class. That's already
          // reported by DependencyGraphCreatorChecker; skip rather than crashing here.
          val graphExtensionClass =
            graphExtensionFactoryClass.getContainingClassSymbol() ?: continue
          validateGraphExtension(
            session = session,
            classIds = classIds,
            parentGraph = declaration,
            graphExtension = graphExtensionClass,
            source = supertypeRef.source,
            parentScopeAnnotations = scopeAnnotations,
            parentAggregationScopes = aggregationScopes,
          )
        }
      }
      session.trace({ "Validate graph extensions" }) { validateGraphExtensions() }
    }

    val implementedGraphExtensionCreators =
      graphExtensionFactorySupertypes.values.mapToSet { it.classId }

    val matchingContext =
      context.session.expectActualMatchingContextFactory.create(
        context.session,
        context.scopeSession,
        allowedWritingMemberExpectForActualMapping = true,
      )

    val callables = declaration.symbol.callableSymbols()
    val lifecycleCallbacks =
      callables.filterIsInstance<FirNamedFunctionSymbol>().filter { it.isLifecycleCallback() }
    // FIR merges contributions only into root graphs that don't opt out. Other graphs merge them in
    // IR, where a contribution that FIR can't see may make the graph closeable.
    val isRootGraph = graphAnnotationClassId in classIds.dependencyGraphAnnotations
    val optsOutOfFirMerging =
      declaration.isAnnotatedWithAny(session, setOf(Symbols.ClassIds.mergeContributionsInIr))
    val mergesContributionsInIr =
      optsOutOfFirMerging || session.metroFirBuiltIns.options.generateClassesInIr
    val mergesContributionsInFir = isRootGraph && !mergesContributionsInIr
    session.trace({ "Check lifecycle callbacks" }) {
      checkGraphLifecycle(declaration, lifecycleCallbacks, closeability, mergesContributionsInFir)
    }
    val lifecycleCallbackSet: Set<FirCallableSymbol<*>> = lifecycleCallbacks.toHashSet()

    // Members that create each graph extension directly, keyed by the extension class.
    val extensionCreationMembers = mutableMapOf<ClassId, MutableList<ExtensionCreationMember>>()

    fun walkCallables() {
      for (callable in callables) {
        // Metro generates close() for closeable graphs, so it's neither an accessor nor user code.
        if (isCloseable && callable.hasCloseSignature()) {
          // Compiled declarations have no FIR body, so check that close() is still abstract.
          if (!callable.isAbstract) {
            reporter.reportOn(
              declaration.source,
              MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
              LifecycleDiagnosticMessages.CLOSE_IS_GENERATED,
            )
          }
          continue
        }
        // Lifecycle callbacks have bodies and are checked above, so they aren't accessors.
        if (callable in lifecycleCallbackSet) {
          continue
        }
        val annotations = callable.metroAnnotations()

        val isEffectivelyOpen = with(session.compatContext) { callable.isEffectivelyOpen() }

        if (!isEffectivelyOpen && !annotations.isOptionalBinding) continue

        val isBindsOrProvides = annotations.isBinds || annotations.isProvides
        if (isBindsOrProvides) continue

        val isInherited =
          declaration.symbol.let {
            it is FirRegularClassSymbol && callable.isFakeOverride(it, matchingContext)
          }

        val suspendFunction = callable as? FirNamedFunctionSymbol
        val isSuspendAccessor =
          suspendFunction?.let {
            it.valueParameterSymbols.isEmpty() && it.isSuspend && !it.hasBody
          } == true
        if (!session.metroFirBuiltIns.options.enableSuspendProviders && isSuspendAccessor) {
          reporter.reportOn(
            if (isInherited) declaration.source else callable.source,
            MetroDiagnostics.SUSPEND_PROVIDERS_NOT_ENABLED,
            SuspendDiagnosticMessages.SUSPEND_PROVIDERS_NOT_ENABLED,
          )
          continue
        }

        // Check graph extensions
        val returnType = callable.resolvedReturnTypeRef.coneType

        // Check if it's a graph extension creator
        val returnTypeClassSymbol = returnType.toClassSymbolCompat(session)
        val isGraphExtensionCreator =
          returnTypeClassSymbol?.isAnnotatedWithAny(
            session,
            classIds.graphExtensionFactoryAnnotations,
          ) == true

        // Check for implicit graph extension factories (functions with parameters returning a
        // graph extension that are not overrides from @GraphExtension.Factory classes).
        // This check applies to both directly declared and inherited callables.
        val isGraphExtension =
          returnTypeClassSymbol?.isAnnotatedWithAny(session, classIds.graphExtensionAnnotations) ==
            true
        val isAbstract = callable.rawStatus.modality == Modality.ABSTRACT
        val functionWithParameters =
          (callable as? FirNamedFunctionSymbol)?.takeIf { it.valueParameterSymbols.isNotEmpty() }
        val directExtensionClass = returnTypeClassSymbol?.takeIf { isGraphExtension && isAbstract }

        if (directExtensionClass != null && functionWithParameters != null) {
          // Check that it's not from a @GraphExtension.Factory-annotated class.
          val isFromFactory =
            if (isInherited) {
              // For fake overrides, the symbol points to the original declaration,
              // so we can check the callable's containing class directly.
              callable
                .dispatchReceiverClassTypeOrNull()
                ?.toClassSymbolCompat(session)
                ?.isAnnotatedWithAny(session, classIds.graphExtensionFactoryAnnotations) == true
            } else {
              callable.isOverride &&
                callable.directOverriddenSymbolsSafe().any { overriddenSymbol ->
                  overriddenSymbol
                    .dispatchReceiverClassTypeOrNull()
                    ?.toClassSymbolCompat(session)
                    ?.isAnnotatedWithAny(session, classIds.graphExtensionFactoryAnnotations) == true
                }
            }
          if (!isFromFactory) {
            val isImplicitFactory =
              checkImplicitGraphExtensionFactory(
                function = functionWithParameters,
                graphExtension = directExtensionClass,
                parentGraph = declaration,
                isInherited = isInherited,
                parentScopeAnnotations = scopeAnnotations,
                parentAggregationScopes = aggregationScopes,
              )
            if (isImplicitFactory) {
              extensionCreationMembers
                .getOrPut(directExtensionClass.classId, ::mutableListOf)
                .add(ExtensionCreationMember(callable, isInherited, hasParameters = true))
            }
          }
          continue
        }

        // Abstract accessors that return the extension directly also create it.
        if (directExtensionClass != null) {
          extensionCreationMembers
            .getOrPut(directExtensionClass.classId, ::mutableListOf)
            .add(ExtensionCreationMember(callable, isInherited, hasParameters = false))
        }

        // For all other checks, only process directly declared callables
        if (isInherited) continue

        if (isGraphExtensionCreator) {
          val graphExtensionClass =
            with(session.compatContext) { returnTypeClassSymbol.requireContainingClassSymbol() }
          validateGraphExtension(
            session = session,
            classIds = classIds,
            parentGraph = declaration,
            graphExtension = graphExtensionClass,
            source = callable.source,
            parentScopeAnnotations = scopeAnnotations,
            parentAggregationScopes = aggregationScopes,
          )
          continue
        } else if (callable.isOverride) {
          // If it's an optionaldep, ensure annotations are propagated
          if (!annotations.isOptionalBinding) {
            callable.directOverriddenSymbolsSafe().forEach { overridden ->
              if (overridden.metroAnnotations().isOptionalBinding) {
                reporter.reportOn(
                  callable.source,
                  MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                  "'${callable.name}' overrides a declaration annotated `@OptionalBinding`, you must propagate these annotations to overrides.",
                )
              }
            }
          }

          val graphExtensionClass =
            callable.directOverriddenSymbolsSafe().firstNotNullOfOrNull { overriddenSymbol ->
              overriddenSymbol
                .dispatchReceiverClassTypeOrNull()
                ?.toClassSymbolCompat(session)
                ?.takeIf {
                  it.isAnnotatedWithAny(session, classIds.graphExtensionFactoryAnnotations)
                }
            }
          if (graphExtensionClass != null) {
            validateGraphExtension(
              session = session,
              classIds = classIds,
              parentGraph = declaration,
              graphExtension = graphExtensionClass,
              source = callable.source,
              parentScopeAnnotations = scopeAnnotations,
              parentAggregationScopes = aggregationScopes,
            )
            continue
          }
        }

        // Abstract members that return an @AssistedInject class create it directly.
        // Binds-like members declare bindings instead, like IR's isBindsLike. @Binds is skipped
        // above.
        val isBindsLike = annotations.isMultibinds || annotations.isBindsOptionalOf
        val isImplicitAssistedFactory =
          !isBindsLike &&
            checkImplicitAssistedFactoryMember(
              callable = callable,
              returnTypeClassSymbol = returnTypeClassSymbol,
              isOptionalBinding = annotations.isOptionalBinding,
              graphSource = graphSource,
            )
        if (isImplicitAssistedFactory) {
          continue
        }

        when {
          isGraphExtension -> {
            // Functions with parameters are already handled above as implicit factories.
            // Check if that extension has a creator. If so, we either must implement that creator
            // or it's an error because they need to use it.
            val creator =
              returnTypeClassSymbol.nestedClasses().firstOrNull { nestedClass ->
                nestedClass.isAnnotatedWithAny(session, classIds.graphExtensionFactoryAnnotations)
              }
            when {
              creator != null -> {
                // Final check - make sure this callable belongs to that extension
                val belongsToExtension =
                  callable.isOverride &&
                    creator.classId !in implementedGraphExtensionCreators &&
                    callable.directOverriddenSymbolsSafe().any {
                      it.dispatchReceiverClassLookupTagOrNull()?.classId == creator.classId
                    }
                if (!belongsToExtension) {
                  reporter.reportOn(
                    callable.source,
                    MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                    "Graph extension '${returnTypeClassSymbol.classId.asSingleFqName()}' has a creator type '${creator.classId.asSingleFqName()}' that must be used to create its instances. Either make '${declaration.classId.asSingleFqName()}' implement '${creator.classId.asSingleFqName()}' or expose an accessor for '${creator.classId.asSingleFqName()}' instead of '${returnTypeClassSymbol.classId.asSingleFqName()}' directly.",
                  )
                }
              }

              callable.contextParameterSymbols.isNotEmpty() -> {
                callable.contextParameterSymbols.forEach { parameter ->
                  reporter.reportOn(
                    parameter.source,
                    MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                    "Graph extension accessors may not have context parameters.",
                  )
                }
              }

              callable.receiverParameterSymbol != null -> {
                reporter.reportOn(
                  callable.receiverParameterSymbol!!.source,
                  MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                  "Graph extension accessors may not have extension receivers. Use `@GraphExtension.Factory` instead.",
                )
              }
            }
          }

          callable is FirPropertySymbol ||
            callable is FirNamedFunctionSymbol && callable.valueParameterSymbols.isEmpty() -> {
            // Functions with no params are accessors
            if (callable is FirPropertySymbol && callable.isVar) {
              reporter.reportOn(
                callable.source,
                MetroDiagnostics.DEPENDENCY_GRAPH_MUTABLE_PROPERTY,
                "Graph accessor properties cannot be var. Either make it a val or implement its getter and setter.",
              )
            }

            callable.validateBindingRef(annotations)

            val hasBody =
              when (callable) {
                is FirPropertySymbol -> callable.getterSymbol?.hasBody == true
                is FirNamedFunctionSymbol -> callable.hasBody
                else -> false
              }

            if (annotations.isOptionalBinding) {
              callable.checkOptionalDepAccessor(isEffectivelyOpen, hasBody)
            } else if (hasBody) {
              continue
            }

            val returnType = callable.resolvedReturnTypeRef.coneType
            if (returnType.isUnit) {
              reporter.reportOn(
                callable.resolvedReturnTypeRef.source ?: callable.source,
                MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                "Graph accessor members must have a return type and cannot be Unit.",
              )
            } else if (returnType.isNothing) {
              reporter.reportOn(
                callable.source,
                MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                "Graph accessor members cannot return Nothing.",
              )
            }

            validateInjectionSiteType(
              session,
              callable.resolvedReturnTypeRef,
              callable.qualifierAnnotation(session),
              callable.source,
              isAccessor = true,
              isOptionalBinding = annotations.isOptionalBinding,
            )

            val scopeAnnotations = callable.allAnnotations().scopeAnnotations(session)
            for (scopeAnnotation in scopeAnnotations) {
              reporter.reportOn(scopeAnnotation.fir.source, MetroDiagnostics.SCOPED_GRAPH_ACCESSOR)
            }
          }

          callable is FirNamedFunctionSymbol && callable.valueParameterSymbols.isNotEmpty() -> {
            // Functions with params are possibly injectors
            if (!callable.resolvedReturnTypeRef.coneType.isUnit) {
              reporter.reportOn(
                callable.resolvedReturnTypeRef.source,
                MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                "Inject functions must not return anything other than Unit. Abstract graph " +
                  "functions with parameters can also return a class with an `@AssistedInject` " +
                  "constructor whose `@Assisted` parameters match them.",
              )
            }

            // If it has one param, it's an injector
            when (callable.valueParameterSymbols.size) {
              1 -> {
                val parameter = callable.valueParameterSymbols[0]
                val clazz = parameter.resolvedReturnTypeRef.firClassLike(session) ?: continue
                val classSymbol = clazz.symbol as? FirClassSymbol<*> ?: continue
                val isInjected = classSymbol.findInjectLikeConstructors(session).isNotEmpty()

                parameter.validateBindingRef(annotations)

                if (isInjected) {
                  reporter.reportOn(
                    parameter.source,
                    MetroDiagnostics.SUSPICIOUS_MEMBER_INJECT_FUNCTION,
                    "Injected class '${clazz.classId.asSingleFqName()}' is constructor-injected and can be instantiated by Metro directly, so this inject function is unnecessary.",
                  )
                }

                if (annotations.isOptionalBinding) {
                  reporter.reportOn(
                    callable.source,
                    MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                    "Injector functions cannot be annotated with @OptionalBinding.",
                  )
                }
                parameter
                  .annotationsIn(session, session.classIds.optionalBindingAnnotations)
                  .firstOrNull()
                  ?.let {
                    reporter.reportOn(
                      it.source ?: parameter.source,
                      MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                      "Injector function parameters cannot be annotated with @OptionalBinding.",
                    )
                  }
              }
              // > 1
              else -> {
                // TODO Not actually sure what dagger does. Maybe we should support this?
                reporter.reportOn(
                  callable.source,
                  MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
                  "Inject functions must have exactly one parameter.",
                )
              }
            }
          }
        }
      }
    }

    session.trace({ "Walk callables" }) { walkCallables() }

    reportDuplicateExtensionCreationMembers(declaration, extensionCreationMembers)
  }

  /** A graph member that creates a graph extension directly. */
  private class ExtensionCreationMember(
    val callable: FirCallableSymbol<*>,
    val isInherited: Boolean,
    val hasParameters: Boolean,
  )

  /**
   * Checks an abstract graph function with parameters that returns a graph extension directly.
   *
   * When the extension has no `@GraphExtension.Factory`, the function is an implicit factory for
   * it. Its parameters follow the same rules as a factory's create function. When the extension has
   * a factory, the factory must be used instead. Inherited functions report on [parentGraph].
   *
   * Returns true if [function] is a valid implicit factory shape.
   */
  context(context: CheckerContext, reporter: DiagnosticReporter, compatContext: CompatContext)
  private fun checkImplicitGraphExtensionFactory(
    function: FirNamedFunctionSymbol,
    graphExtension: FirClassSymbol<*>,
    parentGraph: FirClass,
    isInherited: Boolean,
    parentScopeAnnotations: Set<MetroFirAnnotation>,
    parentAggregationScopes: Set<ClassId>,
  ): Boolean {
    val session = context.session
    val classIds = session.classIds
    val source =
      if (isInherited) {
        parentGraph.source
      } else {
        function.source
      }
    val extensionName = graphExtension.classId.asSingleFqName()

    val factory =
      graphExtension.nestedClasses().firstOrNull { nestedClass ->
        nestedClass.isAnnotatedWithAny(session, classIds.graphExtensionFactoryAnnotations)
      }
    if (factory != null) {
      val factoryName = factory.classId.asSingleFqName()
      reporter.reportOn(
        source,
        MetroDiagnostics.GRAPH_EXTENSION_FACTORY_REQUIRED,
        "Graph extension '$extensionName' has a creator type '$factoryName' that must be used to create its instances. Make '${parentGraph.classId.asSingleFqName()}' implement '$factoryName' or expose an accessor for '$factoryName' instead of declaring '${function.name}' with parameters.",
      )
      return false
    }

    for (parameter in function.contextParameterSymbols) {
      val parameterSource =
        if (isInherited) {
          source
        } else {
          parameter.source
        }
      reporter.reportOn(
        parameterSource,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "Graph extension factory functions may not have context parameters.",
      )
    }

    val receiver = function.receiverParameterSymbol
    if (receiver != null) {
      val receiverSource =
        if (isInherited) {
          source
        } else {
          receiver.source
        }
      reporter.reportOn(
        receiverSource,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "Graph extension factory functions may not have extension receivers.",
      )
    }

    if (function.typeParameterSymbols.isNotEmpty()) {
      reporter.reportOn(
        source,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "Graph extension factory functions may not have type parameters.",
      )
    }

    // Suspend creators of closeable graphs await suspend init callbacks, which needs suspend
    // support.
    val createsCloseableGraph = graphExtension.implementsAny(session, MetroClassIds.lifecycleGraphs)
    val suspendCreatesCloseableGraph = function.isSuspend && createsCloseableGraph
    val suspendProvidersDisabled = !session.metroFirBuiltIns.options.enableSuspendProviders
    if (suspendCreatesCloseableGraph && suspendProvidersDisabled) {
      reporter.reportOn(
        source,
        MetroDiagnostics.SUSPEND_PROVIDERS_NOT_ENABLED,
        SuspendDiagnosticMessages.SUSPEND_PROVIDERS_NOT_ENABLED,
      )
    }

    validateGraphExtension(
      session = session,
      classIds = classIds,
      parentGraph = parentGraph,
      graphExtension = graphExtension,
      source = source,
      parentScopeAnnotations = parentScopeAnnotations,
      parentAggregationScopes = parentAggregationScopes,
    )

    val functionLabel =
      if (isInherited) {
        "Inherited graph extension factory function '${function.name}'"
      } else {
        "Graph extension factory function"
      }
    DependencyGraphCreatorChecker.checkCreatorParameters(
      parameters = function.valueParameterSymbols,
      targetGraphClassId = graphExtension.classId,
      wording =
        DependencyGraphCreatorChecker.CreatorParameterWording(
          function = functionLabel,
          declarations = "Graph extension factory functions",
        ),
      containerSource = parentGraph.source,
      isDeclaredInContainer = !isInherited,
    )

    return true
  }

  /**
   * Reports graph extensions that a parent creates through more than one member when one of those
   * members has parameters.
   *
   * Metro generates one implementation of an extension per parent graph. An implicit factory's
   * parameters become that implementation's constructor parameters, so no other member can create
   * it. Several accessors without parameters are still fine.
   */
  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun reportDuplicateExtensionCreationMembers(
    parentGraph: FirClass,
    membersByExtension: Map<ClassId, List<ExtensionCreationMember>>,
  ) {
    for ((extensionClassId, members) in membersByExtension) {
      val hasImplicitFactory = members.any { it.hasParameters }
      val hasMultipleMembers = members.size > 1
      if (!hasImplicitFactory || !hasMultipleMembers) {
        continue
      }

      val memberNames = members.joinToString { "'${it.callable.name}'" }
      val message =
        "'${parentGraph.classId.asSingleFqName()}' declares multiple members that create graph extension '${extensionClassId.asSingleFqName()}': $memberNames. A graph extension without a @GraphExtension.Factory can only have one creation member in a parent graph when that member has parameters. Remove all but one of them."

      var reportedOnParent = false
      for (member in members) {
        if (!member.isInherited) {
          reporter.reportOn(
            member.callable.source,
            MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
            message,
          )
        } else if (!reportedOnParent) {
          reporter.reportOn(parentGraph.source, MetroDiagnostics.DEPENDENCY_GRAPH_ERROR, message)
          reportedOnParent = true
        }
      }
    }
  }

  /**
   * Checks a directly declared graph member that creates an `@AssistedInject` class.
   *
   * An abstract member whose return type is exactly a class with an `@AssistedInject` constructor
   * acts as an assisted factory function for that class. Its value parameters must match the
   * constructor's `@Assisted` parameters. A property or no-arg function only fits a target with no
   * `@Assisted` parameters. Members with bodies, nullable or wrapped return types, and qualified
   * accessors don't have this shape. Qualified accessors request a separately provided binding.
   *
   * Returns true if [callable] has this shape, so the caller skips accessor and injector checks.
   */
  context(context: CheckerContext, reporter: DiagnosticReporter, compatContext: CompatContext)
  private fun checkImplicitAssistedFactoryMember(
    callable: FirCallableSymbol<*>,
    returnTypeClassSymbol: FirClassSymbol<*>?,
    isOptionalBinding: Boolean,
    graphSource: KtSourceElement,
  ): Boolean {
    if (returnTypeClassSymbol == null) {
      return false
    }

    if (!callable.isAbstract) {
      return false
    }

    val returnType = callable.resolvedReturnTypeRef.coneType
    if (returnType.isMarkedNullable) {
      return false
    }

    val session = context.session
    val injectConstructor =
      returnTypeClassSymbol.findAssistedInjectConstructors(session, checkClass = true).firstOrNull()
    if (injectConstructor == null) {
      return false
    }

    val function = callable as? FirNamedFunctionSymbol
    val parameters = function?.valueParameterSymbols.orEmpty()
    val qualifier = callable.qualifierAnnotation(session)
    val isQualifiedAccessor = qualifier != null && parameters.isEmpty()
    if (isQualifiedAccessor) {
      return false
    }

    // Reject member shapes the generated implementation can't support.
    if (callable.typeParameterSymbols.isNotEmpty()) {
      reporter.reportOn(
        callable.source,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "Graph members that return an @AssistedInject class cannot have type parameters.",
      )
    }

    for (parameter in callable.contextParameterSymbols) {
      reporter.reportOn(
        parameter.source,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "Graph members that return an @AssistedInject class cannot have context parameters.",
      )
    }

    val receiver = callable.receiverParameterSymbol
    if (receiver != null) {
      reporter.reportOn(
        receiver.source,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "Graph members that return an @AssistedInject class cannot have extension receivers.",
      )
    }

    if (qualifier != null) {
      reporter.reportOn(
        qualifier.fir.source ?: callable.source,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "Graph functions that return an @AssistedInject class cannot have qualifier annotations.",
      )
    }

    if (isOptionalBinding) {
      reporter.reportOn(
        callable.source,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "Graph members that return an @AssistedInject class cannot be annotated with @OptionalBinding.",
      )
    }

    if (function?.isSuspend == true) {
      reporter.reportOn(
        callable.source,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "Graph functions that return an @AssistedInject class cannot be suspend. Use a suspend function on an @AssistedFactory instead.",
      )
    }

    if (callable is FirPropertySymbol && callable.isVar) {
      reporter.reportOn(
        callable.source,
        MetroDiagnostics.DEPENDENCY_GRAPH_MUTABLE_PROPERTY,
        "Graph accessor properties cannot be var. Either make it a val or implement its getter and setter.",
      )
    }

    // Each call creates a new instance, so a scope can't apply here.
    val scopeAnnotations = callable.allAnnotations().scopeAnnotations(session)
    for (scopeAnnotation in scopeAnnotations) {
      reporter.reportOn(scopeAnnotation.fir.source, MetroDiagnostics.SCOPED_GRAPH_ACCESSOR)
    }

    AssistedInjectChecker.checkAssistedParametersMatch(
      session = session,
      targetClass = returnTypeClassSymbol,
      injectConstructor = injectConstructor,
      returnType = returnType,
      parameters = parameters,
      memberName = callable.name.asString(),
      memberSource = callable.source,
      containerSource = graphSource,
      isDeclaredInContainer = true,
      wording =
        AssistedInjectChecker.AssistedParameterMatchWording.GraphMember(
          isProperty = callable is FirPropertySymbol,
        ),
    )

    return true
  }

  /**
   * Reports a no-arg `factory()` function declared in a graph's companion object when Metro
   * generates one there.
   *
   * Metro generates `factory()` when the graph factory is an abstract class or the companion
   * doesn't implement it. A user declaration with the same signature would clash with it. Other
   * `factory` overloads are fine. Modes without companion creators don't generate it.
   */
  @OptIn(DirectDeclarationsAccess::class)
  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun checkCompanionFactoryAccessor(declaration: FirClass) {
    val session = context.session
    if (!session.metroFirBuiltIns.options.companionMode.generatesCompanionCreators) {
      return
    }
    val nestedClasses = declaration.symbol.nestedClasses()
    val companion = nestedClasses.firstOrNull { it.isCompanion } ?: return
    val creator =
      nestedClasses.firstOrNull {
        it.isAnnotatedWithAny(session, session.classIds.dependencyGraphFactoryAnnotations)
      } ?: return
    if (companion.implements(creator.classId, session)) {
      return
    }

    for (function in companion.declarationSymbols.filterIsInstance<FirNamedFunctionSymbol>()) {
      val isFactoryName = function.name == Symbols.Names.factory
      val hasNoInputs = function.valueParameterSymbols.isEmpty()
      val hasNoReceiver = function.receiverParameterSymbol == null
      if (isFactoryName && hasNoInputs && hasNoReceiver) {
        reporter.reportOn(
          function.source,
          MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
          "Metro generates a `factory()` function in this companion object that returns `${creator.classId.shortClassName}`. Remove this function or give it parameters.",
        )
      }
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun validateGraphExtension(
    session: FirSession,
    classIds: ClassIds,
    parentGraph: FirClass,
    source: KtSourceElement?,
    graphExtension: FirClassLikeSymbol<*>,
    parentAggregationScopes: Set<ClassId>,
    parentScopeAnnotations: Set<MetroFirAnnotation>,
  ) {
    val dependencyGraphAnno =
      graphExtension.resolvedCompilerAnnotationsWithClassIds
        .annotationsIn(session, classIds.graphExtensionAnnotations)
        .firstOrNull()

    val targetGraphScopes = dependencyGraphAnno?.allScopeClassIds(session).orEmpty()
    val targetGraphScopeAnnotations =
      graphExtension.resolvedCompilerAnnotationsWithClassIds.scopeAnnotations(session).toSet()

    when {
      targetGraphScopes.isNotEmpty() -> {
        val overlaps = parentAggregationScopes.intersect(targetGraphScopes)
        if (overlaps.isNotEmpty()) {
          reporter.reportOn(
            source ?: parentGraph.source,
            MetroDiagnostics.GRAPH_CREATORS_ERROR,
            buildString {
              appendLine(
                "Graph extension '${graphExtension.classId.asSingleFqName()}' has overlapping aggregation scopes with parent graph '${parentGraph.classId.asSingleFqName()}':",
              )
              for (overlap in overlaps) {
                append("- ")
                appendLine(overlap.asSingleFqName().asString())
              }
            },
          )
        }
      }

      targetGraphScopeAnnotations.isNotEmpty() -> {
        val overlaps = parentScopeAnnotations.intersect(targetGraphScopeAnnotations)
        if (overlaps.isNotEmpty()) {
          reporter.reportOn(
            source ?: parentGraph.source,
            MetroDiagnostics.GRAPH_CREATORS_ERROR,
            buildString {
              appendLine(
                "Graph extension '${graphExtension.classId.asSingleFqName()}' has overlapping scope annotations with parent graph '${parentGraph.classId.asSingleFqName()}':",
              )
              for (overlap in overlaps) {
                append("- ")
                appendLine(overlap.simpleString())
              }
            },
          )
          return
        }
      }
    }
  }

  context(reporter: DiagnosticReporter, context: CheckerContext)
  private fun FirCallableSymbol<*>.checkOptionalDepAccessor(
    isEffectivelyOpen: Boolean,
    hasBody: Boolean,
  ) {
    if (!isEffectivelyOpen) {
      reporter.reportOn(
        source,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "@OptionalBinding accessors must be open or abstract.",
      )
    }

    // Must have a body
    if (!hasBody) {
      reporter.reportOn(
        source,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "@OptionalBinding accessors must have a default body.",
      )
    }
  }

  private fun FirCallableSymbol<*>.isFakeOverride(
    containingClass: FirRegularClassSymbol,
    matchingContext: FirExpectActualMatchingContext,
  ): Boolean {
    return with(matchingContext) { this@isFakeOverride.isFakeOverride(containingClass) }
  }

  /** Reports static functions that share a generated graph creator's platform signature. */
  context(context: CheckerContext, reporter: DiagnosticReporter, compatContext: CompatContext)
  private fun checkStaticCreatorCollisions(graph: FirClass) {
    val session = context.session
    val companionMode = session.metroFirBuiltIns.options.companionMode
    if (!companionMode.generatesBlockCreators) {
      return
    }

    val nestedClasses = graph.symbol.nestedClasses()
    val factory = nestedClasses.firstOrNull { it.isGraphFactory(session) }
    val sam =
      if (factory?.isInterface == true) {
        factory.findSamFunction(session) ?: return
      } else {
        null
      }

    val creatorName = graphCreatorName(factory, sam)

    val creatorParameters =
      if (sam != null) {
        val contextParameterTypes = sam.contextParameterSymbols.map { it.resolvedReturnType }
        val valueParameterTypes = sam.valueParameterSymbols.map { it.resolvedReturnType }
        contextParameterTypes + valueParameterTypes
      } else {
        emptyList()
      }

    val platform = session.moduleData.platform
    val isJvm = platform.isJvm()
    val (staticAnnotation, nameAnnotation) =
      when {
        isJvm -> Symbols.ClassIds.JvmStatic to JvmStandardClassIds.Annotations.JvmName
        platform.isJs() -> Symbols.ClassIds.JsStatic to JsStandardClassIds.Annotations.JsName
        else -> null to null
      }

    // The instance member scope excludes source declarations in companion blocks.
    val candidates = mutableListOf<FirNamedFunctionSymbol>()
    graph.processAllDeclarations(session) { symbol ->
      if (
        symbol is FirNamedFunctionSymbol &&
          with(compatContext) { symbol.isCompanionBlockMemberCompat }
      ) {
        candidates += symbol
      }
    }

    if (staticAnnotation != null) {
      val companion = nestedClasses.firstOrNull { it.isCompanion }
      val functions =
        companion?.callableSymbols().orEmpty().filterIsInstance<FirNamedFunctionSymbol>()
      for (function in functions) {
        if (function.getAnnotationByClassId(staticAnnotation, session) != null) {
          candidates += function
        }
      }
    }

    for (function in candidates) {
      val isGeneratedCreator =
        function.hasOrigin(
          Keys.MetroGraphCreatorsObjectInvokeDeclaration,
          Keys.MetroGraphFactoryCompanionGetter,
        )
      if (isGeneratedCreator) {
        continue
      }

      val source = function.source ?: continue
      val renamed = nameAnnotation?.let { function.getAnnotationByClassId(it, session) }
      val emittedName =
        with(compatContext) { renamed?.getStringArgumentCompat("name".asName(), session) }
      // Kotlin resolves block members by source name. Platforms use the @JvmName or @JsName.
      val isBlockMember = with(compatContext) { function.isCompanionBlockMemberCompat }
      val hasSourceConflict = isBlockMember && function.name == creatorName
      val platformName = emittedName ?: function.name.asString()
      val hasPlatformNameConflict = platformName == creatorName.asString()
      val sharesCreatorName = hasSourceConflict || hasPlatformNameConflict
      if (!sharesCreatorName) {
        continue
      }

      val platformParameters = buildList {
        addAll(function.contextParameterSymbols.map { it.resolvedReturnType })
        function.resolvedReceiverType?.let { add(it) }
        addAll(function.valueParameterSymbols.map { it.resolvedReturnType })
      }
      // This compares Kotlin types. The JVM backend reports clashes that only appear after erasure.
      val hasSameParameters = platformParameters == creatorParameters
      if (!hasSameParameters) {
        continue
      }

      val graphName = graph.classId.relativeClassName.asString()
      val location =
        if (isBlockMember) {
          "companion block"
        } else {
          "companion object"
        }
      val creatorLocation =
        if (isBlockMember) {
          "the same companion block"
        } else {
          "$graphName's companion block"
        }
      val renamedNote =
        if (emittedName != null) {
          val platformNameLabel =
            if (isJvm) {
              "JVM name"
            } else {
              "JS name"
            }
          " (with $platformNameLabel `$emittedName`)"
        } else {
          ""
        }
      reporter.reportOn(
        source,
        MetroDiagnostics.DEPENDENCY_GRAPH_ERROR,
        "Function `${function.name}`$renamedNote in $graphName's $location has the same platform signature as the graph creator `$creatorName` that Metro generates in $creatorLocation. Change its name or parameters, or use a different `companion-mode`.",
      )
    }
  }
}
