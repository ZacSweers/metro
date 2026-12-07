// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import org.jetbrains.kotlin.fir.extensions.PluginTypeResolver
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirUserTypeRef

actual fun CompatTypeResolver(
  resolveUserType: (FirUserTypeRef) -> FirResolvedTypeRef,
): PluginTypeResolver =
  object : PluginTypeResolver() {
    override fun resolveUserType(type: FirUserTypeRef) = resolveUserType.invoke(type)
  }
