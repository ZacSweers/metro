// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.fir.extensions.FirSupertypeGenerationExtension
import org.jetbrains.kotlin.fir.extensions.PluginTypeResolver

@Suppress("DEPRECATION")
public actual fun FirSupertypeGenerationExtension.TypeResolveService.asPluginResolver():
  PluginTypeResolver = this
