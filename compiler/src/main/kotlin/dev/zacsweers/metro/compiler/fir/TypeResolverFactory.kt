// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirFile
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
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.fir.types.FirUserTypeRef
import org.jetbrains.kotlin.fir.types.coneType
import org.jetbrains.kotlin.fir.types.coneTypeOrNull
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.name.ClassId

/**
 * Resolves types in the declaring file's import scope. A contribution can refer to a replacement
 * from another file with different imports. During generation Kotlin can also supply a resolver for
 * the current owner via [forOwner].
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

      // A common source file can belong to another session.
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

      val enclosingClass = functionSymbol.getContainingClassSymbol()
      if (enclosingClass != null) {
        return create(enclosingClass)
      }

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

  /** Contribution class literals can refer to a sibling of any enclosing class. */
  private class ContributionTypeResolver(
    private val owner: ClassId,
    private val lookup: FirSupertypeLookup,
    private val fileResolver: MetroFirTypeResolver,
  ) : MetroFirTypeResolver {
    override fun resolveType(typeRef: FirTypeRef): ConeKotlinType {
      if (typeRef is FirUserTypeRef && typeRef.qualifier.isNotEmpty()) {
        val nested = lookup.enclosingClassifierOrNull(owner, typeRef.qualifier.map { it.name })
        if (nested != null) {
          return nested.constructClassLikeType()
        }
      }

      return fileResolver.resolveType(typeRef)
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

/** A generation resolver is valid only for this callback. Cache just the file resolver. */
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

    // An owner without a source file can still supply Kotlin's original error type.
    return checkNotNull(type) { "No resolver for $typeRef in ${owner.classId}" }
  }
}

internal fun FirTypeRef.resolveInOwner(resolver: CompatTypeResolver?): FirResolvedTypeRef? =
  resolveInOwnerOrError(resolver)?.takeUnless { it.coneType is ConeErrorType }

private fun FirTypeRef.resolveInOwnerOrError(resolver: CompatTypeResolver?): FirResolvedTypeRef? {
  if (this is FirResolvedTypeRef) {
    return this
  }

  if (this !is FirUserTypeRef || resolver == null) {
    return null
  }

  return resolver.resolveUserType(this)
}
