// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api

import dev.zacsweers.metro.compiler.compat.CompatContext
import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.NestedClassGenerationContext
import org.jetbrains.kotlin.fir.plugin.createNestedClass
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.name.Name

/** Requests a companion independently of Metro and contributes a nested marker to it. */
internal class SharedCompanionTestRegistrar(private val compat: CompatContext) :
  FirExtensionRegistrar() {
  private object Key : GeneratedDeclarationKey()

  private val marker = Name.identifier("Marker")

  override fun ExtensionRegistrarContext.configurePlugin() {
    val request =
      compat.sharedCompanionGenerator(Key) { _, symbol ->
        symbol.classId.asSingleFqName().asString() == "test.SharedGraph"
      } ?: return

    +request
    +{ session: FirSession -> MarkerGenerator(session) }
  }

  private inner class MarkerGenerator(session: FirSession) :
    FirDeclarationGenerationExtension(session) {
    override fun getNestedClassifiersNames(
      classSymbol: FirClassSymbol<*>,
      context: NestedClassGenerationContext,
    ): Set<Name> {
      val keys = with(compat) { classSymbol.origin.sharedCompanionKeys }
      if (Key !in keys) {
        return emptySet()
      }

      check(keys.size == 2) { "Expected both Metro and test plugin keys, found $keys" }
      return setOf(marker)
    }

    override fun generateNestedClassLikeDeclaration(
      owner: FirClassSymbol<*>,
      name: Name,
      context: NestedClassGenerationContext,
    ): FirClassLikeSymbol<*>? {
      if (name != marker) {
        return null
      }

      return createNestedClass(owner, name, Key, classKind = ClassKind.INTERFACE) {
          modality = Modality.ABSTRACT
        }
        .symbol
    }
  }
}
