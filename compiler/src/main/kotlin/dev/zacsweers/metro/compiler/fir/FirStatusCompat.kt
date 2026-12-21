// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.fir.FirSession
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

internal fun FirClassLikeSymbol<*>.isCompanion(session: FirSession): Boolean =
  with(session.compatContext) { isCompanionCompat }

internal fun FirClassLikeSymbol<*>.rawStatusCompat(session: FirSession) =
  with(session.compatContext) { rawClassStatusCompat }

internal fun FirCallableSymbol<*>.rawStatusCompat(session: FirSession) =
  with(session.compatContext) { rawCallableStatusCompat }

/** Reads `isOverride` from the raw status, which is available before status resolution. */
internal fun FirCallableSymbol<*>.rawOverride(session: FirSession) =
  with(session.compatContext) { isRawOverrideCompat }

internal fun FirCallableSymbol<*>.resolvedCallableStatus(session: FirSession) =
  with(session.compatContext) { resolvedStatusCompat }

internal fun FirClassLikeSymbol<*>.visibility(session: FirSession) =
  rawStatusCompat(session).visibility

internal fun FirCallableSymbol<*>.visibility(session: FirSession) =
  resolvedCallableStatus(session).visibility

internal val FirMemberDeclaration.visibility
  get() = status.visibility

internal fun FirClassLikeSymbol<*>.modality(session: FirSession) =
  with(session.compatContext) { modalityCompat }

internal val FirMemberDeclaration.modality
  get() = status.modality

internal fun FirClassLikeSymbol<*>.effectiveVisibility(session: FirSession) =
  with(session.compatContext) { effectiveVisibilityCompat }

internal val FirMemberDeclaration.effectiveVisibility
  get() = nativeEffectiveVisibility

internal fun FirClassLikeSymbol<*>.isInner(session: FirSession) =
  with(session.compatContext) { isInnerCompat }

internal fun FirClassLikeDeclaration.isInner(session: FirSession) = symbol.isInner(session)

internal fun FirCallableSymbol<*>.isOverride(session: FirSession) =
  with(session.compatContext) { isOverrideCompat }

internal fun FirCallableDeclaration.isOverride(session: FirSession) = symbol.rawOverride(session)

internal fun FirCallableSymbol<*>.isSuspend(session: FirSession) =
  with(session.compatContext) { isRawSuspendCompat }

internal fun FirCallableDeclaration.isSuspend(session: FirSession) = symbol.isSuspend(session)

internal fun FirCallableSymbol<*>.isLateInit(session: FirSession) =
  with(session.compatContext) { isLateInitCompat }

internal fun FirCallableDeclaration.isInline(session: FirSession) =
  with(session.compatContext) { symbol.isInlineCompat }

internal fun FirCallableDeclaration.isConst(session: FirSession) =
  with(session.compatContext) { symbol.isConstCompat }

internal fun FirCallableSymbol<*>.isAbstract(session: FirSession) =
  resolvedCallableStatus(session).modality == Modality.ABSTRACT

internal fun FirCallableSymbol<*>.isOpen(session: FirSession) =
  resolvedCallableStatus(session).modality == Modality.OPEN

internal fun FirClassLikeSymbol<*>.isFinal(session: FirSession) =
  modality(session) == Modality.FINAL

internal val FirMemberDeclaration.isAbstract
  get() = modality == Modality.ABSTRACT

internal val FirMemberDeclaration.isFinal: Boolean
  get() {
    // Like Kotlin's helper, a member with unspecified modality is final.
    val modality = status.modality ?: return true
    return modality == Modality.FINAL
  }
