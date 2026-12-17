// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.diagnostics.ConeSimpleDiagnostic
import org.jetbrains.kotlin.fir.diagnostics.DiagnosticKind
import org.jetbrains.kotlin.fir.resolve.ScopeSession
import org.jetbrains.kotlin.fir.resolve.SupertypeSupplier
import org.jetbrains.kotlin.fir.resolve.TypeResolutionConfiguration
import org.jetbrains.kotlin.fir.resolve.getContainingClassSymbol
import org.jetbrains.kotlin.fir.resolve.providers.firProvider
import org.jetbrains.kotlin.fir.resolve.typeResolver
import org.jetbrains.kotlin.fir.scopes.createImportingScopes
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirFunctionSymbol
import org.jetbrains.kotlin.fir.types.ConeErrorType
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.ConeStarProjection
import org.jetbrains.kotlin.fir.types.ConeTypeProjection
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirTypeProjectionWithVariance
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.fir.types.FirUserTypeRef
import org.jetbrains.kotlin.fir.types.coneType
import org.jetbrains.kotlin.fir.types.coneTypeOrNull
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.fir.types.toTypeProjection
import org.jetbrains.kotlin.name.ClassId

/**
 * A custom type resolver focused on resolving [FirTypeRef] instances potentially from other files
 * in the same compilation. To do this, we manually create custom
 * [MetroFirTypeResolver.LocalMetroFirTypeResolver] instances that encapsulate a cached
 * [TypeResolutionConfiguration] that can resolve types in that file. This is particularly important
 * for `@Contributes*.replaces` resolution in contribution merging, as these class references may
 * otherwise not be resolvable otherwise if they are in the same compilation but a different file
 * from the graph.
 *
 * For external origins, this just looks up the type ref [ConeKotlinType] directly since it is
 * already resolved.
 *
 * During generation Kotlin can also supply a resolver for the current owner via [forOwner].
 */
public sealed interface MetroFirTypeResolver {
  public fun resolveType(typeRef: FirTypeRef): ConeKotlinType

  public interface Factory {
    public fun create(classSymbol: FirClassLikeSymbol<*>): MetroFirTypeResolver?

    context(compatContext: CompatContext)
    public fun create(functionSymbol: FirFunctionSymbol<*>): MetroFirTypeResolver?

    public companion object {
      /** Use the cached factory provided by the API if possible. */
      operator fun invoke(session: FirSession): Factory = FactoryImpl(session)
    }
  }

  private class FactoryImpl(
    private val session: FirSession,
    private val enclosingScopes: FirSupertypeLookup? = null,
  ) : Factory {
    private val scopeSession = ScopeSession()
    private val resolversByFile = mutableMapOf<FirFile, LocalMetroFirTypeResolver>()
    private val externalResolver by lazy { ExternalMetroFirTypeResolver(session) }
    private val allSessions: List<FirSession> by lazy { session.allSessions }

    override fun create(classSymbol: FirClassLikeSymbol<*>): MetroFirTypeResolver? {
      if (classSymbol.origin !is FirDeclarationOrigin.Source) {
        return externalResolver
      }

      // Look up through all firProviders as we may be a KMP compilation
      // The implementation of getFirClassifierContainerFileIfAny is an O(1) lookup in its impl in
      // FirProviderImpl
      val file: FirFile =
        allSessions.firstNotNullOfOrNull {
          it.firProvider.getFirClassifierContainerFileIfAny(classSymbol)
        } ?: return null

      val fileResolver = create(file)
      if (enclosingScopes == null || !classSymbol.classId.isNestedClass) {
        return fileResolver
      }

      return ContributionTypeResolver(classSymbol.classId, enclosingScopes, fileResolver)
    }

    context(compatContext: CompatContext)
    override fun create(functionSymbol: FirFunctionSymbol<*>): MetroFirTypeResolver? {
      if (functionSymbol.origin !is FirDeclarationOrigin.Source) {
        return externalResolver
      }

      // if it's not top-level, create in the class instead
      val enclosingClass = functionSymbol.getContainingClassSymbol()
      if (enclosingClass != null) {
        return create(enclosingClass)
      }

      // Look up through all firProviders as we may be a KMP compilation
      val file: FirFile =
        allSessions.firstNotNullOfOrNull {
          it.firProvider.getFirCallableContainerFile(functionSymbol)
        } ?: return null

      return create(file)
    }

    private fun create(file: FirFile): MetroFirTypeResolver {
      return resolversByFile.getOrPut(file) {
        // Kotlin builds importing scopes from lowest to highest priority.
        val scopes = createImportingScopes(file, session, scopeSession).asReversed()
        val configuration =
          session.compatContext.createTypeResolutionConfigurationCompat(scopes, useSiteFile = file)
        LocalMetroFirTypeResolver(session, configuration)
      }
    }
  }

