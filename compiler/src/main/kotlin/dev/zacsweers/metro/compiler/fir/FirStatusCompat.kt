// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.compat.CompatContext
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclaration
import org.jetbrains.kotlin.fir.declarations.FirClassLikeDeclaration
import org.jetbrains.kotlin.fir.declarations.FirMemberDeclaration
import org.jetbrains.kotlin.fir.declarations.utils.effectiveVisibility as nativeEffectiveVisibility
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol

// Some Kotlin status utilities inline the version-specific rawStatus getter into their callers.
private val statusCompat by lazy { CompatContext.create() }

internal val FirClassLikeSymbol<*>.isCompanion: Boolean
  get() = with(statusCompat) { isCompanionCompat }

internal val FirClassLikeSymbol<*>.rawStatusCompat
  get() = with(statusCompat) { rawClassStatusCompat }

internal val FirCallableSymbol<*>.rawStatusCompat
  get() = with(statusCompat) { rawCallableStatusCompat }

internal val FirCallableSymbol<*>.rawOverride
  get() = with(statusCompat) { isRawOverrideCompat }

internal val FirCallableSymbol<*>.resolvedCallableStatus
  get() = with(statusCompat) { resolvedStatusCompat }

internal val FirClassLikeSymbol<*>.visibility
  get() = rawStatusCompat.visibility

internal val FirCallableSymbol<*>.visibility
  get() = resolvedCallableStatus.visibility

internal val FirMemberDeclaration.visibility
  get() = status.visibility

internal val FirClassLikeSymbol<*>.modality
  get() = with(statusCompat) { modalityCompat }

internal val FirMemberDeclaration.modality
  get() = status.modality

internal val FirClassLikeSymbol<*>.effectiveVisibility
  get() = with(statusCompat) { effectiveVisibilityCompat }

internal val FirMemberDeclaration.effectiveVisibility
  get() = nativeEffectiveVisibility

internal val FirClassLikeSymbol<*>.isInner
  get() = with(statusCompat) { isInnerCompat }

internal val FirClassLikeDeclaration.isInner
  get() = symbol.isInner

internal val FirCallableSymbol<*>.isOverride
  get() = with(statusCompat) { isOverrideCompat }

internal val FirCallableDeclaration.isOverride
  get() = symbol.rawOverride

internal val FirCallableSymbol<*>.isSuspend
  get() = with(statusCompat) { isRawSuspendCompat }

internal val FirCallableDeclaration.isSuspend
  get() = symbol.isSuspend

internal val FirCallableSymbol<*>.isLateInit
  get() = with(statusCompat) { isLateInitCompat }

internal val FirCallableDeclaration.isInline
  get() = with(statusCompat) { symbol.isInlineCompat }

internal val FirCallableDeclaration.isConst
  get() = with(statusCompat) { symbol.isConstCompat }

internal val FirCallableSymbol<*>.isAbstract
  get() = resolvedCallableStatus.modality == Modality.ABSTRACT

internal val FirCallableSymbol<*>.isOpen
  get() = resolvedCallableStatus.modality == Modality.OPEN

internal val FirClassLikeSymbol<*>.isFinal
  get() = modality == Modality.FINAL

internal val FirMemberDeclaration.isAbstract
  get() = modality == Modality.ABSTRACT

internal val FirMemberDeclaration.isFinal
  get() = modality == Modality.FINAL
