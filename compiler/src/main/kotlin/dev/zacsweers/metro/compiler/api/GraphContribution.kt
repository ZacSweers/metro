// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api

import dev.zacsweers.metro.compiler.api.fir.MetroContributions
import org.jetbrains.kotlin.name.ClassId

/**
 * A contribution to graphs in one scope. Set [targetGraph] to limit it to a single graph. Excluding
 * [originClassId] removes this contribution and its [replaces] rules.
 */
public sealed interface GraphContribution {
  public val classId: ClassId
  public val originClassId: ClassId
  public val replaces: List<ClassId>
  public val targetGraph: ClassId?

  /** The graph implements this interface with the given [typeArguments]. */
  public data class Supertype(
    override val classId: ClassId,
    public val typeArguments: List<TypeArgument> = emptyList(),
    override val originClassId: ClassId = classId,
    override val replaces: List<ClassId> = emptyList(),
    override val targetGraph: ClassId? = null,
  ) : GraphContribution

  /** Makes the providers in [classId] available to the graph. */
  public data class BindingContainer(
    override val classId: ClassId,
    override val originClassId: ClassId = classId,
    override val replaces: List<ClassId> = emptyList(),
    override val targetGraph: ClassId? = null,
  ) : GraphContribution

  /**
   * Metro generates a nested contribution interface on [contributingClassId] for [scope]. Its
   * symbol may still be unavailable when FIR resolves the graph's supertypes.
   */
  public data class GeneratedMarker(
    public val contributingClassId: ClassId,
    public val scope: ClassId,
    override val originClassId: ClassId = contributingClassId,
    override val replaces: List<ClassId> = emptyList(),
    override val targetGraph: ClassId? = null,
  ) : GraphContribution {
    override val classId: ClassId =
      MetroContributions.metroContributionClassId(contributingClassId, scope)
  }
}

/** A type argument of a contributed interface. Each nested argument has its own nullability. */
public sealed interface TypeArgument {
  public val isNullable: Boolean

  public data class ClassType(
    public val classId: ClassId,
    public val typeArguments: List<TypeArgument> = emptyList(),
    override val isNullable: Boolean = false,
  ) : TypeArgument

  /**
   * A type parameter of the receiving graph by zero-based [index]. For `Graph<K, V>`,
   * `GraphParameter(1)` means `V`. Metro substitutes a concrete argument when a factory fixes it.
   */
  public data class GraphParameter(
    public val index: Int,
    override val isNullable: Boolean = false,
  ) : TypeArgument {
    init {
      require(index >= 0) { "Graph type parameter index must be non-negative: $index" }
    }
  }
}
