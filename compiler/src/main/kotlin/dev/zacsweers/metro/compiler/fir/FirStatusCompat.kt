// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclaration
import org.jetbrains.kotlin.fir.declarations.FirClassLikeDeclaration
import org.jetbrains.kotlin.fir.declarations.FirMemberDeclaration
import org.jetbrains.kotlin.fir.declarations.utils.effectiveVisibility as nativeEffectiveVisibility
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol

// Some Kotlin status utilities inline the version-specific rawStatus getter into their callers.
internal val FirClassLikeSymbol<*>.isCompanion: Boolean
  get() = with(firCompatContext) { isCompanionCompat }

internal val FirClassLikeSymbol<*>.rawStatusCompat
  get() = with(firCompatContext) { rawClassStatusCompat }

internal val FirCallableSymbol<*>.rawStatusCompat
  get() = with(firCompatContext) { rawCallableStatusCompat }

internal val FirCallableSymbol<*>.rawOverride
  get() = with(firCompatContext) { isRawOverrideCompat }

internal val FirCallableSymbol<*>.resolvedCallableStatus
  get() = with(firCompatContext) { resolvedStatusCompat }

internal val FirClassLikeSymbol<*>.visibility
  get() = rawStatusCompat.visibility

internal val FirCallableSymbol<*>.visibility
  get() = resolvedCallableStatus.visibility

internal val FirMemberDeclaration.visibility
  get() = status.visibility

internal val FirClassLikeSymbol<*>.modality
  get() = with(firCompatContext) { modalityCompat }

internal val FirMemberDeclaration.modality
  get() = status.modality

internal val FirClassLikeSymbol<*>.effectiveVisibility
  get() = with(firCompatContext) { effectiveVisibilityCompat }

internal val FirMemberDeclaration.effectiveVisibility
  get() = nativeEffectiveVisibility

internal val FirClassLikeSymbol<*>.isInner
  get() = with(firCompatContext) { isInnerCompat }

internal val FirClassLikeDeclaration.isInner
  get() = symbol.isInner

internal val FirCallableSymbol<*>.isOverride
  get() = with(firCompatContext) { isOverrideCompat }

internal val FirCallableDeclaration.isOverride
  get() = symbol.rawOverride

internal val FirCallableSymbol<*>.isSuspend
  get() = with(firCompatContext) { isRawSuspendCompat }

internal val FirCallableDeclaration.isSuspend
  get() = symbol.isSuspend

internal val FirCallableSymbol<*>.isLateInit
  get() = with(firCompatContext) { isLateInitCompat }

internal val FirCallableDeclaration.isInline
  get() = with(firCompatContext) { symbol.isInlineCompat }

internal val FirCallableDeclaration.isConst
  get() = with(firCompatContext) { symbol.isConstCompat }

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
