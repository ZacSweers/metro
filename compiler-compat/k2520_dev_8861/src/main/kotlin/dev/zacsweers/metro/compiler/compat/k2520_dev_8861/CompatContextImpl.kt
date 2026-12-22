// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat.k2520_dev_8861

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.k2520_dev_7612.CompatContextImpl as DelegateType
import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.extensions.CompanionObjectGenerationContext
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.resolve.SupertypeSupplier
import org.jetbrains.kotlin.fir.resolve.TypeResolutionConfiguration
import org.jetbrains.kotlin.fir.resolve.typeResolver
import org.jetbrains.kotlin.fir.scopes.FirScope
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.FirTypeRef
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classifierOrNull
import org.jetbrains.kotlin.ir.util.copyParametersFrom
import org.jetbrains.kotlin.ir.util.copyTo

/**
 * Kotlin added shared companions and changed the signatures of FIR type resolution and IR copies.
 * The calls that look identical to earlier adapters need to link against this compiler version.
 */
public class CompatContextImpl : CompatContext by DelegateType() {
  override val supportsSharedCompanions: Boolean = true

  override fun sharedCompanionGenerator(
    key: GeneratedDeclarationKey,
    needsCompanion: (FirSession, FirRegularClassSymbol) -> Boolean,
  ): FirDeclarationGenerationExtension.Factory {
    return FirDeclarationGenerationExtension.Factory { session ->
      object : FirDeclarationGenerationExtension(session) {
        override fun needsCompanionObject(
          classSymbol: FirRegularClassSymbol,
          context: CompanionObjectGenerationContext,
        ): GeneratedDeclarationKey? {
          return if (needsCompanion(session, classSymbol)) {
            key
          } else {
            null
          }
        }
      }
    }
  }

  override val FirDeclarationOrigin.sharedCompanionKeys: Set<GeneratedDeclarationKey>
    get() = (this as? FirDeclarationOrigin.Plugin.SharedCompanion)?.keys.orEmpty()

  override fun IrFunction.copyParametersFromCompat(
    source: IrFunction,
    substitution: Map<IrTypeParameterSymbol, IrType>,
  ) {
    if (substitution.isEmpty()) {
      copyParametersFrom(source)
    } else {
      val parameters =
        substitution.entries.associate { (original, copied) ->
          original.owner to (copied.classifierOrNull as IrTypeParameterSymbol).owner
        }
      copyParametersFrom(source, parameters)
    }
  }

  override fun IrValueParameter.copyToCompat(owner: IrFunction, type: IrType?): IrValueParameter {
    return if (type == null) {
      copyTo(owner)
    } else {
      copyTo(owner, type = type)
    }
  }

  override fun createTypeResolutionConfigurationCompat(
    scopes: Iterable<FirScope>,
    useSiteFile: FirFile?,
  ): TypeResolutionConfiguration =
    TypeResolutionConfiguration(scopes, emptyList(), useSiteFile = useSiteFile)

  override fun resolveTypeCompat(
    session: FirSession,
    typeRef: FirTypeRef,
    configuration: TypeResolutionConfiguration,
  ): ConeKotlinType {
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

  public class Factory : CompatContext.Factory {
    override val minVersion: String = "2.5.20-dev-8861"

    override fun create(): CompatContext = CompatContextImpl()
  }
}
