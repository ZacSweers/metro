// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.checkers

import dev.zacsweers.metro.compiler.ClassIds
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.fir.FirTypeKey
import dev.zacsweers.metro.compiler.fir.Keys
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.checkers.AssistedInjectChecker.FirAssistedParameterKey.Companion.toAssistedParameterKey
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.findAssistedInjectConstructors
import dev.zacsweers.metro.compiler.fir.hasMetroDefault
import dev.zacsweers.metro.compiler.fir.hasOrigin
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.metroDiagnostics
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.qualifierAnnotation
import dev.zacsweers.metro.compiler.fir.reportOn
import dev.zacsweers.metro.compiler.fir.singleAbstractFunction
import dev.zacsweers.metro.compiler.fir.validateApiDeclaration
import dev.zacsweers.metro.compiler.mapToSetWithDupes
import dev.zacsweers.metro.compiler.memoize
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirClassChecker
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.constructors
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassIdSafe
import org.jetbrains.kotlin.fir.declarations.utils.classId
import org.jetbrains.kotlin.fir.resolve.firClassLike
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.resolve.substitution.substitutorByMap
import org.jetbrains.kotlin.fir.symbols.impl.FirTypeParameterSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirValueParameterSymbol
import org.jetbrains.kotlin.fir.types.ConeClassLikeType
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.ConeKotlinTypeProjection

internal object AssistedInjectChecker : FirClassChecker(MppCheckerKind.Common) {

