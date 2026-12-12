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

// Metro's versions of Kotlin's status helpers from `org.jetbrains.kotlin.fir.declarations.utils`.
// Kotlin's helpers are inline, so their status calls are compiled into Metro. Kotlin 2.5.20
// changed the return types of the symbol status getters. It also moved the class-only and
// callable-only flags off `FirDeclarationStatus`. Helpers that need those getters or flags read
// them through the compat context. The other helpers read a declaration's `status` directly. They
// use only members that exist on every supported compiler.
//
// `rawStatusCompat` and `resolvedCallableStatus` return a plain `FirDeclarationStatus`. Read only
// members that it has in Kotlin 2.5.20 from them, like `visibility`, `modality`, `isExpect`, and
// `isActual`.
//
// Use these for symbols and declarations. Don't import Kotlin's helpers with the same names.

internal val FirClassLikeSymbol<*>.isCompanion: Boolean
  get() = with(firCompatContext) { isCompanionCompat }

internal val FirClassLikeSymbol<*>.rawStatusCompat
  get() = with(firCompatContext) { rawClassStatusCompat }

internal val FirCallableSymbol<*>.rawStatusCompat
  get() = with(firCompatContext) { rawCallableStatusCompat }

/** Reads `isOverride` from the raw status, which is available before status resolution. */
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

internal val FirMemberDeclaration.isFinal: Boolean
  get() {
    // Like Kotlin's helper, a member with unspecified modality is final.
    val modality = status.modality ?: return true
    return modality == Modality.FINAL
  }
