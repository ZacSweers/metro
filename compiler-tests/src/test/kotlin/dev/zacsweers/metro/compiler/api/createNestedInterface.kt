// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api

import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.plugin.createNestedClass
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.name.Name

/**
 * Creates a public nested interface named [name] in [owner] and puts [annotations] on it. It uses
 * Kotlin's plugin API, so the test extensions don't build version-specific FIR statuses.
 */
internal fun FirDeclarationGenerationExtension.createNestedInterface(
  owner: FirClassSymbol<*>,
  name: Name,
  key: GeneratedDeclarationKey,
  vararg annotations: FirAnnotation,
) =
  createNestedClass(owner, name, key, classKind = ClassKind.INTERFACE) {
      visibility = Visibilities.Public
      modality = Modality.ABSTRACT
    }
    .apply { replaceAnnotations(annotations.toList()) }
