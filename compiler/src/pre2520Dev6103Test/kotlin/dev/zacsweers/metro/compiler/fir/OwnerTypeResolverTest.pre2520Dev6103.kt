// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirUserTypeRef

actual fun CompatTypeResolver(
  resolveUserType: (FirUserTypeRef) -> FirResolvedTypeRef,
): CompatTypeResolver =
  object : CompatTypeResolver() {
    override fun resolveUserType(type: FirUserTypeRef) = resolveUserType.invoke(type)
  }
