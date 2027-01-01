// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.checkers

import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.ProviderValue
import dev.zacsweers.metro.compiler.fir.FirContextualTypeKey
import dev.zacsweers.metro.compiler.fir.FirTypeKey
import dev.zacsweers.metro.compiler.fir.MetroFirAnnotation
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.collectTypeParameterSymbols
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.coneTypeIfResolved
import dev.zacsweers.metro.compiler.fir.diagnosticString
import dev.zacsweers.metro.compiler.fir.effectiveVisibility
import dev.zacsweers.metro.compiler.fir.findInjectConstructors
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.isBindingContainer
import dev.zacsweers.metro.compiler.fir.isCompanion
import dev.zacsweers.metro.compiler.fir.isConst
import dev.zacsweers.metro.compiler.fir.isIde
import dev.zacsweers.metro.compiler.fir.isInline
import dev.zacsweers.metro.compiler.fir.isIntrinsicType
import dev.zacsweers.metro.compiler.fir.isOverride
import dev.zacsweers.metro.compiler.fir.isSuspend
import dev.zacsweers.metro.compiler.fir.metroDiagnostics
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.render
import dev.zacsweers.metro.compiler.fir.reportOn
import dev.zacsweers.metro.compiler.fir.scopeAnnotations
import dev.zacsweers.metro.compiler.fir.toClassSymbolCompat
import dev.zacsweers.metro.compiler.fir.usesContributionProviderPath
import dev.zacsweers.metro.compiler.fir.validateBindingSource
import dev.zacsweers.metro.compiler.fir.validateInjectionSiteType
import dev.zacsweers.metro.compiler.fir.visibility
import dev.zacsweers.metro.compiler.graph.DerivedBindingDiagnosticMessages
import dev.zacsweers.metro.compiler.graph.SuspendDiagnosticMessages
import dev.zacsweers.metro.compiler.inlineUnscopedProviderValue
import dev.zacsweers.metro.compiler.memoize
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.KtFakeSourceElementKind
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.descriptors.EffectiveVisibility
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.descriptors.Visibility
import org.jetbrains.kotlin.descriptors.annotations.AnnotationUseSiteTarget
import org.jetbrains.kotlin.descriptors.isObject
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.classKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirCallableDeclarationChecker
import org.jetbrains.kotlin.fir.analysis.checkers.directOverriddenSymbolsSafe
import org.jetbrains.kotlin.fir.analysis.checkers.fullyExpandedClassId
import org.jetbrains.kotlin.fir.containingClassLookupTag
import org.jetbrains.kotlin.fir.correspondingProperty
import org.jetbrains.kotlin.fir.declarations.DirectDeclarationsAccess
import org.jetbrains.kotlin.fir.declarations.FirBackingField
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclaration
import org.jetbrains.kotlin.fir.declarations.FirConstructor
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.FirProperty
import org.jetbrains.kotlin.fir.declarations.FirPropertyAccessor
import org.jetbrains.kotlin.fir.declarations.FirReceiverParameter
import org.jetbrains.kotlin.fir.declarations.FirValueParameter
import org.jetbrains.kotlin.fir.declarations.getAnnotationByClassId
import org.jetbrains.kotlin.fir.declarations.hasAnnotation
import org.jetbrains.kotlin.fir.declarations.toAnnotationClass
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassId
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassIdSafe
import org.jetbrains.kotlin.fir.declarations.utils.isExtension
import org.jetbrains.kotlin.fir.declarations.utils.nameOrSpecialName
import org.jetbrains.kotlin.fir.expressions.FirBlock
import org.jetbrains.kotlin.fir.expressions.FirClassReferenceExpression
import org.jetbrains.kotlin.fir.expressions.FirExpression
import org.jetbrains.kotlin.fir.expressions.FirFunctionCall
import org.jetbrains.kotlin.fir.expressions.FirGetClassCall
import org.jetbrains.kotlin.fir.expressions.FirLiteralExpression
import org.jetbrains.kotlin.fir.expressions.FirPropertyAccessExpression
import org.jetbrains.kotlin.fir.expressions.FirResolvedQualifier
import org.jetbrains.kotlin.fir.expressions.FirReturnExpression
import org.jetbrains.kotlin.fir.expressions.FirThisReceiverExpression
import org.jetbrains.kotlin.fir.expressions.toResolvedCallableSymbol
import org.jetbrains.kotlin.fir.propertyIfAccessor
import org.jetbrains.kotlin.fir.references.toResolvedCallableSymbol
import org.jetbrains.kotlin.fir.resolve.getContainingClassSymbol
import org.jetbrains.kotlin.fir.symbols.FirBasedSymbol
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirEnumEntrySymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertyAccessorSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertySymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirTypeParameterSymbol
import org.jetbrains.kotlin.fir.types.ConeDefinitelyNotNullType
import org.jetbrains.kotlin.fir.types.ConeTypeParameterType
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.fir.types.classId
import org.jetbrains.kotlin.fir.types.coneType
import org.jetbrains.kotlin.fir.types.coneTypeOrNull
import org.jetbrains.kotlin.fir.types.isList
import org.jetbrains.kotlin.fir.types.isSet
import org.jetbrains.kotlin.fir.types.isSubtypeOf
import org.jetbrains.kotlin.fir.types.renderReadableWithFqNames
import org.jetbrains.kotlin.fir.types.resolvedType
import org.jetbrains.kotlin.fir.types.type
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.StandardClassIds

