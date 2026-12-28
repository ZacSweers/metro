// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.graph.BindingPropertyCollector.CollectedProperty

/**
 * Limits binding expression depth and size by inserting graph getter properties.
 *
 * Walks the graph without recursion to insert getters at the effective limits. Getter properties
 * keep unscoped bindings unscoped while limiting both expression-generation recursion and the depth
 * of generated Kotlin IR.
 *
 * Before
 *
 * ```
 * val root: A get() = A(B(C(D(E()))))
 * ```
 *
 * After
 *
 * ```
 * private val d: D get() = D(E())
 * val root: A get() = A(B(C(d)))
 * ```
 */
internal class BindingExpressionDepthLimiter(
  private val graph: IrBindingGraph,
  private val sortedKeys: List<IrTypeKey>,
  private val reachableKeys: Set<IrTypeKey>,
  private val properties: MutableMap<IrContextualTypeKey, CollectedProperty>,
  private val maxInlineBindingDepth: Int,
  private val maxInlineBindingSize: Int?,
  private val requiresProviderGetter: (IrContextualTypeKey) -> Boolean,
) {
  /** A getter starts a new expression and costs its caller one call. */
  private class InlineExpression(
    val depth: Int,
    val calls: Long,
    val hasSizeGetter: Boolean = false,
  ) {
    /** Keep whole branches together and split nested ones only when they won't fit. */
    fun shouldExtract(limit: Int, remaining: Long): Boolean {
      if (calls <= 1) {
        return false
      }

      // A quarter of the limit is a heuristic to avoid small getters the shrinker tends to inline.
      val wholeBranch = !hasSizeGetter && calls >= limit / 4
      return wholeBranch || calls - 1 > remaining
    }
  }

  private val sizeLimit = maxInlineBindingSize ?: Int.MAX_VALUE
  private val sizeGetter = InlineExpression(0, 1, hasSizeGetter = true)
  private val expressions = HashMap<IrTypeKey, InlineExpression>(sortedKeys.size)

  /** Inserts getters when an expression reaches either limit. */
  fun limitDepth() {
    val existingProperties = properties.values.associateBy { it.contextualTypeKey.typeKey }

    // Dependencies precede their consumers in the existing topological order.
    for (key in sortedKeys) {
      if (key !in reachableKeys) {
        continue
      }

      val property = existingProperties[key]
      if (property != null) {
        // Size the getter body. Its callers already reserve one read.
        if (!property.isProviderType && maxInlineBindingSize != null) {
          measure(property.binding)
        }
        continue
      }

      val binding = graph.findBinding(key) ?: continue
      val expression = measure(binding)
      val oversized = expression.calls > sizeLimit
      val needsGetter = expression.depth >= maxInlineBindingDepth || oversized
      if (needsGetter && binding.canUseGetter()) {
        addGetter(binding)
        if (oversized) {
          expressions[key] = sizeGetter
        }
      } else {
        expressions[key] = expression
      }
    }
  }

  /** Measures the expression left after extracting its argument getters. */
  private fun measure(binding: IrBinding): InlineExpression {
    val checkSize = maxInlineBindingSize != null && binding.canUseGetter()
    val countsCalls = checkSize && !requiresProviderGetter(binding.contextualTypeKey)
    val inlinesArguments = countsCalls || binding is IrBinding.Alias

    // Reserve one call per argument, including field reads and provider handles.
    var calls =
      if (countsCalls) {
        1L + binding.dependencies.size
      } else {
        1L
      }
    val splitBranches = countsCalls && shouldSplit(binding, calls)
    var depth = 1
    var hasSizeGetter = false

    for (dependency in binding.dependencies) {
      val expression = expressions[dependency.typeKey] ?: continue
      val inline = inlinesArguments && !dependency.requiresProviderInstance

      val canSplit = inline && splitBranches
      if (canSplit && expression.shouldExtract(sizeLimit, sizeLimit - calls)) {
        val argument = graph.findAliasTarget(dependency.typeKey)
        if (argument != null) {
          addGetter(argument)
          expressions[argument.typeKey] = sizeGetter
          expressions[dependency.typeKey] = sizeGetter
          hasSizeGetter = true
          continue
        }
      }

      // Aliases forward their target without adding a call.
      if (inline) {
        calls += expression.calls - 1
        hasSizeGetter = hasSizeGetter || expression.hasSizeGetter
      }

      depth = maxOf(depth, expression.depth + 1)
    }

    return InlineExpression(depth, calls, hasSizeGetter)
  }

  /** Checks the whole call before choosing which sibling branches to extract. */
  private fun shouldSplit(binding: IrBinding, baseCalls: Long): Boolean {
    var estimate = baseCalls
    for (dependency in binding.dependencies) {
      val expression = expressions[dependency.typeKey] ?: continue
      if (dependency.requiresProviderInstance) {
        continue
      }

      estimate += expression.calls - 1
      if (estimate > sizeLimit || expression.hasSizeGetter) {
        return true
      }
    }

    return false
  }

  /** Preserves the access type already selected for this binding's callers. */
  private fun addGetter(binding: IrBinding) {
    val contextKey = binding.contextualTypeKey
    val isSuspendBinding = binding.isSuspend || graph.isTransitivelySuspend(binding.typeKey)

    // A suspend depth-limiting getter returns its provider so it never invokes suspend code.
    val needsProviderGetter = isSuspendBinding || requiresProviderGetter(contextKey)
    properties[contextKey] =
      CollectedProperty(
        binding = binding,
        propertyKind = PropertyKind.GETTER,
        contextualTypeKey = contextKey,
        // Factory-only paths need a Provider getter so provider requests find the boundary.
        isProviderType = needsProviderGetter,
      )
  }

  /** Only ordinary constructor and provided bindings can safely use a limiting getter. */
  private fun IrBinding.canUseGetter(): Boolean {
    return when (this) {
      is IrBinding.ConstructorInjected -> !isAssisted
      is IrBinding.Provided -> true
      else -> false
    }
  }
}