  context(context: CheckerContext, reporter: DiagnosticReporter)
  override fun check(declaration: FirClass) {
    val source = declaration.source ?: return
    val session = context.session
    // Relevance: @AssistedFactory class, OR a class with class-level @AssistedInject (sugars to
    // primary-ctor injection), OR a class with any @AssistedInject ctor. Note we do NOT gate on
    // `isConstructorInjected` — that helper only covers @Inject/@Contributes*, not
    // @AssistedFactory.
    val classAnnotations = declaration.symbol.metroAnnotations()
    if (
      !classAnnotations.isAssistedFactory &&
        !classAnnotations.isAssistedInject &&
        declaration.constructors(session).none { it.metroAnnotations().isAssistedInject }
    ) {
      return
    }
    session.trace(name = { "AssistedInjectChecker(${declaration.classId})" }) {
      checkImpl(declaration, source)
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun checkImpl(declaration: FirClass, source: KtSourceElement) {
    val session = context.session
    val classIds = session.classIds

    // Check if this is an assisted factory
    val isAssistedFactory = declaration.symbol.metroAnnotations().isAssistedFactory

    if (isAssistedFactory) {
      checkAssistedFactory(declaration, source, session, classIds)
      return
    }

    val assistedInjectConstructors =
      declaration.symbol.findAssistedInjectConstructors(session, checkClass = true)
    val target = assistedInjectConstructors.firstOrNull() ?: return
    val qualifier = declaration.symbol.qualifierAnnotation(session)
    if (qualifier != null) {
      reporter.reportOn(
        source,
        metroDiagnostics.ASSISTED_INJECTION_ERROR,
        "@AssistedInject-annotated classes cannot be annotated with qualifier annotations.",
      )
    }

    if (!session.metroFirBuiltIns.options.generateAssistedFactories) {
      return
    }

    val constructor = target.constructor ?: return
    for (param in constructor.valueParameterSymbols) {
      if (!param.hasMetroDefault(session) || !param.metroAnnotations().isAssisted) {
        continue
      }

      val injected = param.injectedDefaultReference() ?: continue

      // A hand-written Factory supplies its own arguments and defaults.
      val factoryId = declaration.classId.createNestedClassId(MetroIds.Names.FactoryClass)
      val factory = session.symbolProvider.getClassLikeSymbolByClassId(factoryId) ?: return
      if (!factory.hasOrigin(session, Keys.Default)) {
        return
      }

      reporter.reportOn(
        param.source ?: source,
        metroDiagnostics.ASSISTED_INJECTION_ERROR,
        "An `@Assisted` default cannot read injected parameter `${injected.name}`. Compute the value in the class body.",
      )
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter)
  private fun checkAssistedFactory(
    declaration: FirClass,
    source: KtSourceElement,
    session: FirSession,
    classIds: ClassIds,
  ) {
    declaration.validateApiDeclaration("@AssistedFactory declarations", checkConstructor = true) {
      return
    }

    // Get single abstract function
    val function =
      declaration.singleAbstractFunction(
        session,
        reporter,
        "@AssistedFactory declarations",
        allowProtected = true,
      ) {
        return
      }

    // TODO dagger doesn't allow type params on these, but seems like we could?
    if (function.typeParameterSymbols.isNotEmpty()) {
      reporter.reportOn(
        function.source ?: source,
        metroDiagnostics.ASSISTED_INJECTION_ERROR,
        "`@AssistedFactory` functions cannot have type parameters.",
      )
    }

    // Ensure target type has an assisted inject constructor
    val targetType = function.resolvedReturnTypeRef.firClassLike(session) as? FirClass? ?: return
    val injectConstructor =
      targetType.symbol.findAssistedInjectConstructors(session, checkClass = true).firstOrNull()
    if (injectConstructor == null) {
      reporter.reportOn(
        function.resolvedReturnTypeRef.source ?: function.source ?: source,
        metroDiagnostics.ASSISTED_INJECTION_ERROR,
        "Invalid return type: ${targetType.symbol.classId.asSingleFqName()}. `@AssistedFactory` target classes must have a single `@AssistedInject`-annotated constructor or be annotated `@AssistedInject` with only a primary constructor.",
      )
      return
    }

    // check for scopes? Scopes not allowed, dagger ignores them
    // TODO error + test

    val functionParams = function.valueParameterSymbols
    val constructorAssistedParams =
      injectConstructor.constructor?.valueParameterSymbols.orEmpty().filter {
        it.isAnnotatedWithAny(session, classIds.assistedAnnotations)
      }

    // Resolve constructor parameters in the factory's return type. Its arguments can nest or
    // reorder factory type parameters.
    val returnType = function.resolvedReturnTypeRef.coneType
    val targetSubstitutionMap = mutableMapOf<FirTypeParameterSymbol, ConeKotlinType>()

    if (returnType is ConeClassLikeType && returnType.typeArguments.isNotEmpty()) {
      targetType.typeParameters.zip(returnType.typeArguments).forEach { (param, arg) ->
        if (arg is ConeKotlinTypeProjection) {
          targetSubstitutionMap[param.symbol] = arg.type
        }
      }
    }

    // The resolved function already uses the factory's type parameters, including inherited
    // substitutions. Keep those types when matching the constructor's assisted parameters.
    val functionDeclaredInFactory = function.callableId.classId == declaration.symbol.classId
    val factoryParams = functionParams.map { param ->
      AssistedParameter(
        param,
        param.toAssistedParameterKey(
          session,
          FirTypeKey.from(session, param),
        ),
      )
    }

    val (factoryKeys, dupeFactoryKeys) = factoryParams.mapToSetWithDupes { it.key }

    if (dupeFactoryKeys.isNotEmpty()) {
      if (functionDeclaredInFactory) {
        for (factoryParam in factoryParams) {
          if (factoryParam.key !in dupeFactoryKeys) continue
          reporter.reportOn(
            factoryParam.symbol.source,
            metroDiagnostics.ASSISTED_INJECTION_ERROR,
            "Assisted factory parameters must be unique. Found duplicate: ${factoryParam.key}",
          )
        }
      } else {
        val message =
          "Assisted factory parameters must be unique, but inherited factory function " +
            "'${function.name.asString()}' has duplicates: ${dupeFactoryKeys.joinToString(", ")}"
        reporter.reportOn(
          source,
          metroDiagnostics.ASSISTED_INJECTION_ERROR,
          message,
        )
      }
    }

    val constructorSubstitutor = substitutorByMap(targetSubstitutionMap, session)
    val constructorParams = constructorAssistedParams.map { param ->
      AssistedParameter(
        param,
        param.toAssistedParameterKey(
          session,
          FirTypeKey.from(session, param, constructorSubstitutor),
        ),
      )
    }
    val (constructorKeys, dupeConstructorKeys) = constructorParams.mapToSetWithDupes { it.key }

    if (dupeConstructorKeys.isNotEmpty()) {
      reporter.reportOn(
        targetType.source,
        metroDiagnostics.ASSISTED_INJECTION_ERROR,
        "Assisted constructor parameters must be unique. Found duplicates: $dupeConstructorKeys",
      )
    }

    // for (parameters in listOf(factoryKeys, constructorKeys)) {
    //   // no qualifiers on assisted params
    //   // TODO error + test. Or just just ignore them?
    // }

    // check non-matching keys
    if (factoryKeys != constructorKeys) {
      val missingFromFactory = constructorKeys - factoryKeys
      val missingFromConstructor = factoryKeys - constructorKeys
      val hasTwoSidedMismatch =
        missingFromFactory.isNotEmpty() && missingFromConstructor.isNotEmpty()
      val missingFromFactoryParams = constructorParams.filter { it.key in missingFromFactory }
      val missingFromConstructorParams = factoryParams.filter { it.key in missingFromConstructor }

      if (hasTwoSidedMismatch) {
        val reportSource =
          if (functionDeclaredInFactory) {
            function.source ?: source
          } else {
            source
          }
        reporter.reportOn(
          reportSource,
          metroDiagnostics.ASSISTED_INJECTION_ERROR,
          parameterMismatchMessage(missingFromFactoryParams, missingFromConstructorParams),
        )
      } else if (missingFromConstructor.isNotEmpty()) {
        if (functionDeclaredInFactory) {
          for (factoryParam in missingFromConstructorParams) {
            val message =
              "Assisted factory parameter '${factoryParam.renderForDiagnostic()}' has no " +
                "matching @Assisted constructor parameter."
            reporter.reportOn(
              factoryParam.symbol.source,
              metroDiagnostics.ASSISTED_INJECTION_ERROR,
              message,
            )
          }
        } else {
          val mismatchedParams = missingFromConstructorParams.joinToString {
            it.renderForDiagnostic()
          }
          val message =
            "Inherited assisted factory function '${function.name.asString()}' has parameters " +
              "with no matching @Assisted constructor parameters: $mismatchedParams"
          reporter.reportOn(
            source,
            metroDiagnostics.ASSISTED_INJECTION_ERROR,
            message,
          )
        }
      } else if (missingFromFactory.isNotEmpty()) {
        val missingParams = missingFromFactoryParams.joinToString { it.renderForDiagnostic() }
        val message =
          "Assisted factory function '${function.name.asString()}' is missing parameters for " +
            "@Assisted constructor parameters: $missingParams"
        val reportSource = if (functionDeclaredInFactory) function.source else source
        reporter.reportOn(
          reportSource,
          metroDiagnostics.ASSISTED_INJECTION_ERROR,
          message,
        )
      }
    }
  }

  private fun parameterMismatchMessage(
    missingFromFactory: List<AssistedParameter>,
    missingFromConstructor: List<AssistedParameter>,
  ): String {
    return buildString {
      appendLine(
        "Parameter mismatch. Assisted factory and assisted inject constructor parameters must " +
          "match (name and type) but found differences:",
      )
      appendLine("  Missing from factory:")
      for (param in missingFromFactory) {
        appendLine("    - ${param.renderForDiagnostic()}")
      }
      appendLine("  Missing from constructor:")
      for (param in missingFromConstructor) {
        appendLine("    - ${param.renderForDiagnostic()}")
      }

      val factoryIdentifiers =
        missingFromFactory.mapTo(mutableSetOf()) { it.key.assistedIdentifier }
      val constructorIdentifiers =
        missingFromConstructor.mapTo(mutableSetOf()) { it.key.assistedIdentifier }
      val overlappingIdentifiers = factoryIdentifiers intersect constructorIdentifiers
      if (overlappingIdentifiers.isNotEmpty()) {
        appendLine()
        val renderedIdentifiers = overlappingIdentifiers.joinToString { "`$it`" }
        val parameterLabel = if (overlappingIdentifiers.size == 1) "parameter" else "parameters"
        val verb = if (overlappingIdentifiers.size == 1) "appears" else "appear"
        append("  help: $renderedIdentifiers $parameterLabel $verb in both but has different types")
      }
    }
  }

  private data class AssistedParameter(
    val symbol: FirValueParameterSymbol,
    val key: FirAssistedParameterKey,
  ) {
    fun renderForDiagnostic(): String {
      val paramName = symbol.name.asString()
      return buildString {
        append(paramName)
        append(": ")
        append(key.typeKey.render(short = true))
        if (key.assistedIdentifier != paramName) {
          append(" (")
          append(key.assistedIdentifier)
          append(")")
        }
      }
    }
  }

  // @Assisted parameters are equal, if the type and the identifier match. This subclass makes
  // diffing the parameters easier.
  data class FirAssistedParameterKey(val typeKey: FirTypeKey, val assistedIdentifier: String) {
    private val cachedToString by memoize {
      buildString {
        append(typeKey)
        if (assistedIdentifier.isNotEmpty()) {
          append(" (")
          append(assistedIdentifier)
          append(")")
        }
      }
    }

    override fun toString() = cachedToString

    companion object {
      fun FirValueParameterSymbol.toAssistedParameterKey(
        session: FirSession,
        typeKey: FirTypeKey,
      ): FirAssistedParameterKey {
        val paramName = name.asString()
        val classIds = session.classIds

        val assistedAnnotation =
          resolvedCompilerAnnotationsWithClassIds
            .annotationsIn(session, classIds.assistedAnnotations)
            .singleOrNull()

        // Custom/interop annotations (e.g. Dagger's @Assisted) always use param names.
        // For Metro's native @Assisted or no annotation (factory method params), the flag controls
        // whether param names are used as identifiers.
        val isNativeMetroAssisted =
          assistedAnnotation != null &&
            assistedAnnotation.toAnnotationClassIdSafe(session) == classIds.metroAssisted

        val explicitIdentifier =
          if (isNativeMetroAssisted) {
            paramName
          } else {
            assistedAnnotation
              ?.let {
                with(session.compatContext) {
                  it.getStringArgumentCompat(StandardNames.DEFAULT_VALUE_PARAMETER, session)
                }
              }
              ?.takeUnless { it.isBlank() } ?: paramName
          }

        return FirAssistedParameterKey(typeKey, explicitIdentifier)
      }
    }
  }
}
