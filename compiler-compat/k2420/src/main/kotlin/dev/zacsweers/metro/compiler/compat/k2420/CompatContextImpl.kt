// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat.k2420

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.IrGeneratedDeclarationsRegistrarCompat
import dev.zacsweers.metro.compiler.compat.k2420_dev_6138.CompatContextImpl as DelegateType
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.fir.expressions.FirResolvedQualifier
import org.jetbrains.kotlin.fir.expressions.builder.buildResolvedQualifier
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.expressions.IrAnnotation
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.util.CustomKotlinLikeDumpStrategy
import org.jetbrains.kotlin.ir.util.KotlinLikeDumpOptions
import org.jetbrains.kotlin.ir.util.dumpKotlinLike
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

public class CompatContextImpl : CompatContext by DelegateType() {
  override fun createIrGeneratedDeclarationsRegistrar(
    pluginContext: IrPluginContext,
  ): IrGeneratedDeclarationsRegistrarCompat {
    return RegisterPropertyIrGeneratedDeclarationsRegistrarCompat(
      pluginContext.metadataDeclarationRegistrar,
    )
  }

  override fun buildResolvedQualifierCompat(
    classId: ClassId,
    classSymbol: FirClassLikeSymbol<*>,
    classType: ConeKotlinType,
  ): FirResolvedQualifier {
    return buildResolvedQualifier {
      packageFqName = classId.packageFqName
      relativeClassFqName = classId.relativeClassName
      qualifierSymbol = classSymbol
      resolvedToCompanionObject = false
      explicitParent = buildResolvedQualifier {
        packageFqName = classId.packageFqName
        resolvedToCompanionObject = false
      }
      coneTypeOrNull = classType
    }
  }

  override fun IrConstructorCall.getAnnotationArgumentCompat(name: Name): IrExpression? {
    return (this as IrAnnotation).argumentMapping[name]
  }

  /**
   * Uses Kotlin's own dumper. Kotlin 2.4.20 is the first release where it prints static functions
   * and properties as `companion`. Older compilers stay on Metro's fork, which prints the same.
   */
  override fun IrElement.dumpKotlinLikeCompat(
    options: KotlinLikeDumpOptions,
    classNameTransformer: (context: IrDeclaration?, declaration: IrDeclarationWithName) -> String,
  ): String {
    val customDumpStrategy = options.customDumpStrategy
    return dumpKotlinLike(
      options =
        options.copy(
          customDumpStrategy =
            object : CustomKotlinLikeDumpStrategy by customDumpStrategy {
              override fun nameOf(
                container: IrDeclaration?,
                declaration: IrDeclarationWithName,
              ): String {
                return classNameTransformer(container, declaration)
              }
            },
        ),
    )
  }

  public class Factory : CompatContext.Factory {
    override val minVersion: String = "2.4.20"

    override fun create(): CompatContext = CompatContextImpl()
  }
}
