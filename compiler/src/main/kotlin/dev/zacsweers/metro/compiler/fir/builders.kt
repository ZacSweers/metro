// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import dev.zacsweers.metro.compiler.compat.setSourceAndLocality
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.descriptors.Visibility
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.FirResolvePhase
import org.jetbrains.kotlin.fir.declarations.FirTypeParameterRef
import org.jetbrains.kotlin.fir.declarations.FirValueParameter
import org.jetbrains.kotlin.fir.declarations.builder.FirNamedFunctionBuilder
import org.jetbrains.kotlin.fir.declarations.builder.FirValueParameterBuilder
import org.jetbrains.kotlin.fir.declarations.builder.buildNamedFunction
import org.jetbrains.kotlin.fir.declarations.builder.buildValueParameter
import org.jetbrains.kotlin.fir.declarations.builder.buildValueParameterCopy
import org.jetbrains.kotlin.fir.declarations.impl.FirResolvedDeclarationStatusImpl
import org.jetbrains.kotlin.fir.declarations.origin
import org.jetbrains.kotlin.fir.expressions.FirFunctionCall
import org.jetbrains.kotlin.fir.expressions.buildResolvedArgumentList
import org.jetbrains.kotlin.fir.expressions.builder.buildArgumentList
import org.jetbrains.kotlin.fir.expressions.builder.buildFunctionCall
import org.jetbrains.kotlin.fir.expressions.builder.buildLiteralExpression
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.java.declarations.FirJavaField
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.plugin.DeclarationBuildingContext
import org.jetbrains.kotlin.fir.references.builder.buildResolvedNamedReference
import org.jetbrains.kotlin.fir.resolve.substitution.ConeSubstitutor
import org.jetbrains.kotlin.fir.resolve.substitution.substitutorByMap
import org.jetbrains.kotlin.fir.scopes.impl.toConeType
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirTypeParameterSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirValueParameterSymbol
import org.jetbrains.kotlin.fir.toEffectiveVisibility
import org.jetbrains.kotlin.fir.toFirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.fir.types.coneType
import org.jetbrains.kotlin.fir.types.coneTypeOrNull
import org.jetbrains.kotlin.fir.types.constructType
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.types.ConstantValueKind

internal fun FirDeclarationGenerationExtension.generateMemberFunction(
  owner: FirClassLikeSymbol<*>,
  returnTypeRef: FirTypeRef,
  callableId: CallableId,
  origin: FirDeclarationOrigin = Keys.Default.origin,
  visibility: Visibility = Visibilities.Public,
  modality: Modality = Modality.FINAL,
  body: FirNamedFunctionBuilder.() -> Unit = {},
): FirFunction {
  contract { callsInPlace(body, InvocationKind.EXACTLY_ONCE) }
  return generateMemberFunction(
    owner,
    { returnTypeRef.coneType },
    callableId,
    origin,
    visibility,
    modality,
    body,
  )
}

@Suppress("LEAKED_IN_PLACE_LAMBDA", "WRONG_INVOCATION_KIND")
internal fun FirDeclarationGenerationExtension.generateMemberFunction(
  owner: FirClassLikeSymbol<*>,
  returnTypeProvider: (List<FirTypeParameterRef>) -> ConeKotlinType,
  callableId: CallableId,
  origin: FirDeclarationOrigin = Keys.Default.origin,
  visibility: Visibility = Visibilities.Public,
  modality: Modality = Modality.FINAL,
  body: FirNamedFunctionBuilder.() -> Unit = {},
): FirFunction {
  contract { callsInPlace(body, InvocationKind.EXACTLY_ONCE) }
  return with(session.compatContext) {
    buildNamedFunction {
      resolvePhase = FirResolvePhase.BODY_RESOLVE
      moduleData = session.moduleData
      this.origin = origin

      setSourceAndLocality(owner)

      val functionSymbol = FirNamedFunctionSymbol(callableId)
      symbol = functionSymbol
      name = callableId.callableName

      status =
        FirResolvedDeclarationStatusImpl(
          visibility,
          modality,
          Visibilities.Public.toEffectiveVisibility(owner, forClass = true),
        )

      dispatchReceiverType = owner.constructType()

      body()

      // Must go after body() because type parameters are added there
      returnTypeRef = returnTypeProvider(typeParameters).toFirResolvedTypeRef()
    }
  }
}

