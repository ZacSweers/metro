// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.backend.common.extensions.IrGeneratedDeclarationsRegistrar

/**
 * Compat wrapper around the real [IrGeneratedDeclarationsRegistrar] with compat for the
 * IrAnnotation migration
 */
public typealias IrGeneratedDeclarationsRegistrarCompat = IrGeneratedDeclarationsRegistrar
