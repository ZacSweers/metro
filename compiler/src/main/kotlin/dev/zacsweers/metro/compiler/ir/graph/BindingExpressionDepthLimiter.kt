// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.canonicalize
import dev.zacsweers.metro.compiler.ir.graph.BindingPropertyCollector.CollectedProperty

/**
 * Limits the depth and size of binding expressions with graph getters.
 *
 * Walks the graph without recursion. Getters keep unscoped bindings fresh. The depth limit protects
 * recursive expression generation and the IR tree. The size limit also catches shallow trees that
 * can overflow a JVM method.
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
  private val maxInlineBindingSize: Int,
  private val callSize: Int,
  private val emitsDirectCall: (IrContextualTypeKey) -> Boolean,
  private val requiresProviderGetter: (IrContextualTypeKey) -> Boolean,
) {
  /** The caller pays for each inlined occurrence. */
  private class Expression(
    val depth: Int,
    val size: Int,
    val target: IrBinding,
    /** Size getters can sit below an alias or another inline call. */
    val hasSizeGetter: Boolean = false,
  )

  // Existing properties stop expansion. New getters are removed from the inline costs below.
  private val propertyByKey = properties.values.associateBy { it.contextualTypeKey.typeKey }
  private val inline = HashMap<IrTypeKey, Expression>(sortedKeys.size)

  /** Property reads stop expansion. Size the property bodies once all inline costs are known. */
  fun limitDepth() {
    for (key in sortedKeys) {
      if (key !in reachableKeys || key in propertyByKey) {
        continue
      }

      val binding = graph.findBinding(key) ?: continue
      val expression = measure(binding)
      if (expression.depth >= maxInlineBindingDepth && binding.canUseGetter()) {
        addGetter(binding)
      } else {
        inline[key] = expression
      }
    }

    // Size existing typed getters after their inline dependencies. Fields belong to initializers.
    for (property in propertyByKey.values) {
      if (property.propertyKind == PropertyKind.GETTER && !property.isProviderType) {
        measure(property.binding)
      }
    }
  }

  /** An alias can read its target's provider even when it has no property of its own. */
  private fun propertyFor(
    dependency: IrContextualTypeKey,
    child: Expression?,
  ): CollectedProperty? {
    val key = dependency.typeKey
    val target =
      when (child?.target) {
        null -> key
        is IrBinding.Alias -> graph.findAliasTarget(key)?.typeKey ?: return null
        else -> return null
      }

    val property = propertyByKey[target] ?: return null
    val binding = property.binding
    if (binding !is IrBinding.Multibinding || binding.isSet) {
      return property
    }

    // A map of values and a map of providers can share a type key but use different storage.
    return context(graph) {
      val map =
        if (key == target) {
          dependency
        } else {
          dependency.withIrTypeKey(target)
        }
      properties[map.canonicalize()]
    }
  }

  /** Count calls in evaluation order. An alias or wrapper forwards its child's cost and target. */
  private fun measure(binding: IrBinding): Expression {
    if (binding is IrBinding.Alias || binding is IrBinding.CustomWrapper) {
      val child = inline[binding.dependencies.single().typeKey]
      if (child == null) {
        return Expression(1, 1, binding)
      }

      return Expression(child.depth + 1, child.size, child.target, child.hasSizeGetter)
    }

    // Factory-only inputs are provider handles. Preserve their existing depth limit.
    val canSplit = binding.canUseGetter() && emitsDirectCall(binding.contextualTypeKey)

    var size = 1
    var splitSiblings = false
    if (canSplit) {
      // Check the whole call while reserving reads so early arguments can split with later ones.
      size = callSize + binding.dependencies.size
      var inlineCost = 0L
      for (dependency in binding.dependencies) {
        val child = inline[dependency.typeKey]
        if (child != null) {
          inlineCost += child.size - 1
          splitSiblings = splitSiblings || child.hasSizeGetter
        }

        if (dependency.requiresProviderInstance) {
          continue
        }

        val property = propertyFor(dependency, child) ?: continue
        // Bound instances have a separate field and avoid the provider call and cast.
        if (property.isProviderType && property.binding !is IrBinding.BoundInstance) {
          size++
        }
      }

      splitSiblings = splitSiblings || size + inlineCost > maxInlineBindingSize
    }

    var depth = 1
    var hasSizeGetter = false

    for (dependency in binding.dependencies) {
      val childKey = dependency.typeKey
      val child = inline[childKey] ?: continue
      val extra = child.size - 1

      // The reserved read covers this argument if the subtree needs a getter.
      val exceedsLimit = extra > 0 && extra > maxInlineBindingSize - size

      // The quarter is a heuristic. Four such extra costs alone exceed the limit.
      val largeSibling = !child.hasSizeGetter && extra > maxInlineBindingSize / 4
      val needsGetter = exceedsLimit || (splitSiblings && largeSibling)
      if (canSplit && needsGetter) {
        hasSizeGetter = true
        addGetter(child.target)
        inline.remove(child.target.typeKey)
        inline.remove(childKey)
        continue
      }

      if (canSplit) {
        size += extra
      }

      hasSizeGetter = hasSizeGetter || child.hasSizeGetter
      depth = maxOf(depth, child.depth + 1)
    }

    return Expression(depth, size, binding, hasSizeGetter)
  }

  /** Factory paths and suspend calls need a provider so the getter can stay synchronous. */
  private fun addGetter(binding: IrBinding) {
    val contextKey = binding.contextualTypeKey
    val isSuspendBinding = binding.isSuspend || graph.isTransitivelySuspend(binding.typeKey)
    properties[contextKey] =
      CollectedProperty(
        binding = binding,
        propertyKind = PropertyKind.GETTER,
        contextualTypeKey = contextKey,
        isProviderType = isSuspendBinding || requiresProviderGetter(contextKey),
      )
  }

  /** Only ordinary constructor and provided bindings can use a limiting getter. */
  private fun IrBinding.canUseGetter(): Boolean {
    return when (this) {
      is IrBinding.ConstructorInjected -> !isAssisted
      is IrBinding.Provided -> true
      else -> false
    }
  }
}