@OptIn(SymbolInternals::class)
context(compatContext: CompatContext)
internal fun FirDeclarationGenerationExtension.copyParameters(
  functionBuilder: FirNamedFunctionBuilder,
  sourceParameters: List<MetroFirValueParameter>,
  // TODO it would be neat to transform default value expressions in FIR? Right now only
  //  simple ones are supported
  copyParameterDefaults: Boolean,
  parameterInit: FirValueParameterBuilder.(original: MetroFirValueParameter) -> Unit = {},
) {
  for (original in sourceParameters) {
    val newParam =
      when (val originalFir = original.symbol.fir) {
        // Java fields don't have parameters we can just copy,
        // so we build a real one here based on it
        is FirJavaField -> {
          buildValueParameter {
            this.moduleData = originalFir.moduleData
            name = original.name
            origin = Keys.RegularParameter.origin
            symbol = FirValueParameterSymbol()
            containingDeclarationSymbol = functionBuilder.symbol
            returnTypeRef = originalFir.returnTypeRef
            symbol = FirValueParameterSymbol()
            parameterInit(original)
            if (originalFir.symbol.hasInitializer) {
              if (originalFir.symbol.hasMetroDefault(session)) {
                if (!copyParameterDefaults) {
                  defaultValue = buildSafeDefaultValueStub(session)
                }
              } else {
                defaultValue = null
              }
            }
          }
            .apply {
              context(session.compatContext) { replaceAnnotationsSafe(original.symbol.annotations) }
            }
        }
        else -> {
          with(compatContext) {
              // We don't assign a source here. Even using fakeElement() still sometimes results
              // in
              // using mismatched offsets, regardless of the kind
              buildValueParameterCopy(
                originalFir as FirValueParameter,
              ) // We don't assign a source here. Even using fakeElement() still sometimes results
              // in
              // using mismatched offsets, regardless of the kind
              {
                name = original.name
                origin = Keys.RegularParameter.origin
                symbol = FirValueParameterSymbol()
                containingDeclarationSymbol = functionBuilder.symbol
                parameterInit(original)
                if (originalFir.symbol.hasDefaultValue) {
                  if (originalFir.symbol.hasMetroDefault(session)) {
                    if (!copyParameterDefaults) {
                      defaultValue = buildSafeDefaultValueStub(session)
                    }
                  } else {
                    defaultValue = null
                  }
                }
                // We don't assign a source here. Even using fakeElement() still sometimes results
                // in
                // using mismatched offsets, regardless of the kind
                source = null
              }
            }
            .apply {
              context(session.compatContext) { replaceAnnotationsSafe(original.symbol.annotations) }
            }
        }
      }
    functionBuilder.valueParameters += newParam
  }
}

// Workaround for https://youtrack.jetbrains.com/issue/KT-81808
internal fun buildSafeDefaultValueStub(
  session: FirSession,
  message: String = "Stub!",
): FirFunctionCall {
  return buildFunctionCall {
    this.coneTypeOrNull = session.builtinTypes.nothingType.coneType
    this.calleeReference = buildResolvedNamedReference {
      this.resolvedSymbol = session.metroFirBuiltIns.errorFunctionSymbol
      this.name = session.metroFirBuiltIns.errorFunctionSymbol.name
    }
    argumentList =
      buildResolvedArgumentList(
        buildArgumentList {
          this.arguments +=
            buildLiteralExpression(
              source = null,
              kind = ConstantValueKind.String,
              value = message,
              setType = true,
            )
        },
        LinkedHashMap(),
      )
  }
}

internal fun FirDeclarationGenerationExtension.buildSimpleValueParameter(
  name: Name,
  type: FirTypeRef,
  containingFunctionSymbol: FirFunctionSymbol<*>,
  origin: FirDeclarationOrigin = Keys.RegularParameter.origin,
  isCrossinline: Boolean = false,
  isNoinline: Boolean = false,
  isVararg: Boolean = false,
  body: FirValueParameterBuilder.() -> Unit = {},
): FirValueParameter {
  return buildValueParameter {
    resolvePhase = FirResolvePhase.BODY_RESOLVE
    moduleData = session.moduleData
    this.origin = origin
    returnTypeRef = type
    this.name = name
    symbol = FirValueParameterSymbol()
    this.containingDeclarationSymbol = containingFunctionSymbol
    this.isCrossinline = isCrossinline
    this.isNoinline = isNoinline
    this.isVararg = isVararg

    // We don't assign a source here. Even using fakeElement() still sometimes results in
    // using mismatched offsets, regardless of the kind
    source = null
    body()
  }
}

internal fun DeclarationBuildingContext<*>.copyTypeParametersFrom(
  classSymbol: FirClassSymbol<*>,
  session: FirSession,
  // This is disabled by default because in all our type parameter lookups, we are generating
  // declarations where we don't actually need bounds to be present/visible to the user and they are
  // usually not resolved at the time we look. We can revisit in the future if there's a way added
  // to call resolvedBounds without it throwing (such as an "isResolved" or something first)
  includeBounds: Boolean = false,
  // Resolves bounds in the owner's scope when Kotlin hasn't resolved them yet.
  ownerResolver: CompatTypeResolver? = null,
) {
  for (parameter in classSymbol.typeParameterSymbols) {
    typeParameter(name = parameter.name, variance = parameter.variance) {
      if (includeBounds) {
        for (bound in parameter.boundsForGeneration(ownerResolver)) {
          bound { typeParameters ->
            val arguments = typeParameters.map { it.toConeType() }
            val substitutor = substitutor(classSymbol, arguments, session)
            substitutor.substituteOrSelf(bound)
          }
        }
      }
    }
  }
}

/**
 * Returns this type parameter's bounds. [resolver] resolves unresolved bounds in the owner's scope.
 * All bounds come from `resolvedBounds` if any bound fails to resolve there.
 */
@OptIn(SymbolInternals::class)
private fun FirTypeParameterSymbol.boundsForGeneration(
  resolver: CompatTypeResolver?,
): List<ConeKotlinType> {
  if (resolver == null) {
    return resolvedBounds.map { it.coneType }
  }

  return fir.bounds.map { bound ->
    bound.resolveInOwner(resolver)?.coneType ?: return resolvedBounds.map { it.coneType }
  }
}

internal fun substitutor(
  classSymbol: FirClassLikeSymbol<*>,
  builderArguments: List<ConeKotlinType>,
  session: FirSession,
): ConeSubstitutor {
  val typeParameters = classSymbol.typeParameterSymbols
  return substitutorByMap(typeParameters.zip(builderArguments).toMap(), session)
}
