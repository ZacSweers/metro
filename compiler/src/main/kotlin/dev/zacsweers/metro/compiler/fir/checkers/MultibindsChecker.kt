// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir.checkers

import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.fir.MetroFirAnnotation
import dev.zacsweers.metro.compiler.fir.annotationsIn
import dev.zacsweers.metro.compiler.fir.classIds
import dev.zacsweers.metro.compiler.fir.compatContext
import dev.zacsweers.metro.compiler.fir.diagnosticString
import dev.zacsweers.metro.compiler.fir.hasImplicitClassKey
import dev.zacsweers.metro.compiler.fir.isOrImplements
import dev.zacsweers.metro.compiler.fir.isOverride
import dev.zacsweers.metro.compiler.fir.mapKeyClassValueExpression
import dev.zacsweers.metro.compiler.fir.metroDiagnostics
import dev.zacsweers.metro.compiler.fir.metroFirBuiltIns
import dev.zacsweers.metro.compiler.fir.reportOn
import dev.zacsweers.metro.compiler.fir.resolveClassId
import dev.zacsweers.metro.compiler.fir.toClassSymbolCompat
import dev.zacsweers.metro.compiler.metroAnnotations
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.descriptors.isAnnotationClass
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirCallableDeclarationChecker
import org.jetbrains.kotlin.fir.analysis.checkers.fullyExpandedClassId
import org.jetbrains.kotlin.fir.declarations.FirBackingField
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclaration
import org.jetbrains.kotlin.fir.declarations.FirConstructor
import org.jetbrains.kotlin.fir.declarations.FirFunction
import org.jetbrains.kotlin.fir.declarations.FirPropertyAccessor
import org.jetbrains.kotlin.fir.declarations.FirValueParameter
import org.jetbrains.kotlin.fir.declarations.hasAnnotation
import org.jetbrains.kotlin.fir.declarations.utils.isEnumClass
import org.jetbrains.kotlin.fir.resolve.defaultType
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.types.ConeStarProjection
import org.jetbrains.kotlin.fir.types.ConeTypeProjection
import org.jetbrains.kotlin.fir.types.classLikeLookupTagIfAny
import org.jetbrains.kotlin.fir.types.coneTypeOrNull
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.fir.types.isArrayType
import org.jetbrains.kotlin.fir.types.isKClassType
import org.jetbrains.kotlin.fir.types.isMarkedNullable
import org.jetbrains.kotlin.fir.types.isPrimitive
import org.jetbrains.kotlin.fir.types.isString
import org.jetbrains.kotlin.fir.types.isSubtypeOf
import org.jetbrains.kotlin.fir.types.type
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.StandardClassIds

internal object MultibindsChecker : FirCallableDeclarationChecker(MppCheckerKind.Common) {

