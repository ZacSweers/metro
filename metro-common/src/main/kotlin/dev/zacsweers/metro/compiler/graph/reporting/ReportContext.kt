// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.reporting

import dev.zacsweers.metro.gradle.analysis.BindingMetadata
import dev.zacsweers.metro.gradle.analysis.GraphMetadata
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement

/** One graph report linked to its direct parent and children in this compilation. */
internal class ReportContext(val report: GraphMetadata) {
  val extensionType = report.extensionClassId?.let(::GraphExtensionType)

  /** The user-declared FQ name. Root graph reports use it as their graph name. */
  val userName: String = extensionType?.fqName ?: report.graph

  // Selecting one extension usually leaves most of the compilation's reports untouched.
  val bindings: Map<String, BindingMetadata> by lazy { report.bindings.associateBy { it.key } }

  val typeParameters: List<ExtensionTypeParameter> by lazy {
    report.extensionTypeParameters
      ?.let { Json.decodeFromJsonElement<List<ExtensionTypeParameter>>(it) }
      .orEmpty()
  }

  var parent: ReportContext? = null
  val children = mutableListOf<ReportContext>()

  /** Reports can identify a graph by its user name, report name or key. */
  val names: Set<String> = setOf(userName, report.graph, report.key)

  /**
   * Match the nearest ancestor whether the report uses its declared name, generated name or key.
   */
  fun ancestor(name: String): ReportContext? = ancestors.firstOrNull { name in it.names }

  /** Reports in breadth-first order, including this graph. */
  fun subtree(): Sequence<ReportContext> = sequence {
    val pending = ArrayDeque<ReportContext>()
    val seen = mutableSetOf<ReportContext>()
    pending.add(this@ReportContext)

    while (pending.isNotEmpty()) {
      val next = pending.removeFirst()
      if (seen.add(next)) {
        yield(next)
        pending.addAll(next.children)
      }
    }
  }

  /** Ancestors from the parent upward. Stop if a malformed report contains a cycle. */
  val ancestors: List<ReportContext> by lazy {
    val seen = mutableSetOf(this)
    generateSequence(parent) { it.parent }.takeWhile(seen::add).toList()
  }
}

/** Sorts owners by distance from the nearest target report, then by name. */
internal fun List<ReportContext>.ownerOrder(): Comparator<String> {
  val depths = mutableMapOf<String, Int>()

  for (report in this) {
    report.ancestors.forEachIndexed { depth, ancestor ->
      for (name in ancestor.names) {
        depths[name] = minOf(depths[name] ?: Int.MAX_VALUE, depth)
      }
    }
  }

  return compareBy<String>({ depths[it] ?: Int.MAX_VALUE }, { it })
}