// Metro generates wrappers like Provider, Lazy, and Function0 (when `enableFunctionProviders` is
// on). Returning one from `@Provides` or using one as a function contribution's bound type would
// silently double-wrap the binding. Mirrors Dagger's BindingElementValidator.checkFrameworkType.
context(context: CheckerContext, reporter: DiagnosticReporter)
internal fun FirCallableDeclaration.rejectIntrinsicBinding(
  typeRef: FirTypeRef,
  source: KtSourceElement,
  contributionAnnotation: ClassId? = null,
): Boolean {
  val session = context.session
  val type = typeRef.coneTypeOrNull ?: return false
  val returnClassId = type.fullyExpandedClassId(session)
  if (!returnClassId.isIntrinsicType(session)) {
    return false
  }

  val annotationName =
    contributionAnnotation
      ?: annotationsIn(session, session.classIds.providesAnnotations)
        .firstOrNull()
        ?.toAnnotationClassId(session)
  val name = annotationName?.shortClassName?.asString() ?: "Provides"
  val base =
    "`@$name` declarations may not return intrinsic types, but " +
      "`$nameOrSpecialName` returns `${type.render(short = true)}`. " +
      "Remove the wrapper and let Metro provide the underlying type directly."
  val message =
    if (with(session.classIds) { returnClassId.isFunction0Like }) {
      base +
        " Note: `enableFunctionProviders` is enabled, so parameter-less Kotlin function types are treated as provider types by Metro and cannot be unique bindings on the graph."
    } else {
      base
    }

  reporter.reportOn(typeRef.source ?: source, metroDiagnostics.INTRINSIC_BINDING_ERROR, message)
  return true
}