  context(context: CheckerContext, reporter: DiagnosticReporter)
  override fun check(declaration: FirCallableDeclaration) {
    // A constructor can inherit a class-level contribution key without @IntoMap.
    if (declaration is FirConstructor || declaration is FirValueParameter) {
      return
    }

    if (declaration is FirPropertyAccessor || declaration is FirBackingField) {
      return
    }

    val source = declaration.source ?: return
    val session = context.session
    // Single-pass annotation extraction. checkImpl reuses this so we don't walk the annotation
    // list more than once per call.
    val annotations = declaration.symbol.metroAnnotations()
    val isRelevant =
      annotations.isMultibinds ||
        annotations.isElementsIntoSet ||
        annotations.isIntoMap ||
        annotations.isIntoSet ||
        annotations.mapKey != null
    if (!isRelevant) return
    session.trace(name = { "MultibindsChecker(${declaration.symbol.callableId})" }) {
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

    val isMultibinds = annotations.isMultibinds
    val isElementsIntoSet = annotations.isElementsIntoSet
    val isIntoMap = annotations.isIntoMap
    val isIntoSet = annotations.isIntoSet

    val declaredMapKey = annotations.mapKey

    // Must check this early
    if (!annotations.isIntoMap && declaredMapKey != null) {
      // FunctionInjectionChecker validates each contribution with its own binding type.
      if (declaration.hasAnnotation(MetroClassIds.contributesIntoMap, session)) {
        return
      }

      val mapKeySource = declaredMapKey.fir.source ?: source
      val isProvidesOrBinds = annotations.isProvides || annotations.isBinds
      val isMultibinding = isMultibinds || isIntoSet || isElementsIntoSet
      val isBindingDeclaration =
        isProvidesOrBinds || isMultibinding || annotations.isBindsOptionalOf
      if (isBindingDeclaration) {
        reporter.reportOn(
          mapKeySource,
          metroDiagnostics.MULTIBINDS_ERROR,
          "`@MapKey` annotations are only allowed on `@IntoMap` declarations.",
        )
      } else {
        // Another tool may read this key and generate the `@IntoMap` binding itself.
        reporter.reportOn(
          mapKeySource,
          metroDiagnostics.MAP_KEY_WITHOUT_INTO_MAP,
          "`@MapKey` annotations are only allowed on `@IntoMap` declarations. If another tool " +
            "binds this declaration into a map, lower this error with the `diagnostic-level` " +
            "compiler option, like `MAP_KEY_WITHOUT_INTO_MAP:warning`.",
        )
      }
      return
    }

    if (!isMultibinds && !isElementsIntoSet && !isIntoMap && !isIntoSet) {
      return
    }

    // Exactly one
    if (!(isMultibinds xor isElementsIntoSet xor isIntoMap xor isIntoSet)) {
      reporter.reportOn(
        source,
        metroDiagnostics.MULTIBINDS_ERROR,
        "Only one of `@Multibinds`, `@ElementsIntoSet`, `@IntoMap`, or `@IntoSet` is allowed.",
      )
      return
    }

    // Multibinds cannot be overrides
    if (declaration.isOverride(session)) {
      reporter.reportOn(source, metroDiagnostics.MULTIBINDS_OVERRIDE_ERROR)
      return
    }

    if (annotations.isMultibinds) {
      // Cannot also be Provides/Binds
      if (annotations.isProvides || annotations.isBinds) {
        reporter.reportOn(
          source,
          metroDiagnostics.MULTIBINDS_ERROR,
          "`@Multibinds` declarations cannot also be annotated with `@Provides` or `@Binds` annotations.",
        )
        return
      }

      // No need to check for explicit return types as that's enforced implicitly by the abstract
      // check above

      val returnType = declaration.returnTypeRef.coneTypeOrNull ?: return
      // Type parameter return types have no class ID. They fall into the Map-or-Set error below.
      val returnTypeClassId = returnType.classLikeLookupTagIfAny?.classId

      // @Multibinds must return only Map or Set
      if (returnTypeClassId != StandardClassIds.Map && returnTypeClassId != StandardClassIds.Set) {
        reporter.reportOn(
          declaration.returnTypeRef.source ?: source,
          metroDiagnostics.MULTIBINDS_ERROR,
          "`@Multibinds` declarations can only return a `Map` or `Set`.",
        )
        return
      } else if (returnTypeClassId == StandardClassIds.Map) {
        when (val keyTypeArg = returnType.typeArguments[0]) {
          ConeStarProjection -> {
            reporter.reportOn(
              declaration.returnTypeRef.source ?: source,
              metroDiagnostics.MULTIBINDS_ERROR,
              "Multibinding Map keys cannot be star projections. Use a concrete type instead.",
            )
            return
          }
          else -> {
            if (keyTypeArg.type?.isMarkedNullable == true) {
              reporter.reportOn(
                declaration.returnTypeRef.source ?: source,
                metroDiagnostics.MULTIBINDS_ERROR,
                "Multibinding map keys cannot be nullable. Use a non-nullable type instead.",
              )
            } else {
              // Keys can only be const-able or annotation classes
              keyTypeArg.type?.let { keyType ->
                val isJavaClassType =
                  session.metroFirBuiltIns.options.enableKClassToClassInterop &&
                    keyType.classLikeLookupTagIfAny?.classId == MetroIds.ClassIds.JavaLangClass
                if (
                  keyType.isPrimitive ||
                    keyType.isString ||
                    keyType.isKClassType() ||
                    isJavaClassType ||
                    keyType.toClassSymbolCompat(session)?.isEnumClass == true
                ) {
                  // ok
                } else if (keyType.isArrayType) {
                  // Arrays don't implement hashcode
                  reporter.reportOn(
                    declaration.returnTypeRef.source ?: source,
                    metroDiagnostics.MULTIBINDS_ERROR,
                    "Multibinding map keys cannot be arrays.",
                  )
                } else {
                  keyType.toClassSymbolCompat(session)?.let { keyClass ->
                    if (keyClass.classKind.isAnnotationClass) {
                      // Ensure this annotation is annotated with MapKey
                      val mapKey =
                        keyClass
                          .annotationsIn(session, session.classIds.mapKeyAnnotations)
                          .firstOrNull()
                      if (mapKey == null) {
                        reporter.reportOn(
                          declaration.returnTypeRef.source ?: source,
                          metroDiagnostics.MULTIBINDS_ERROR,
                          "Multibinding map key '${keyClass.classId.diagnosticString}' is not annotated with @MapKey(unwrapValue = false).",
                        )
                      } else if (
                        with(session.compatContext) {
                          mapKey.getBooleanArgumentCompat(MetroIds.Names.unwrapValue, session)
                        } != false
                      ) {
                        reporter.reportOn(
                          declaration.returnTypeRef.source ?: source,
                          metroDiagnostics.MULTIBINDS_ERROR,
                          "Multibinding map key '${keyClass.classId.diagnosticString}' is annotated with @MapKey but does not set MapKey.unwrapValue to false. This is necessary to use wrapped values as multibinding map keys.",
                        )
                      }
                    } else {
                      reporter.reportOn(
                        declaration.returnTypeRef.source ?: source,
                        metroDiagnostics.MULTIBINDS_ERROR,
                        "Multibinding map keys must be a primitive, String, KClass, enum, or an annotation class.",
                      )
                    }
                  }
                }
              }
            }
          }
        }

        val isStar =
          returnType.typeArguments[1].isStarOrProviderOfStar(session, checkProviderOfLazy = true)
        if (isStar) {
          reporter.reportOn(
            declaration.returnTypeRef.source ?: source,
            metroDiagnostics.MULTIBINDS_ERROR,
            "Multibinding Map values cannot be star projections. Use a concrete type instead.",
          )
          return
        }
      } else if (returnTypeClassId == StandardClassIds.Set) {
        val isStar =
          returnType.typeArguments[0].isStarOrProviderOfStar(session, checkProviderOfLazy = false)
        if (isStar) {
          reporter.reportOn(
            declaration.returnTypeRef.source ?: source,
            metroDiagnostics.MULTIBINDS_ERROR,
            "Multibinding Set elements cannot be star projections. Use a concrete type instead.",
          )
          return
        }
      }
      return
    }

    // Check implicit class key usage on @IntoMap declarations
    if (isIntoMap && declaredMapKey != null) {
      // For @Binds, the implicit type is the input type (receiver or value param)
      val implicitType =
        if (annotations.isBinds) {
          val inputTypeRef =
            declaration.receiverParameter?.typeRef
              ?: (declaration as? FirFunction)?.valueParameters?.firstOrNull()?.returnTypeRef
          inputTypeRef?.coneTypeOrNull?.fullyExpandedClassId(session)
        } else {
          null
        }
      checkImplicitClassKeyUsage(session, declaredMapKey, implicitType, source)
    }

    // @IntoSet, @IntoMap, and @ElementsIntoSet must also be provides/binds
    if (!(annotations.isProvides || annotations.isBinds)) {
      reporter.reportOn(
        source,
        metroDiagnostics.MULTIBINDS_ERROR,
        "`@IntoSet`, `@IntoMap`, and `@ElementsIntoSet` must be used in conjunction with `@Provides` or `@Binds` annotations.",
      )
      return
    }

    // @ElementsIntoSet must be a Collection
    if (annotations.isElementsIntoSet) {
      // Provides checker will check separately for an explicit return type
      declaration.returnTypeRef.coneTypeOrNull?.let { returnConeType ->
        returnConeType.toClassSymbolCompat(session)?.let { returnType ->
          if (!returnType.isOrImplements(StandardClassIds.Collection, session)) {
            reporter.reportOn(
              declaration.returnTypeRef.source ?: source,
              metroDiagnostics.MULTIBINDS_ERROR,
              "`@ElementsIntoSet` must return a Collection.",
            )
          } else if (returnConeType.isMarkedNullable) {
            reporter.reportOn(
              declaration.returnTypeRef.source ?: source,
              metroDiagnostics.MULTIBINDS_ERROR,
              "`@ElementsIntoSet` must return a non-null Collection.",
            )
          } else if (
            returnConeType.typeArguments.size != 1 || !returnType.hasElementParameter(session)
          ) {
            reporter.reportOn(
              declaration.returnTypeRef.source ?: source,
              metroDiagnostics.MULTIBINDS_ERROR,
              "`@ElementsIntoSet` requires the collection's only type argument to be its element type. " +
                "Declare the return type as `Set<E>` and use `toSet()`, or return `Collection<E>` directly.",
            )
          } else if (returnConeType.typeArguments[0] is ConeStarProjection) {
            reporter.reportOn(
              declaration.returnTypeRef.source ?: source,
              metroDiagnostics.MULTIBINDS_ERROR,
              "`@ElementsIntoSet` cannot return a star projection type.",
            )
          }
        }
      }
    }
  }

  /** IR uses the sole argument of C<E> as the set element, so C<E> must implement Collection<E>. */
  private fun FirClassSymbol<*>.hasElementParameter(session: FirSession): Boolean {
    val declared = defaultType()
    val collection = StandardClassIds.Collection.constructClassLikeType(declared.typeArguments)
    return declared.isSubtypeOf(collection, session)
  }

  private fun ConeTypeProjection.isStarOrProviderOfStar(
    session: FirSession,
    checkProviderOfLazy: Boolean,
  ): Boolean {
    if (this == ConeStarProjection) return true

    type?.let {
      // Check if it's a Provider<*> or Provider<Lazy<*>>
      val classIds = session.metroFirBuiltIns.classIds
      val classId = it.classLikeLookupTagIfAny?.classId
      val isProvider = it.typeArguments.isNotEmpty() && classId in classIds.providerTypes
      val isSuspendProvider =
        it.typeArguments.isNotEmpty() && classId in classIds.suspendProviderTypes
      if (isProvider || isSuspendProvider) {
        val arg = it.typeArguments[0]
        if (arg == ConeStarProjection) {
          return true
        } else if (checkProviderOfLazy && isProvider) {
          // Check if it's a Lazy<*>
          val argType = arg.type ?: return false
          val isLazyStar =
            argType.typeArguments.isNotEmpty() &&
              argType.classLikeLookupTagIfAny?.classId in classIds.lazyTypes &&
              argType.typeArguments[0] == ConeStarProjection
          if (isLazyStar) {
            return true
          }
        }
      }
    }

    return false
  }
}

/**
 * Checks implicit class key usage on a map key annotation. If the map key has `implicitClassKey =
 * true`:
 * - Requires an explicit value for contributed functions.
 * - Reports an error if the value is explicitly `Nothing::class` (reserved sentinel).
 * - Reports a warning if [implicitType] is provided and the value matches it (redundant).
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
internal fun checkImplicitClassKeyUsage(
  session: FirSession,
  mapKey: MetroFirAnnotation,
  implicitType: ClassId?,
  source: KtSourceElement?,
  requireExplicitValue: Boolean = false,
) {
  if (!mapKey.hasImplicitClassKey(session)) return

  val valueArg = mapKey.mapKeyClassValueExpression()
  if (valueArg == null) {
    if (requireExplicitValue) {
      reporter.reportOn(
        mapKey.fir.source ?: source,
        metroDiagnostics.MAP_KEY_IMPLICIT_CLASS_KEY_ERROR,
        "Contributed functions require an explicit class key value.",
      )
    }

    return
  }

  val valueClassId = valueArg.resolveClassId(session) ?: return
  val argSource = valueArg.source ?: mapKey.fir.source ?: source

  if (valueClassId == StandardClassIds.Nothing) {
    reporter.reportOn(
      argSource,
      metroDiagnostics.MAP_KEY_IMPLICIT_CLASS_KEY_ERROR,
      "`Nothing::class` is a reserved \"unset\" sentinel value for implicit class keys and cannot be used as an explicit map key value.",
    )
  } else if (implicitType != null && valueClassId == implicitType) {
    reporter.reportOn(
      argSource,
      metroDiagnostics.MAP_KEY_REDUNDANT_IMPLICIT_CLASS_KEY,
      "Explicit class key value '${valueClassId.diagnosticString}::class' is the same as the implicit class key and can be omitted.",
    )
  }
}