  /**
   * Looks for a written name in [owner]'s enclosing classes before the file's imports. Contribution
   * class literals can refer to a sibling of any enclosing class.
   *
   * A type found in an enclosing class keeps its written type arguments and nullability. It doesn't
   * get the implicit arguments of an inner class's outer class.
   */
  private class ContributionTypeResolver(
    private val owner: ClassId,
    private val lookup: FirSupertypeLookup,
    private val fileResolver: MetroFirTypeResolver,
  ) : MetroFirTypeResolver {
    override fun resolveType(typeRef: FirTypeRef): ConeKotlinType {
      if (typeRef is FirUserTypeRef && typeRef.qualifier.isNotEmpty()) {
        val nested = lookup.enclosingClassifierOrNull(owner, typeRef.qualifier.map { it.name })
        if (nested != null) {
          return nested.constructClassLikeType(writtenArguments(typeRef), typeRef.isMarkedNullable)
        }
      }

      return fileResolver.resolveType(typeRef)
    }

    /**
     * Resolves [typeRef]'s written type arguments with this resolver, so they can name siblings of
     * enclosing classes too. Like Kotlin, the innermost qualifier part's arguments come first.
     */
    private fun writtenArguments(typeRef: FirUserTypeRef): Array<ConeTypeProjection> {
      val arguments = mutableListOf<ConeTypeProjection>()

      for (part in typeRef.qualifier.asReversed()) {
        for (argument in part.typeArgumentList.typeArguments) {
          arguments +=
            if (argument is FirTypeProjectionWithVariance) {
              resolveType(argument.typeRef).toTypeProjection(argument.variance)
            } else {
              ConeStarProjection
            }
        }
      }

      return arguments.toTypedArray()
    }
  }

  private class ExternalMetroFirTypeResolver(private val session: FirSession) :
    MetroFirTypeResolver {

    private val configuration =
      session.compatContext.createTypeResolutionConfigurationCompat(emptyList(), useSiteFile = null)

    override fun resolveType(typeRef: FirTypeRef): ConeKotlinType {
      check(typeRef is FirUserTypeRef)
      // Try the already-resolved type first, but fall back to actual resolution for cases where
      // the type ref is freshly constructed and unresolved (e.g., during SUPERTYPES phase in
      // Kotlin 2.3.20+).
      typeRef.coneTypeOrNull?.let {
        return it
      }
      return session.typeResolver
        .resolveType(
          typeRef = typeRef,
          configuration = configuration,
          areBareTypesAllowed = true,
          isOperandOfIsOperator = false,
          resolveDeprecations = false,
          supertypeSupplier = SupertypeSupplier.Default,
          expandTypeAliases = false,
        )
        .type
    }
  }

  private class LocalMetroFirTypeResolver(
    private val session: FirSession,
    private val configuration: TypeResolutionConfiguration,
  ) : MetroFirTypeResolver {
    override fun resolveType(typeRef: FirTypeRef): ConeKotlinType {
      if (typeRef is FirResolvedTypeRef) return typeRef.coneType
      return session.typeResolver
        .resolveType(
          typeRef = typeRef,
          configuration = configuration,
          areBareTypesAllowed = true,
          isOperandOfIsOperator = false,
          resolveDeprecations = false,
          supertypeSupplier = SupertypeSupplier.Default,
          expandTypeAliases = false,
        )
        .type
    }
  }

