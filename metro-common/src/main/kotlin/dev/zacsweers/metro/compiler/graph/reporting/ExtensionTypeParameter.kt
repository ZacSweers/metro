// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.reporting

import dev.zacsweers.metro.compiler.graph.identity.ProjectionVariance
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity
import kotlinx.serialization.Serializable

/** For `Parent<T>` creating `Child<out X>` as `Child<T>`, [name] is X and [argument] is T. */
@Serializable
public data class ExtensionTypeParameter(
  val name: String,
  val variance: ProjectionVariance,
  val bounds: List<TypeIdentity>,
  /** Only a direct type parameter argument can be renamed back to [name] in a binding key. */
  val argument: TypeIdentity.TypeParameter?,
)
