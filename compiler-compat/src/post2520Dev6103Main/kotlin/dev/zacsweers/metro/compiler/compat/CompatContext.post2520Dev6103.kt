// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.fir.extensions.FirSupertypeGenerationExtension.TypeResolveService
import org.jetbrains.kotlin.fir.extensions.PluginTypeResolver
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirUserTypeRef

@Suppress("DEPRECATION")
public actual fun TypeResolveService.asPluginResolver(): PluginTypeResolver =
  this as? PluginTypeResolver ?: PluginTypeResolverAdaptor(this)

@Suppress("DEPRECATION")
private class PluginTypeResolverAdaptor(
  private val typeResolver: TypeResolveService,
) : PluginTypeResolver {
  override fun resolveUserType(type: FirUserTypeRef): FirResolvedTypeRef =
    typeResolver.resolveUserType(type)
}
