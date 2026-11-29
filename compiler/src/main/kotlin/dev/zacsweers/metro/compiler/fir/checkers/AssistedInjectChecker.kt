// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.checkers

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.fir.FirInjectConstructor
import dev.zacsweers.metro.compiler.fir.FirTypeKey
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.ASSISTED_INJECTION_ERROR
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.checkers.AssistedInjectChecker.FirAssistedParameterKey.Companion.toAssistedParameterKey
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.findAssistedInjectConstructors
import dev.zacsweers.metro.compiler.fir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.fir.qualifierAnnotation
import dev.zacsweers.metro.compiler.fir.singleAbstractFunction
import dev.zacsweers.metro.compiler.fir.validateApiDeclaration
import dev.zacsweers.metro.compiler.mapToSetWithDupes
import dev.zacsweers.metro.compiler.memoize
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.diagnostics.reportOn
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirClassChecker
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.constructors
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassIdSafe
import org.jetbrains.kotlin.fir.declarations.utils.classId
import org.jetbrains.kotlin.fir.resolve.firClassLike
import org.jetbrains.kotlin.fir.resolve.substitution.substitutorByMap
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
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
      context(session.compatContext) { checkImpl(declaration, source) }
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter, compatContext: CompatContext)
  private fun checkImpl(declaration: FirClass, source: KtSourceElement) {
    val session = context.session

    // Check if this is an assisted factory
    val isAssistedFactory = declaration.symbol.metroAnnotations().isAssistedFactory

    if (isAssistedFactory) {
      checkAssistedFactory(declaration, source, session)
      return
    }

    val assistedInjectConstructors =
      declaration.symbol.findAssistedInjectConstructors(session, checkClass = true)
    if (assistedInjectConstructors.isNotEmpty()) {
      val qualifier = declaration.symbol.qualifierAnnotation(session)
      if (qualifier != null) {
        reporter.reportOn(
          source,
          ASSISTED_INJECTION_ERROR,
          "@AssistedInject-annotated classes cannot be annotated with qualifier annotations.",
        )
      }
    }
  }

  context(context: CheckerContext, reporter: DiagnosticReporter, compatContext: CompatContext)
  private fun checkAssistedFactory(
    declaration: FirClass,
    source: KtSourceElement,
    session: FirSession,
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
        ASSISTED_INJECTION_ERROR,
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
        ASSISTED_INJECTION_ERROR,
        "Invalid return type: ${targetType.symbol.classId.asSingleFqName()}. `@AssistedFactory` target classes must have a single `@AssistedInject`-annotated constructor or be annotated `@AssistedInject` with only a primary constructor.",
      )
      return
    }

    // check for scopes? Scopes not allowed, dagger ignores them
    // TODO error + test

    val functionDeclaredInFactory = function.callableId.classId == declaration.symbol.classId
    checkAssistedParametersMatch(
      session = session,
      targetClass = targetType.symbol,
      injectConstructor = injectConstructor,
      returnType = function.resolvedReturnTypeRef.coneType,
      parameters = function.valueParameterSymbols,
      memberName = function.name.asString(),
      memberSource = function.source,
      containerSource = source,
      isDeclaredInContainer = functionDeclaredInFactory,
      wording = AssistedParameterMatchWording.Factory,
    )
  }

  /**
   * Checks that [parameters] match the `@Assisted` parameters of [injectConstructor] by assisted
   * key.
   *
   * `@AssistedFactory` functions and graph members that return an `@AssistedInject` class both use
   * this. [returnType] is the member's resolved return type. Its type arguments substitute the
   * target's type parameters before keys are compared. When [isDeclaredInContainer] is false, the
   * member is inherited and errors go on [containerSource]. [wording] supplies the messages.
   */
  context(context: CheckerContext, reporter: DiagnosticReporter, compatContext: CompatContext)
  internal fun checkAssistedParametersMatch(
    session: FirSession,
    targetClass: FirClassSymbol<*>,
    injectConstructor: FirInjectConstructor,
    returnType: ConeKotlinType,
    parameters: List<FirValueParameterSymbol>,
    memberName: String,
    memberSource: KtSourceElement?,
    containerSource: KtSourceElement,
    isDeclaredInContainer: Boolean,
    wording: AssistedParameterMatchWording,
  ) {
    val classIds = session.classIds
    val constructorAssistedParams =
      injectConstructor.constructor?.valueParameterSymbols.orEmpty().filter {
        it.isAnnotatedWithAny(session, classIds.assistedAnnotations)
      }

    // Resolve constructor parameters in the member's return type. Its arguments can nest or
    // reorder the container's type parameters.
    val targetSubstitutionMap = mutableMapOf<FirTypeParameterSymbol, ConeKotlinType>()

    if (returnType is ConeClassLikeType && returnType.typeArguments.isNotEmpty()) {
      targetClass.typeParameterSymbols.zip(returnType.typeArguments).forEach { (param, arg) ->
        if (arg is ConeKotlinTypeProjection) {
          targetSubstitutionMap[param] = arg.type
        }
      }
    }

    // The resolved member already uses its container's type parameters, including inherited
    // substitutions. Keep those types when matching the constructor's assisted parameters.
    val memberParams = parameters.map { param ->
      AssistedParameter(
        param,
        param.toAssistedParameterKey(
          session,
          FirTypeKey.from(session, param),
        ),
      )
    }

    val (memberKeys, dupeMemberKeys) = memberParams.mapToSetWithDupes { it.key }

    if (dupeMemberKeys.isNotEmpty()) {
      if (isDeclaredInContainer) {
        for (memberParam in memberParams) {
          if (memberParam.key !in dupeMemberKeys) {
            continue
          }

          reporter.reportOn(
            memberParam.symbol.source,
            ASSISTED_INJECTION_ERROR,
            wording.duplicateParameter(memberParam.key),
          )
        }
      } else {
        reporter.reportOn(
          containerSource,
          ASSISTED_INJECTION_ERROR,
          wording.inheritedDuplicateParameters(memberName, dupeMemberKeys),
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
        targetClass.source,
        ASSISTED_INJECTION_ERROR,
        "Assisted constructor parameters must be unique. Found duplicates: $dupeConstructorKeys",
      )
    }

    // for (parameters in listOf(factoryKeys, constructorKeys)) {
    //   // no qualifiers on assisted params
    //   // TODO error + test. Or just just ignore them?
    // }

    // check non-matching keys
    if (memberKeys != constructorKeys) {
      val missingFromMember = constructorKeys - memberKeys
      val missingFromConstructor = memberKeys - constructorKeys
      val hasTwoSidedMismatch =
        missingFromMember.isNotEmpty() && missingFromConstructor.isNotEmpty()
      val missingFromMemberParams = constructorParams.filter { it.key in missingFromMember }
      val missingFromConstructorParams = memberParams.filter { it.key in missingFromConstructor }

      if (hasTwoSidedMismatch) {
        val reportSource =
          if (isDeclaredInContainer) {
            memberSource ?: containerSource
          } else {
            containerSource
          }
        reporter.reportOn(
          reportSource,
          ASSISTED_INJECTION_ERROR,
          parameterMismatchMessage(wording, missingFromMemberParams, missingFromConstructorParams),
        )
      } else if (missingFromConstructor.isNotEmpty()) {
        if (isDeclaredInContainer) {
          for (memberParam in missingFromConstructorParams) {
            reporter.reportOn(
              memberParam.symbol.source,
              ASSISTED_INJECTION_ERROR,
              wording.extraParameter(memberParam.renderForDiagnostic()),
            )
          }
        } else {
          val mismatchedParams = missingFromConstructorParams.joinToString {
            it.renderForDiagnostic()
          }
          reporter.reportOn(
            containerSource,
            ASSISTED_INJECTION_ERROR,
            wording.inheritedExtraParameters(memberName, mismatchedParams),
          )
        }
      } else if (missingFromMember.isNotEmpty()) {
        val missingParams = missingFromMemberParams.joinToString { it.renderForDiagnostic() }
        val reportSource =
          if (isDeclaredInContainer) {
            memberSource
          } else {
            containerSource
          }
        reporter.reportOn(
          reportSource,
          ASSISTED_INJECTION_ERROR,
          wording.missingParameters(memberName, missingParams),
        )
      }
    }
  }

  private fun parameterMismatchMessage(
    wording: AssistedParameterMatchWording,
    missingFromMember: List<AssistedParameter>,
    missingFromConstructor: List<AssistedParameter>,
  ): String {
    return buildString {
      appendLine(
        "Parameter mismatch. ${wording.mismatchSubject} and assisted inject constructor " +
          "parameters must match (name and type) but found differences:",
      )
      appendLine("  Missing from ${wording.mismatchMemberLabel}:")
      for (param in missingFromMember) {
        appendLine("    - ${param.renderForDiagnostic()}")
      }
      appendLine("  Missing from constructor:")
      for (param in missingFromConstructor) {
        appendLine("    - ${param.renderForDiagnostic()}")
      }

      val memberIdentifiers = missingFromMember.mapTo(mutableSetOf()) { it.key.assistedIdentifier }
      val constructorIdentifiers =
        missingFromConstructor.mapTo(mutableSetOf()) { it.key.assistedIdentifier }
      val overlappingIdentifiers = memberIdentifiers intersect constructorIdentifiers
      if (overlappingIdentifiers.isNotEmpty()) {
        appendLine()
        val renderedIdentifiers = overlappingIdentifiers.joinToString { "`$it`" }
        val parameterLabel = if (overlappingIdentifiers.size == 1) "parameter" else "parameters"
        val verb = if (overlappingIdentifiers.size == 1) "appears" else "appear"
        append("  help: $renderedIdentifiers $parameterLabel $verb in both but has different types")
      }
    }
  }

  /**
   * Messages for [checkAssistedParametersMatch].
   *
   * Each kind of member that creates an `@AssistedInject` class names itself differently in errors.
   */
  internal sealed interface AssistedParameterMatchWording {
    /** Names the member in the parameter mismatch header, like "Assisted factory". */
    val mismatchSubject: String

    /** Names the member in the "Missing from" list, like "factory". */
    val mismatchMemberLabel: String

    fun duplicateParameter(key: FirAssistedParameterKey): String

    fun inheritedDuplicateParameters(memberName: String, keys: Set<FirAssistedParameterKey>): String

    fun extraParameter(renderedParam: String): String

    fun inheritedExtraParameters(memberName: String, renderedParams: String): String

    fun missingParameters(memberName: String, renderedParams: String): String

    /** Wording for `@AssistedFactory` functions. */
    data object Factory : AssistedParameterMatchWording {
      override val mismatchSubject = "Assisted factory"
      override val mismatchMemberLabel = "factory"

      override fun duplicateParameter(key: FirAssistedParameterKey) =
        "Assisted factory parameters must be unique. Found duplicate: $key"

      override fun inheritedDuplicateParameters(
        memberName: String,
        keys: Set<FirAssistedParameterKey>,
      ) =
        "Assisted factory parameters must be unique, but inherited factory function " +
          "'$memberName' has duplicates: ${keys.joinToString(", ")}"

      override fun extraParameter(renderedParam: String) =
        "Assisted factory parameter '$renderedParam' has no matching @Assisted constructor " +
          "parameter."

      override fun inheritedExtraParameters(memberName: String, renderedParams: String) =
        "Inherited assisted factory function '$memberName' has parameters with no matching " +
          "@Assisted constructor parameters: $renderedParams"

      override fun missingParameters(memberName: String, renderedParams: String) =
        "Assisted factory function '$memberName' is missing parameters for @Assisted " +
          "constructor parameters: $renderedParams"
    }

    /**
     * Wording for abstract graph members that return an `@AssistedInject` class.
     *
     * A property can't take parameters, so its missing-parameter message asks for a function.
     */
    data class GraphMember(val isProperty: Boolean) : AssistedParameterMatchWording {
      override val mismatchSubject = "Graph function"
      override val mismatchMemberLabel = "function"

      override fun duplicateParameter(key: FirAssistedParameterKey) =
        "Graph function parameters for @Assisted constructor parameters must be unique. Found " +
          "duplicate: $key"

      override fun inheritedDuplicateParameters(
        memberName: String,
        keys: Set<FirAssistedParameterKey>,
      ) =
        "Graph function parameters for @Assisted constructor parameters must be unique, but " +
          "inherited function '$memberName' has duplicates: ${keys.joinToString(", ")}"

      override fun extraParameter(renderedParam: String) =
        "Graph function parameter '$renderedParam' has no matching @Assisted constructor " +
          "parameter."

      override fun inheritedExtraParameters(memberName: String, renderedParams: String) =
        "Inherited graph function '$memberName' has parameters with no matching @Assisted " +
          "constructor parameters: $renderedParams"

      override fun missingParameters(memberName: String, renderedParams: String): String {
        return if (isProperty) {
          "Graph property '$memberName' can't supply @Assisted constructor parameters: " +
            "$renderedParams. Declare a function with matching parameters instead."
        } else {
          "Graph function '$memberName' is missing parameters for @Assisted constructor " +
            "parameters: $renderedParams"
        }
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
