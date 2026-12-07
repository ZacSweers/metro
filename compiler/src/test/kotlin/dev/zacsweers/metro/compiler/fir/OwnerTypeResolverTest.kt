// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.compat.CompatContext
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import org.jetbrains.kotlin.fir.diagnostics.ConeSimpleDiagnostic
import org.jetbrains.kotlin.fir.diagnostics.DiagnosticKind
import org.jetbrains.kotlin.fir.extensions.PluginTypeResolver
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.toFirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.ConeErrorType
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirUserTypeRef
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.fir.types.impl.FirImplicitTypeRefImplWithoutSource
import org.jetbrains.kotlin.name.StandardClassIds
import org.junit.Test

class OwnerTypeResolverTest {
  private val owner = FirRegularClassSymbol(StandardClassIds.Any)
  private val files = MissingFileFactory()

  @Test
  fun resolvedTypesDoNotRequireAFile() {
    val type = StandardClassIds.String.constructClassLikeType()
    val resolver =
      assertNotNull(files.forOwner(owner, CompatTypeResolver { error("Already resolved") }))

    assertSame(type, resolver.resolveType(type.toFirResolvedTypeRef()))
    assertEquals(0, files.lookups)
  }

  @Test
  fun missingFilePreservesTheErrorType() {
    val type = ConeErrorType(ConeSimpleDiagnostic("Unknown type", DiagnosticKind.Other))
    val resolver =
      assertNotNull(files.forOwner(owner, CompatTypeResolver { error("Already resolved") }))

    assertSame(type, resolver.resolveType(type.toFirResolvedTypeRef()))
    assertEquals(1, files.lookups)
  }

  @Test
  fun missingFileReturnsAnErrorForAnImplicitType() {
    val resolver =
      assertNotNull(
        files.forOwner(owner, CompatTypeResolver { error("Expected an implicit type") }),
      )

    assertIs<ConeErrorType>(resolver.resolveType(FirImplicitTypeRefImplWithoutSource))
    assertEquals(1, files.lookups)
  }

  @Test
  fun missingFileWithoutAnOwnerResolverReturnsNull() {
    assertNull(files.forOwner(owner, null))
    assertEquals(1, files.lookups)
  }

  private class MissingFileFactory : MetroFirTypeResolver.Factory {
    var lookups = 0

    override fun create(classSymbol: FirClassLikeSymbol<*>): MetroFirTypeResolver? {
      lookups++
      return null
    }

    context(compatContext: CompatContext)
    override fun create(functionSymbol: FirFunctionSymbol<*>): MetroFirTypeResolver? = null
  }
}

expect fun CompatTypeResolver(
  resolveUserType: (FirUserTypeRef) -> FirResolvedTypeRef,
): PluginTypeResolver
