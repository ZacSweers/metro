// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.symbols.Symbols
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationParent
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.visitors.IrVisitor

/**
 * Records the outer member containing each graph intrinsic. Lowering that member after local
 * generation restores the scopes of nested lambdas, local classes and initializers.
 */
internal class GraphIntrinsicCalls(symbols: Symbols, private val headerMode: Boolean) :
  IrVisitor<Unit, Unit>() {
  private val intrinsics by irLazy {
    setOf(
      symbols.metroCreateGraph,
      symbols.metroCreateGraphFactory,
      symbols.metroCreateDynamicGraph,
      symbols.metroCreateDynamicGraphFactory,
      symbols.asContribution,
    )
  }
  private val owners = linkedSetOf<IrDeclaration>()
  private val inlineOwners = linkedSetOf<IrDeclaration>()
  private var found = false

  fun collect(member: IrDeclaration) {
    // Kotlin can omit the non-inline accessor and the initializer from a header.
    if (member is IrProperty) {
      member.backingField?.let(::collect)
      member.getter?.let(::collect)
      member.setter?.let(::collect)
      return
    }

    val isInline = member is IrFunction && member.isInline
    if (headerMode && !isInline) {
      return
    }

    found = false
    member.acceptChildren(this, Unit)
    if (found) {
      record(member, isInline)
    }
  }

  private fun record(member: IrDeclaration, isInline: Boolean) {
    if (isInline) {
      inlineOwners += member
    } else if (!headerMode) {
      owners += member
    }
  }

  override fun visitElement(element: IrElement, data: Unit) {
    if (!found) {
      element.acceptChildren(this, data)
    }
  }

  override fun visitCall(expression: IrCall, data: Unit) {
    if (found) {
      return
    }

    if (expression.symbol in intrinsics) {
      found = true
      return
    }

    expression.acceptChildren(this, data)
  }

  /** Factory helpers and compatibility bridges can copy a default before its source is lowered. */
  fun copiedDefault(source: IrDeclarationParent, target: IrDeclarationParent) {
    if (source !is IrFunction || target !is IrFunction) {
      return
    }

    if (source in owners || source in inlineOwners) {
      record(target, target.isInline)
    }
  }

  fun lowerEach(lower: (IrDeclaration, Boolean) -> Unit) {
    // The first call determines a shared dynamic graph's owner and constructor parameter order.
    // Inline calls must make the same choice when Kotlin omits other bodies from a header.
    inlineOwners.forEach { lower(it, true) }
    inlineOwners.clear()
    owners.forEach { lower(it, false) }
    owners.clear()
  }
}
