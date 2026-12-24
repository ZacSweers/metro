// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrTypeKey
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
  private val factoryParameterCount: (IrBinding) -> Int?,
  private val requiresProviderGetter: (IrContextualTypeKey) -> Boolean,
) {
  /** The caller pays for each inlined occurrence. */
  private class Expression(val depth: Int, val size: Int, val target: IrBinding)

  // After a split, aim for about 2 KiB per helper so R8 has room to inline constructors.
  private val helperSize = (maxInlineBindingSize / 3).coerceAtLeast(1)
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

    // A cycle placeholder can sort before an input that its delegate will need.
    for (property in propertyByKey.values) {
      property.expressionSize = measure(property.binding).size
    }
  }

  /** Factories receive providers. Reading a scalar from one also needs a call and a cast. */
  private fun argumentCost(binding: IrBinding): Int {
    factoryArgumentCount(binding)?.let {
      return it
    }

    var cost = binding.dependencies.size
    for (dependency in binding.dependencies) {
      if (dependency.requiresProviderInstance) {
        continue
      }

      val property = propertyFor(dependency.typeKey) ?: continue
      // Bound instances have a separate field for the scalar.
      if (property.isProviderType && property.binding !is IrBinding.BoundInstance) {
        cost++
      }
    }

    return cost
  }

  /** Two stored provider reads take about eight bytes. Inline factories need a full call. */
  private fun factoryArgumentCount(binding: IrBinding): Int? {
    val count = factoryParameterCount(binding) ?: return null
    if (count < 2 || binding.dependencies.any { propertyFor(it.typeKey) == null }) {
      return count
    }

    return (count + 1) / 2
  }

  /** An alias can read its target's provider even when it has no property of its own. */
  private fun propertyFor(key: IrTypeKey): CollectedProperty? =
    when (inline[key]?.target) {
      null -> propertyByKey[key]
      is IrBinding.Alias -> propertyByKey[graph.findAliasTarget(key)?.typeKey]
      else -> null
    }

  /** Count calls in evaluation order. An alias or wrapper forwards its child's cost and target. */
  private fun measure(binding: IrBinding, limit: Int = maxInlineBindingSize): Expression {
    if (binding is IrBinding.Alias || binding is IrBinding.CustomWrapper) {
      val child = inline[binding.dependencies.single().typeKey]
      if (child == null) {
        return Expression(1, 1, binding)
      }

      return Expression(child.depth + 1, child.size, child.target)
    }

    val canSplit = binding.canUseGetter()

    // Reserve the argument reads before deciding which children fit in this method.
    var size =
      if (canSplit) {
        callSize + argumentCost(binding)
      } else {
        1
      }
    var depth = 1

    for (dependency in binding.dependencies) {
      val childKey = dependency.typeKey
      val child = inline[childKey] ?: continue
      val extra = child.size - 1

      val exceedsLimit = extra > 0 && extra > limit - size
      if (canSplit && exceedsLimit) {
        if (limit > helperSize) {
          return split(binding)
        }

        addGetter(child.target)
        inline.remove(child.target.typeKey)
        inline.remove(childKey)
        continue
      }

      if (canSplit) {
        size = (size + extra).coerceAtMost(limit)
      }

      depth = maxOf(depth, child.depth + 1)
    }

    return Expression(depth, size, binding)
  }

  /** Revisit only oversized inline children. Their smaller descendants already fit a helper. */
  private fun split(binding: IrBinding): Expression {
    val affected = mutableListOf(binding)
    var next = 0
    while (next < affected.size) {
      val dependencies = affected[next++].dependencies
      for (dependency in dependencies.asReversed()) {
        val child = inline[dependency.typeKey] ?: continue
        if (child.size > helperSize) {
          affected.add(graph.requireBinding(dependency))
        }
      }
    }

    // Measure dependencies first. The smaller limit prevents another split pass.
    for (index in affected.lastIndex downTo 1) {
      val child = affected[index]
      inline[child.typeKey] = measure(child, helperSize)
    }

    return measure(binding, helperSize)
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

/**
 * Budget about 6 KiB per method. One unit covers a direct constructor call (7 JVM bytes) or a field
 * read (4 bytes). A scalar provider read costs two units for about 12 bytes.
 */
internal val MetroOptions.maxInlineBindingSize: Int
  get() = (768 * functionChunkingFactor).toInt().coerceAtLeast(1)

/** Each expression costs at least one unit. Cap the stride to avoid overflow from unused IDs. */
internal val MetroOptions.bindingChunkSize: Int
  get() = minOf(statementsPerInitFun, maxInlineBindingSize)