  public companion object {
    /** Creates a factory whose resolvers also search a nested class's enclosing classes. */
    internal fun forContributions(session: FirSession): Factory =
      FactoryImpl(session, session.metroFirBuiltIns.supertypeLookup)

    // For cases where we use this in IR, types are already resolved so just read coneType
    internal fun forIrUse(): MetroFirTypeResolver = IrMetroFirTypeResolver
  }

  private object IrMetroFirTypeResolver : MetroFirTypeResolver {
    override fun resolveType(typeRef: FirTypeRef): ConeKotlinType {
      check(typeRef is FirUserTypeRef)
      return typeRef.coneType
    }
  }
}

public fun MetroFirTypeResolver.Factory.caching(): MetroFirTypeResolver.Factory {
  return object : MetroFirTypeResolver.Factory by this {
    private val delegate = this@caching
    private val typeResolverCache = mutableMapOf<FirClassLikeSymbol<*>, Any>()

    override fun create(classSymbol: FirClassLikeSymbol<*>): MetroFirTypeResolver? {
      val cached = typeResolverCache[classSymbol]
      if (cached != null) {
        @Suppress("UNCHECKED_CAST")
        return if (cached === NULL_SENTINEL) null else cached as MetroFirTypeResolver
      }
      val computed = delegate.create(classSymbol)
      typeResolverCache[classSymbol] = computed ?: NULL_SENTINEL
      return computed
    }
  }
}

private val NULL_SENTINEL = Any()

/**
 * Returns a resolver that tries Kotlin's [resolver] for [owner] first. It falls back to this
 * factory's file resolver, which it only creates when [resolver] can't resolve a type.
 *
 * Kotlin's [resolver] is only valid during the current generation callback, so don't cache the
 * returned resolver. A null [resolver] returns the factory's resolver for [owner].
 */
internal fun MetroFirTypeResolver.Factory.forOwner(
  owner: FirClassLikeSymbol<*>,
  resolver: CompatTypeResolver?,
): MetroFirTypeResolver? {
  if (resolver == null) {
    return create(owner)
  }

  return OwnerTypeResolver(owner, resolver, this)
}

private class OwnerTypeResolver(
  private val owner: FirClassLikeSymbol<*>,
  private val resolver: CompatTypeResolver,
  private val factory: MetroFirTypeResolver.Factory,
) : MetroFirTypeResolver {
  override fun resolveType(typeRef: FirTypeRef): ConeKotlinType {
    val type = typeRef.resolveInOwnerOrError(resolver)?.coneType
    if (type != null && type !is ConeErrorType) {
      return type
    }

    val fileResolver = factory.create(owner)
    if (fileResolver != null) {
      return fileResolver.resolveType(typeRef)
    }

    if (type != null) {
      return type
    }

    return ConeErrorType(
      ConeSimpleDiagnostic("No resolver for this type in ${owner.classId}", DiagnosticKind.Other),
    )
  }
}

/**
 * Resolves this type ref with Kotlin's owner [resolver]. Returns null if it can't be resolved or
 * resolves to an error type.
 */
internal fun FirTypeRef.resolveInOwner(resolver: CompatTypeResolver?): FirResolvedTypeRef? =
  resolveInOwnerOrError(resolver)?.takeUnless { it.coneType is ConeErrorType }

/** Resolves like [resolveInOwner] and keeps Kotlin's error types. */
private fun FirTypeRef.resolveInOwnerOrError(resolver: CompatTypeResolver?): FirResolvedTypeRef? {
  if (this is FirResolvedTypeRef) {
    return this
  }

  if (this !is FirUserTypeRef || resolver == null) {
    return null
  }

  return resolver.resolveUserType(this)
}