internal object BindingContainerCallableChecker :
  FirCallableDeclarationChecker(MppCheckerKind.Common) {
  context(context: CheckerContext, reporter: DiagnosticReporter)
  override fun check(declaration: FirCallableDeclaration) {
    // Properties include annotations on their accessors and backing fields.
    val isPropertyPart = declaration is FirPropertyAccessor || declaration is FirBackingField
    if (declaration is FirValueParameter || isPropertyPart) {
      return
    }

    val source = declaration.source ?: return
    val session = context.session
    // Single-pass annotation extraction. checkImpl reuses this so we don't walk the annotation
    // list more than once per call.
    val annotations = declaration.symbol.metroAnnotations()
    // Constructors are handled by checkImpl based on whether their containing class is a binding
    // container. For other callables, only enter the body if an annotation it actually checks
    // for is present.
    val isRelevant =
      annotations.isProvides ||
        annotations.isBinds ||
        annotations.isMultibinds ||
        annotations.isIntoSet ||
        annotations.isElementsIntoSet ||
        annotations.isIntoMap ||
        annotations.isBindsOptionalOf ||
        annotations.isGraphPrivate ||
        annotations.lazyClassKey != null ||
        // Overrides may inherit @Provides from a supertype declaration; checkImpl reports the
        // PROVIDER_OVERRIDES diagnostic on these even when this declaration isn't annotated.
        declaration.isOverride(session)
    if (declaration !is FirConstructor && !isRelevant) return
    session.trace(name = { "BindingContainerCallableChecker(${declaration.symbol.callableId})" }) {
      checkImpl(declaration, source, annotations)
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun checkImpl(
    declaration: FirCallableDeclaration,
    source: KtSourceElement,
    annotations: MetroAnnotations<MetroFirAnnotation>,
  ) {
    val session = context.session
    val classIds = session.classIds

    val containingClassSymbol by memoize { declaration.getContainingClassSymbol() }
    if (declaration is FirConstructor) {
      val isInBindingContainer = containingClassSymbol?.isBindingContainer(session) ?: false
      if (!isInBindingContainer) return
      session.trace({ "Validate ctor params" }) {
        for (param in declaration.valueParameters) {
          val providesAnno =
            listOfNotNull(
                param,
                param.correspondingProperty,
                param.correspondingProperty?.getter,
                param.correspondingProperty?.backingField,
              )
              .firstNotNullOfOrNull {
                it.annotationsIn(session, classIds.providesAnnotations).singleOrNull()
              }
          if (providesAnno != null) {
            reporter.reportOn(
              providesAnno.source,
              metroDiagnostics.BINDING_CONTAINER_ERROR,
              "@${providesAnno.toAnnotationClass(session)?.name} cannot be applied to constructor parameters. Use a member property or function in the class instead.",
            )
          }
        }
      }
      return
    }

    fun validateBindingDeclaration() {
      // Check if this is overriding a provider parent here and error if so. Otherwise people could
      // sneak these by!
      // If we ever wanted to allow providers in the future, this is the check to remove
      if (declaration.isOverride(session)) {
        val overridesAProvider =
          declaration.symbol.directOverriddenSymbolsSafe().any {
            it.isAnnotatedWithAny(session, classIds.providesAnnotations)
          }
        if (overridesAProvider) {
          reporter.reportOn(source, metroDiagnostics.PROVIDER_OVERRIDES)
        }
      }

      // Dagger's @LazyClassKey isn't supported
      annotations.lazyClassKey?.let {
        reporter.reportOn(it.fir.source ?: source, metroDiagnostics.DAGGER_LAZY_CLASS_KEY_ERROR)
        return
      }

      declaration.symbol.validateBindingSource(annotations)

      // @GraphPrivate can only be applied to @Provides, @Binds, or @Multibinds declarations
      if (annotations.isGraphPrivate) {
        val hasValidBindingAnnotation =
          annotations.isProvides ||
            annotations.isBinds ||
            annotations.isMultibinds ||
            annotations.isBindsOptionalOf // Not noted in the message as it's just for interop
        reportInvalidGraphPrivate(source, hasValidBindingAnnotation)
      }

      if (
        session.metroFirBuiltIns.options.enableDaggerRuntimeInterop && annotations.isBindsOptionalOf
      ) {
        val contextKey = FirContextualTypeKey.from(session, declaration.symbol)
        if (!contextKey.isCanonical) {
          reporter.reportOn(
            declaration.returnTypeRef.source ?: source,
            metroDiagnostics.BINDS_OPTIONAL_OF_ERROR,
            "@BindsOptionalOf declarations should return the target type (and not wrapped in Provider, Lazy, etc.)",
          )
        } else {
          // If it's wrapped in Optional, report a warning because it's probably not what they mean
          val returnType = declaration.returnTypeRef.coneTypeOrNull
          if (returnType?.classId == MetroIds.ClassIds.JavaOptional) {
            val argument = returnType.typeArguments.singleOrNull()?.type
            val target =
              argument?.classId?.shortClassName?.asString() ?: argument?.render(short = true)

            // A star projection can't stand alone as a suggested return type.
            val example = target?.let { " (i.e. `$it`)" }.orEmpty()
            val optional = "Optional<${target ?: "*"}>"
            reporter.reportOn(
              declaration.returnTypeRef.source ?: source,
              metroDiagnostics.BINDS_OPTIONAL_OF_WARNING,
              "@BindsOptionalOf declarations usually just return the target type directly$example but this suspiciously returns `$optional`, which would result callers to use `Optional<$optional>`. If this is really what you intend, you can suppress this warning.",
            )
          }
        }
        return
      }

      if (!annotations.isProvides && !annotations.isBinds && !annotations.isMultibinds) {
        return
      }

      // Suspend checks: @Binds and @Multibinds cannot be suspend (no body to suspend in)
      if (declaration is FirFunction && declaration.isSuspend(session)) {
        if (annotations.isProvides && !session.metroFirBuiltIns.options.enableSuspendProviders) {
          reporter.reportOn(
            source,
            metroDiagnostics.SUSPEND_PROVIDERS_NOT_ENABLED,
            SuspendDiagnosticMessages.SUSPEND_PROVIDERS_NOT_ENABLED,
          )
          return
        }
        if (annotations.isBinds) {
          reporter.reportOn(
            source,
            metroDiagnostics.BINDS_ERROR,
            "@Binds declarations cannot be suspend functions. They have no body to suspend in.",
          )
          return
        }
        if (annotations.isMultibinds) {
          reporter.reportOn(
            source,
            metroDiagnostics.MULTIBINDS_ERROR,
            "@Multibinds declarations cannot be suspend functions. They have no body to suspend in.",
          )
          return
        }
      }

      val reusable = MetroIds.ClassIds.daggerReusable
      val reusableAnnotation =
        declaration.getAnnotationByClassId(reusable, session)
          ?: (declaration as? FirProperty)?.getter?.getAnnotationByClassId(reusable, session)
      reusableAnnotation?.let {
        reporter.reportOn(it.source ?: source, metroDiagnostics.DAGGER_REUSABLE_ERROR)
        return
      }

      // After the reusable check because reusable is technically a scope and we don't want to
      // double-report
      val scope = annotations.scope
      val isBindsOrMultibinds = annotations.isBinds || annotations.isMultibinds
      if (isBindsOrMultibinds && scope != null) {
        val kind =
          if (annotations.isBinds) {
            "Binds"
          } else {
            "Multibinds"
          }
        reporter.reportOn(
          scope.fir.source ?: source,
          metroDiagnostics.BINDS_ERROR,
          "@$kind declarations may not have scopes.",
        )
      }

      val derivedBindingsEnabled = session.metroFirBuiltIns.options.enableDerivedBindings
      val typeParameters = declaration.symbol.typeParameterSymbols
      val isGenericBindingFunction =
        typeParameters.isNotEmpty() && declaration.supportsDerivedBinding(session, annotations)

      if (isGenericBindingFunction) {
        if (derivedBindingsEnabled) {
          validateDerivedBindingDeclaration(declaration, annotations, source)
        } else {
          reporter.reportOn(
            typeParameters.first().source ?: source,
            metroDiagnostics.DERIVED_BINDINGS_NOT_ENABLED,
            DerivedBindingDiagnosticMessages.DERIVED_BINDINGS_NOT_ENABLED,
          )
        }
      } else if (typeParameters.isNotEmpty()) {
        val type =
          if (annotations.isProvides) {
            "Provides"
          } else if (annotations.isMultibinds) {
            "Multibinds"
          } else {
            "Binds"
          }
        reporter.reportOn(
          source,
          metroDiagnostics.METRO_TYPE_PARAMETERS_ERROR,
          "`@$type` declarations may not have type parameters.",
        )
      }

      // The graph calls reified providers directly, so they follow stricter visibility rules.
      val isDerivedProvider =
        isGenericBindingFunction && derivedBindingsEnabled && annotations.isProvides
      val hasReifiedTypeParameter = typeParameters.any { it.isReified }
      val isReifiedProvider = isDerivedProvider && hasReifiedTypeParameter

      // Ensure declarations are within a class/companion object/interface
      if (declaration.symbol.containingClassLookupTag() == null) {
        reporter.reportOn(
          source,
          metroDiagnostics.PROVIDES_ERROR,
          "@Provides/@Binds declarations must be within an interface, class, or companion object. " +
            "If you're seeing this, `${declaration.nameOrSpecialName}` is likely defined as a " +
            "top-level method which isn't supported.",
        )
      }

      if (annotations.isProvides) {
        if (isReifiedProvider) {
          validateReifiedProviderVisibility(declaration, source)
        } else if (declaration.isInline(session)) {
          // Inline provides cannot be scoped nor is it useful for them to be private
          if (annotations.scope != null) {
            reporter.reportOn(
              source,
              metroDiagnostics.INLINE_PROVIDES_WARNING,
              "There is no benefit to scoped inline providers",
            )
          }
          val effectiveVisibility = declaration.effectiveVisibility
          when {
            effectiveVisibility == EffectiveVisibility.Internal -> {
              // FIR's effective visibility doesn't account for `@PublishedApi`.
              if (!declaration.symbol.isPublishedApi(session)) {
                reporter.reportOn(
                  source,
                  metroDiagnostics.INLINE_PROVIDES_WARNING,
                  "Inline provider is effectively internal and must annotated `@PublishedApi` to be useful",
                )
              }
            }
            effectiveVisibility.publicApi -> {
              // Ok
            }
            else -> {
              // Bad
              reporter.reportOn(
                source,
                metroDiagnostics.INLINE_PROVIDES_WARNING,
                "There is no benefit to private inline providers (effective visibility is ${effectiveVisibility.name})",
              )
            }
          }
        }

        containingClassSymbol?.let { containingClass ->
          if (!containingClass.isBindingContainer(session)) {
            if (
              containingClass.classKind?.isObject == true && !containingClass.isCompanion(session)
            ) {
              // @Provides declarations can't live in non-@BindingContainer objects, this is a
              // common case hit when migrating from Dagger/Anvil and you have a non-contributed
              // @Module, e.g. `@Module object MyModule { /* provides */ }`
              reporter.reportOn(
                source,
                metroDiagnostics.PROVIDES_ERROR,
                "@Provides declarations must be within an either a @BindingContainer-annotated class XOR interface, class, or companion object. " +
                  "`${declaration.nameOrSpecialName}` appears to be defined directly within a " +
                  "(non-companion) object that is not annotated @BindingContainer.",
              )
            }
          }
        }
      }

      // Check property is not var
      if (declaration is FirProperty && declaration.isVar) {
        reporter.reportOn(
          source,
          metroDiagnostics.PROVIDES_ERROR,
          "@Provides properties cannot be var",
        )
      }

      val returnTypeRef = declaration.propertyIfAccessor.returnTypeRef
      if (returnTypeRef.source?.kind is KtFakeSourceElementKind.ImplicitTypeRef) {
        reporter.reportOn(
          source,
          metroDiagnostics.PROVIDES_ERROR,
          "Implicit return types are not allowed for `@Provides` declarations. Specify the return type explicitly.",
        )
      }

      if (annotations.isProvides && declaration.rejectIntrinsicBinding(returnTypeRef, source)) {
        return
      }

      val isPrivate = declaration.visibility == Visibilities.Private
      val isUnsupportedPrivateProviderProperty =
        declaration is FirProperty &&
          annotations.isProvides &&
          isPrivate &&
          !session.metroFirBuiltIns.options.enablePrivateProviderProperties
      if (isUnsupportedPrivateProviderProperty) {
        reporter.reportOn(
          source,
          metroDiagnostics.PROVIDES_PROPERTIES_CANNOT_BE_PRIVATE,
          "`@Provides` properties cannot be private yet.",
        )
        return
      }

      val publicScopedProviderSeverity =
        session.metroFirBuiltIns.options.publicScopedProviderSeverity.resolve(session.isIde())
      val shouldReportForPublic =
        !isPrivate &&
          annotations.isScoped &&
          !annotations.isMultibinds &&
          declaration !is FirProperty &&
          publicScopedProviderSeverity.isEnabled

      // A scoped reified provider must stay callable from the graph.
      if (shouldReportForPublic && !isReifiedProvider) {
        val message = "Scoped @Provides declarations should be private."
        val diagnosticFactory =
          when (publicScopedProviderSeverity) {
            WARN -> metroDiagnostics.SCOPED_PROVIDES_SHOULD_BE_PRIVATE_WARNING
            ERROR -> metroDiagnostics.SCOPED_PROVIDES_SHOULD_BE_PRIVATE_ERROR
            else -> reportCompilerBug("Not possible")
          }
        reporter.reportOn(source, diagnosticFactory, message)
      }

      val bodyExpression =
        when (declaration) {
          is FirFunction if (with(session.compatContext) { declaration.isNamedFunction() }) ->
            declaration.body
          is FirProperty -> {
            declaration.getter?.body ?: declaration.initializer
          }
          else -> return
        }

      val isScopedProvider = annotations.isProvides && annotations.isScoped
      val checkInlining =
        isScopedProvider && session.metroFirBuiltIns.options.enableProviderInlining
      if (
        checkInlining && declaration.canInlineBody(bodyExpression, containingClassSymbol, session)
      ) {
        reporter.reportOn(
          annotations.scope?.fir?.source ?: source,
          metroDiagnostics.INLINABLE_PROVIDES_WARNING,
          "This provider's body is a simple inlineable constant. Consider removing the scope annotation to allow Metro to generate more efficient code.",
        )
      }

      if (
        !isPrivate &&
          bodyExpression != null &&
          !declaration.isExtension &&
          (annotations.isBinds || annotations.isMultibinds)
      ) {
        val kind = if (annotations.isBinds) "Binds" else "Multibinds"
        val factory =
          if (annotations.isBinds) metroDiagnostics.BINDS_ERROR
          else metroDiagnostics.MULTIBINDS_ERROR
        reporter.reportOn(
          returnTypeRef.source ?: source,
          factory,
          "Non-private @$kind declarations must be abstract and not have a function or getter body.",
        )
      }

      if (declaration.isParameterlessBinds(annotations)) {
        if (bodyExpression != null) {
          reporter.reportOn(
            source,
            metroDiagnostics.BINDS_ERROR,
            "Parameter-less @Binds declarations must be abstract and not have a function or getter body.",
          )
          return
        }

        if (annotations.scope != null) {
          return
        }

        if (annotations.isQualified || annotations.isIntoMultibinding) {
          val multibindingSource = declaration.multibindingAnnotationSource(session, annotations)
          val errorSource = if (multibindingSource != null) multibindingSource else source
          reporter.reportOn(
            errorSource,
            metroDiagnostics.BINDS_ERROR,
            "Parameter-less @Binds declarations may not be qualified or used as multibindings.",
          )
          return
        }

        val returnType = returnTypeRef.coneTypeOrNull ?: return
        if (returnType.typeArguments.isNotEmpty()) {
          reporter.reportOn(
            returnTypeRef.source ?: source,
            metroDiagnostics.BINDS_ERROR,
            "Parameter-less @Binds declarations may not return generic types.",
          )
          return
        }

        val returnClass = returnType.toClassSymbolCompat(session)
        if (returnClass == null) {
          reporter.reportOn(
            returnTypeRef.source ?: source,
            metroDiagnostics.BINDS_ERROR,
            "Parameter-less @Binds declarations must return a concrete constructor-injected class.",
          )
          return
        }

        if (returnClass.typeParameterSymbols.isNotEmpty()) {
          reporter.reportOn(
            returnTypeRef.source ?: source,
            metroDiagnostics.BINDS_ERROR,
            "Parameter-less @Binds declarations may not return generic classes.",
          )
          return
        }

        if (returnClass.usesContributionProviderPath(session)) {
          val fqName = returnClass.classId.diagnosticString
          val suggestion =
            if (returnClass.hasAnnotation(MetroIds.ClassIds.metroInjectedFunctionClass, session)) {
              "Inject the collection containing the function result instead."
            } else {
              "Bind the contributed type instead, or annotate '$fqName' with `@ExposeImplBinding`."
            }

          reporter.reportOn(
            returnTypeRef.source ?: source,
            metroDiagnostics.BINDS_ERROR,
            "Parameter-less @Binds target '$fqName' is hidden by `generateContributionProviders`. $suggestion",
          )
          return
        }

        val injectConstructor = returnClass.findInjectConstructors(session).singleOrNull()
        if (injectConstructor == null) {
          reporter.reportOn(
            returnTypeRef.source ?: source,
            metroDiagnostics.BINDS_ERROR,
            "Parameter-less @Binds target `${returnType.render(short = false)}` must be constructor-injected.",
          )
        }
        return
      }

      // TODO support first, non-receiver parameter
      if (declaration.receiverParameter != null) {
        if (bodyExpression == null) {
          if (annotations.isBinds) {
            // Treat this as a Binds provider
            // Validate the assignability
            val implType = declaration.receiverParameter?.typeRef?.coneType ?: return
            val boundType = declaration.returnTypeRef.coneType

            if (implType == boundType) {
              // Compare type keys. Different qualifiers are ok
              val returnTypeKey =
                when (declaration) {
                  is FirFunction if
                    (with(session.compatContext) { declaration.isNamedFunction() })
                   -> FirTypeKey.from(session, declaration)
                  is FirProperty -> FirTypeKey.from(session, declaration)
                  else -> return
                }
              val receiverTypeKey =
                FirTypeKey.from(session, declaration.receiverParameter!!, declaration)

              if (returnTypeKey == receiverTypeKey && !annotations.isIntoMultibinding) {
                reporter.reportOn(
                  source,
                  metroDiagnostics.PROVIDES_ERROR,
                  "Binds receiver type `${receiverTypeKey.render(short = false)}` is the same type and qualifier as the bound type `${returnTypeKey.render(short = false)}`.",
                )
              }
            } else if (!implType.isSubtypeOf(boundType, session)) {
              reporter.reportOn(
                source,
                metroDiagnostics.PROVIDES_ERROR,
                "Binds receiver type `${implType.renderReadableWithFqNames()}` is not a subtype of bound type `${boundType.renderReadableWithFqNames()}`.",
              )
            }
            return
          } else {
            // Fall through to the Provides-without-body error below
          }
        } else {
          val name =
            if (
              declaration is FirFunction &&
                with(session.compatContext) { declaration.isNamedFunction() }
            ) {
              "functions"
            } else {
              "properties"
            }
          // Check if the body expression is just returning "this"
          // NOTE we only do this check for `@Provides`. It's valid to annotate a
          // `@Binds` with a body if the caller wants to still mark it private
          val returnsThis = bodyExpression.returnsThis()
          if (returnsThis && annotations.isProvides) {
            reporter.reportOn(
              source,
              metroDiagnostics.PROVIDES_COULD_BE_BINDS,
              "`@Provides` extension $name just returning `this` should be annotated with `@Binds` instead for these. See https://zacsweers.github.io/metro/latest/bindings/#binds for more information.",
            )
            return
          } else if (!returnsThis && annotations.isBinds) {
            reporter.reportOn(
              source,
              metroDiagnostics.BINDS_ERROR,
              "`@Binds` declarations with bodies should just return `this`. See https://zacsweers.github.io/metro/latest/bindings/#binds for more information.",
            )
            return
          }
          // Other `@Provides` extensions are allowed. Their receiver is a dependency.
        }
      }

      val returnType = returnTypeRef.coneTypeOrNull ?: return

      // Report a warning if this is `@IntoSet` and also returns a `Set`, as it's probably not what
      // they mean!
      if (annotations.isIntoSet && (returnType.isSet || returnType.isList)) {
        val render = returnType.render(short = true)
        reporter.reportOn(
          returnTypeRef.source ?: declaration.source,
          metroDiagnostics.SUSPICIOUS_SET_INTO_SET,
          "Suspicious `@IntoSet` return type. This declaration returns a `$render`, which would create a `Set<$render>` multibinding. Did you mean to use `@ElementsIntoSet`? Or if this is intentional, suppress this warning with `@Suppress(\"${metroDiagnostics.SUSPICIOUS_SET_INTO_SET.name}\")`",
        )
      }

      if (annotations.isProvides) {
        if (bodyExpression == null) {
          reporter.reportOn(
            source,
            metroDiagnostics.PROVIDES_ERROR,
            "`@Provides` declarations must have bodies.",
          )
        }

        if (returnType.typeArguments.isEmpty()) {
          val returnClass = returnType.toClassSymbolCompat(session) ?: return
          val injectConstructor = returnClass.findInjectConstructors(session).firstOrNull()

          if (injectConstructor != null) {
            // If the type keys and scope are the same, this is redundant
            val classTypeKey =
              FirTypeKey.from(
                session,
                returnType,
                returnClass.resolvedCompilerAnnotationsWithClassIds,
              )
            val providerTypeKey = FirTypeKey.from(session, returnType, declaration.annotations)
            if (classTypeKey == providerTypeKey) {
              val providerScope = annotations.scope
              val classScope =
                returnClass.resolvedCompilerAnnotationsWithClassIds
                  .scopeAnnotations(session)
                  .singleOrNull()
              val isExplicitParameterlessBindsTarget =
                (containingClassSymbol as? FirClassSymbol<*>)?.hasParameterlessBindsTarget(
                  session,
                  providerTypeKey,
                ) == true
              // TODO maybe we should report matching keys but different scopes? Feels like it could
              //  be confusing at best
              if (providerScope == classScope && !isExplicitParameterlessBindsTarget) {
                reporter.reportOn(
                  source,
                  metroDiagnostics.REDUNDANT_PROVIDES,
                  "Provided type '${classTypeKey.render(short = false, includeQualifier = true)}' is already constructor-injected and does not need to be provided explicitly. Consider removing this `@Provides` declaration.",
                )
              } else if (classScope != null) {
                reporter.reportOn(
                  source,
                  metroDiagnostics.CONFLICTING_PROVIDES_SCOPE,
                  "Provided type '${classTypeKey.render(short = false, includeQualifier = true)}' is already constructor-injected but declares a different scope. This is likely a bug.",
                )
              }
            }
          }
        }

        val isNamedFunction =
          declaration is FirFunction &&
            with(session.compatContext) { declaration.isNamedFunction() }
        // Context parameters and value parameters are both dependencies.
        val dependencyParameters = buildList {
          addAll(declaration.contextParameters)
          if (isNamedFunction) {
            addAll(declaration.valueParameters)
          }
        }
        for (parameter in dependencyParameters) {
          val annotations = parameter.symbol.metroAnnotations()

          val assistedAnnotation = annotations.assisted
          if (assistedAnnotation != null) {
            reporter.reportOn(
              assistedAnnotation.fir.source ?: parameter.source ?: source,
              metroDiagnostics.PROVIDES_ERROR,
              "Assisted parameters are not supported for `@Provides` methods. Create a concrete assisted-injected factory class instead.",
            )
            return
          }

          // Check for lazy-wrapped assisted factories in provides function parameters
          if (
            validateInjectionSiteType(
              session,
              parameter.returnTypeRef,
              annotations.qualifier,
              parameter.source ?: source,
              isOptionalBinding = annotations.isOptionalBinding,
              hasDefault = parameter.symbol.hasDefaultValue,
            )
          ) {
            continue
          }
        }

        val receiver = declaration.receiverParameter
        if (receiver != null) {
          validateProvidesReceiver(declaration, receiver, source)
        }
      }
    }

    session.trace({ "Validate binding declaration" }) { validateBindingDeclaration() }
  }

  /** Validates a `@Provides` extension receiver like any other injection site. */
  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun validateProvidesReceiver(
    declaration: FirCallableDeclaration,
    receiver: FirReceiverParameter,
    source: KtSourceElement?,
  ) {
    val session = context.session
    val classIds = session.classIds
    // `@receiver:` annotations can live on the receiver or on the declaration.
    val receiverAnnotations =
      receiver.annotations +
        declaration.annotations.filter { it.useSiteTarget == AnnotationUseSiteTarget.RECEIVER }
    val receiverSource = receiver.source ?: source

    val assistedAnnotation = receiverAnnotations.firstOrNull {
      it.toAnnotationClassIdSafe(session) in classIds.assistedAnnotations
    }
    if (assistedAnnotation != null) {
      reporter.reportOn(
        assistedAnnotation.source ?: receiverSource,
        metroDiagnostics.PROVIDES_ERROR,
        "Assisted parameters are not supported for `@Provides` methods. Create a concrete assisted-injected factory class instead.",
      )
      return
    }

    val isOptionalBinding = receiverAnnotations.any {
      it.toAnnotationClassIdSafe(session) in classIds.optionalBindingAnnotations
    }
    val qualifier = FirTypeKey.from(session, receiver, declaration).qualifier
    validateInjectionSiteType(
      session,
      receiver.typeRef,
      qualifier,
      receiverSource,
      isOptionalBinding = isOptionalBinding,
      hasDefault = false,
    )
  }

  /**
   * Returns true if type parameters on this declaration can describe a derived binding. Only
   * `@Provides` and `@Binds` functions qualify. `@Multibinds` declarations and properties don't.
   */
  private fun FirCallableDeclaration.supportsDerivedBinding(
    session: FirSession,
    annotations: MetroAnnotations<MetroFirAnnotation>,
  ): Boolean {
    if (annotations.isMultibinds) {
      return false
    }

    if (this !is FirFunction) {
      return false
    }

    val function = this
    val isNamedFunction = with(session.compatContext) { function.isNamedFunction() }
    if (!isNamedFunction) {
      return false
    }

    return annotations.isProvides || annotations.isBinds
  }

  /**
   * Validates a `@Provides` or `@Binds` function with type parameters while derived bindings are
   * enabled. The graph infers type arguments by matching a requested key against the return type,
   * so the return type has to mention every type parameter and can't be a bare type parameter.
   * Generic multibinding contributions aren't supported.
   */
  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun validateDerivedBindingDeclaration(
    declaration: FirCallableDeclaration,
    annotations: MetroAnnotations<MetroFirAnnotation>,
    source: KtSourceElement,
  ) {
    val session = context.session
    val kind =
      if (annotations.isProvides) {
        "Provides"
      } else {
        "Binds"
      }

    val returnTypeRef = declaration.returnTypeRef
    val returnType = returnTypeRef.coneTypeOrNull

    if (returnType != null) {
      val returnTypeParameters = mutableSetOf<FirTypeParameterSymbol>()
      returnType.collectTypeParameterSymbols(session, returnTypeParameters)

      for (typeParameter in declaration.symbol.typeParameterSymbols) {
        if (typeParameter in returnTypeParameters) {
          continue
        }

        reporter.reportOn(
          typeParameter.source ?: source,
          metroDiagnostics.METRO_TYPE_PARAMETERS_ERROR,
          "Type parameter `${typeParameter.name}` doesn't appear in the return type of " +
            "`${declaration.nameOrSpecialName}`. Metro infers type arguments from the return " +
            "type, so every type parameter must appear in it.",
        )
      }

      val isBareTypeParameter =
        returnType is ConeTypeParameterType || returnType is ConeDefinitelyNotNullType
      if (isBareTypeParameter) {
        reporter.reportOn(
          returnTypeRef.source ?: source,
          metroDiagnostics.METRO_TYPE_PARAMETERS_ERROR,
          "`@$kind` functions can't return a bare type parameter like " +
            "`${returnType.render(short = true)}`. It would match every key.",
        )
      }
    }

    val isSetContribution = annotations.isIntoSet || annotations.isElementsIntoSet
    val isMultibindingContribution = isSetContribution || annotations.isIntoMap
    if (isMultibindingContribution) {
      val multibindingSource = declaration.multibindingAnnotationSource(session, annotations)
      reporter.reportOn(
        multibindingSource ?: source,
        metroDiagnostics.METRO_TYPE_PARAMETERS_ERROR,
        "`@$kind` functions with type parameters can't contribute to multibindings.",
      )
    }
  }

  /**
   * Validates the visibility of a `@Provides` function with a `reified` type parameter. The graph
   * can't use the factory class for these and has to call the function itself.
   */
  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun validateReifiedProviderVisibility(
    declaration: FirCallableDeclaration,
    source: KtSourceElement,
  ) {
    val effectiveVisibility = declaration.effectiveVisibility
    if (effectiveVisibility.publicApi) {
      return
    }

    val isEffectivelyInternal = effectiveVisibility == EffectiveVisibility.Internal
    // FIR's effective visibility doesn't account for `@PublishedApi`. Kotlin also needs it on each
    // internal containing class before a public inline function can call the provider.
    val isPublishedApi = declaration.symbol.isPublishedApi(context.session)
    if (isEffectivelyInternal && isPublishedApi) {
      return
    }

    val reason =
      if (isEffectivelyInternal) {
        "This provider is effectively internal. Every internal declaration from the provider up " +
          "through its containing classes needs `@PublishedApi`."
      } else {
        "Its effective visibility is ${effectiveVisibility.name}."
      }

    reporter.reportOn(
      source,
      metroDiagnostics.REIFIED_PROVIDES_ERROR,
      "The graph must be able to call a reified provider, so it must be public or " +
        "`@PublishedApi internal`. $reason",
    )
  }

  private fun FirCallableDeclaration.multibindingAnnotationSource(
    session: FirSession,
    annotations: MetroAnnotations<MetroFirAnnotation>,
  ): KtSourceElement? {
    if (!annotations.isIntoMultibinding) return null

    val classIds = session.classIds
    val intoSetSource = annotationsIn(session, classIds.intoSetAnnotations).firstOrNull()?.source
    if (intoSetSource != null) return intoSetSource

    val elementsIntoSetSource =
      annotationsIn(session, classIds.elementsIntoSetAnnotations).firstOrNull()?.source
    if (elementsIntoSetSource != null) return elementsIntoSetSource

    val intoMapSource = annotationsIn(session, classIds.intoMapAnnotations).firstOrNull()?.source
    if (intoMapSource != null) return intoMapSource

    return annotations.mapKey?.fir?.source
  }

  private fun FirCallableDeclaration.isParameterlessBinds(
    annotations: MetroAnnotations<MetroFirAnnotation>,
  ): Boolean {
    if (!annotations.isBinds) return false
    if (receiverParameter != null) return false
    if (symbol.contextParameterSymbols.isNotEmpty()) return false
    if (this !is FirFunction) return true
    return valueParameters.isEmpty()
  }

  @OptIn(DirectDeclarationsAccess::class, SymbolInternals::class)
  private fun FirClassSymbol<*>.hasParameterlessBindsTarget(
    session: FirSession,
    targetKey: FirTypeKey,
  ): Boolean {
    return declarationSymbols.filterIsInstance<FirCallableSymbol<*>>().any { symbol ->
      val declaration = symbol.fir
      val annotations = symbol.metroAnnotations(session)
      if (!declaration.isParameterlessBinds(annotations)) return@any false

      val returnType = declaration.returnTypeRef.coneTypeOrNull ?: return@any false
      val bindTargetKey = FirTypeKey.from(session, returnType, declaration.annotations)
      bindTargetKey == targetKey
    }
  }

  private fun FirExpression.returnsThis(): Boolean {
    if (this is FirBlock) {
      if (statements.size == 1) {
        val singleStatement = statements[0]
        if (singleStatement is FirReturnExpression) {
          if (singleStatement.result is FirThisReceiverExpression) {
            return true
          }
        }
      }
    }
    return false
  }

  private fun FirCallableDeclaration.canInlineBody(
    body: FirExpression?,
    owner: FirClassLikeSymbol<*>?,
    session: FirSession,
  ): Boolean {
    if (this is FirProperty && getter?.body == null) {
      // IR can inline the initializer only for constants and direct field reads.
      val readsFieldDirectly =
        backingField?.hasAnnotation(MetroIds.ClassIds.JvmField, session) == true
      if (!readsFieldDirectly && !isConst(session)) {
        return false
      }
    }

    val needsReceiver = owner?.classKind?.isObject != true || receiverParameter != null
    val hasValueParameters = this is FirFunction && valueParameters.isNotEmpty()
    val hasArguments = hasValueParameters || contextParameters.isNotEmpty()
    val value =
      inlineUnscopedProviderValue(
        hasParameters = needsReceiver || hasArguments,
        hasTypeParameters = symbol.typeParameterSymbols.isNotEmpty(),
      ) {
        body?.providerValue(session)
      }

    return value != null
  }

  private fun FirExpression.providerValue(session: FirSession): ProviderValue<FirExpression>? {
    fun reference(symbol: FirClassSymbol<*>?): ProviderValue<FirExpression> =
      ProviderValue.Reference(
        this,
        symbol?.effectiveVisibility(session) == EffectiveVisibility.Public,
      )

    fun resultClass() = resolvedType.toClassSymbolCompat(session)

    return when (this) {
      is FirLiteralExpression -> ProviderValue.Constant(this)
      is FirGetClassCall -> reference(coneTypeIfResolved()?.toClassSymbolCompat(session))
      is FirClassReferenceExpression ->
        reference(classTypeRef.coneTypeOrNull?.toClassSymbolCompat(session))

      // Use the complete return expression because older Kotlin lacks accessedObjectSymbol.
      is FirResolvedQualifier -> {
        val result = resultClass()
        if (result?.classKind?.isObject == true) {
          reference(result)
        } else {
          null
        }
      }

      is FirPropertyAccessExpression -> {
        val symbol = calleeReference.toResolvedCallableSymbol()
        when {
          symbol is FirEnumEntrySymbol -> reference(resultClass())
          symbol.isConstPropertyAccess(session) -> ProviderValue.Constant(this)
          else -> null
        }
      }

      is FirFunctionCall -> {
        if (toResolvedCallableSymbol().isConstPropertyAccess(session)) {
          ProviderValue.Constant(this)
        } else {
          null
        }
      }

      is FirBlock -> {
        val statement = statements.singleOrNull() as? FirReturnExpression ?: return null
        statement.result.providerValue(session)
      }

      else -> null
    }
  }

  /**
   * Returns true if other modules' inline code can call this declaration. Each internal declaration
   * in the chain from this callable through its containing classes needs `@PublishedApi`. A
   * `@PublishedApi` member of an internal class without it still isn't published.
   */
  private fun FirCallableSymbol<*>.isPublishedApi(session: FirSession): Boolean {
    if (isInternalWithoutPublishedApi(visibility(session), session)) {
      return false
    }
    var current: FirClassLikeSymbol<*>? = getContainingClassSymbol()
    while (current != null) {
      if (current.isInternalWithoutPublishedApi(current.visibility(session), session)) {
        return false
      }
      current = current.getContainingClassSymbol()
    }
    return true
  }

  private fun FirBasedSymbol<*>.isInternalWithoutPublishedApi(
    visibility: Visibility,
    session: FirSession,
  ): Boolean {
    val isInternal = visibility == Visibilities.Internal
    val hasPublishedApi = hasAnnotation(StandardClassIds.Annotations.PublishedApi, session)
    return isInternal && !hasPublishedApi
  }

  @OptIn(SymbolInternals::class)
  private fun FirCallableSymbol<*>?.isConstPropertyAccess(session: FirSession): Boolean {
    return when (this) {
      is FirPropertySymbol -> fir.isConst(session)
      is FirPropertyAccessorSymbol -> propertySymbol.fir.isConst(session)
      else -> false
    }
  }
}

/**
 * Reports [metroDiagnostics.PRIVATE_BINDING_ERROR] if `@GraphPrivate` is used without a valid
 * binding annotation (`@Provides`, `@Binds`, or `@Multibinds`).
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
internal fun reportInvalidGraphPrivate(
  source: KtSourceElement?,
  hasValidBindingAnnotation: Boolean,
) {
  if (!hasValidBindingAnnotation) {
    reporter.reportOn(
      source,
      metroDiagnostics.PRIVATE_BINDING_ERROR,
      "@GraphPrivate can only be applied to @Provides, @Binds, or @Multibinds declarations.",
    )
  }
}
