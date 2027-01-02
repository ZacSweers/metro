// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.util.Optional
import kotlin.jvm.optionals.getOrNull
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.name.StandardClassIds

internal interface DefaultBindingLookup {
  fun lookupBinding(declaration: IrDeclarationWithName, clazz: IrClass): IrTypeKey?
}

/**
 * Resolves the bound type for a contributing class annotated with `@ContributesBinding`,
 * `@ContributesIntoSet`, or `@ContributesIntoMap`.
 *
 * Consolidates the resolution logic:
 * 1. Explicit `binding` parameter on the annotation
 * 2. Return type for contributed functions
 * 3. `@DefaultBinding` on a supertype (via [defaultBindingLookup])
 * 4. Single supertype (excluding `Any`)
 */
@Inject
@SingleIn(IrScope::class)
internal class IrBoundTypeResolver(
  private val metroContext: IrMetroContext,
  private val defaultBindingLookup: DefaultBindingLookup,
) {

  private val implicitBoundTypeCache = mutableMapOf<IrTypeKey, Optional<IrTypeKey>>()

  /**
   * Resolves the bound type for [contributingClass] given its contributing [annotation].
   *
   * An explicit bound type takes precedence over [functionReturnType]. Class contributions can also
   * bind to a single supertype or use a supertype's `@DefaultBinding`. Returns null if no bound
   * type could be resolved.
   *
   * @param contributingClass The annotated class or the generated wrapper for a contributed
   *   function.
   * @param annotation The contribution annotation, such as `@ContributesBinding`.
   * @param functionReturnType The source function's return type for a function contribution.
   */
  fun resolveBoundType(
    contributingClass: IrClass,
    annotation: IrConstructorCall,
    functionReturnType: IrType? = null,
  ): BoundTypeResult? =
    with(metroContext) {
      val explicitBindingType = annotation.bindingTypeOrNull()
      val type = explicitBindingType ?: functionReturnType

      // Anvil's ignoreQualifier applies to both the bound type and the contributing declaration.
      val qualifier =
        if (annotation.anvilIgnoreQualifier()) {
          null
        } else {
          type?.qualifierAnnotation() ?: contributingClass.qualifierAnnotation()
        }

      if (type != null) {
        return BoundTypeResult(IrTypeKey(type, qualifier), explicitBindingType)
      }

      val implicit = resolveImplicitBoundType(contributingClass, qualifier) ?: return null
      return BoundTypeResult(implicit, null)
    }

  private fun resolveImplicitBoundType(clazz: IrClass, qualifier: IrAnnotation?): IrTypeKey? {
    val cacheKey = IrTypeKey(clazz.defaultType, qualifier)
    return implicitBoundTypeCache
      .getOrPut(cacheKey) { // TODO iter once
        val supertypesExcludingAny =
          clazz.superTypes
            .mapNotNull {
              val rawType = it.rawTypeOrNull()
              if (rawType == null || rawType.classId == StandardClassIds.Any) {
                null
              } else {
                it to rawType
              }
            }
            .associate { it }

        // Check @DefaultBinding first — it takes priority over implicit single-supertype
        // resolution and establishes IC links. Fall back to single supertype if no default found.
        val result =
          resolveDefaultBinding(clazz, supertypesExcludingAny)
            ?: supertypesExcludingAny.keys.singleOrNull()?.let { IrTypeKey(it, qualifier) }
        Optional.ofNullable(result)
      }
      .getOrNull()
  }

  /** Finds the first supertype with a `@DefaultBinding`. Ambiguity is checked in FIR. */
  private fun resolveDefaultBinding(
    caller: IrDeclarationWithName,
    supertypes: Map<IrType, IrClass>,
  ): IrTypeKey? {
    for ([_, supertypeClass] in supertypes) {
      val bindingTypeKey = defaultBindingLookup.lookupBinding(caller, supertypeClass) ?: continue
      return bindingTypeKey
    }
    return null
  }

  /**
   * @property typeKey The resolved bound type key.
   * @property explicitBindingType The explicit binding type from the annotation's `binding`
   *   parameter, or null if the type was implicitly resolved.
   */
  data class BoundTypeResult(val typeKey: IrTypeKey, val explicitBindingType: IrType?)
}
