// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.reporting

import dev.zacsweers.metro.compiler.graph.identity.TypeKeyIdentity
import dev.zacsweers.metro.graph.ExperimentalMetroGraphApi

/**
 * A `@GraphExtension` type found in graph reports.
 *
 * [classId] uses the ClassId string form, like `com/example/AppGraph.ChildGraph`.
 */
@ExperimentalMetroGraphApi
public data class GraphExtensionType(val classId: String) : Comparable<GraphExtensionType> {
  /** The dotted package name. It's empty for the root package. */
  public val packageName: String =
    classId.substringBeforeLast('/', missingDelimiterValue = "").replace('/', '.')

  /** The class's simple names from the outermost class inward, like `[AppGraph, ChildGraph]`. */
  public val simpleNames: List<String> = classId.substringAfterLast('/').split('.')

  /** The dotted name of the nested class within its package, like `AppGraph.ChildGraph`. */
  public val relativeName: String = simpleNames.joinToString(".")

  /** The dotted fully qualified name, like `com.example.AppGraph.ChildGraph`. */
  public val fqName: String =
    if (packageName.isEmpty()) {
      relativeName
    } else {
      "$packageName.$relativeName"
    }

  override fun compareTo(other: GraphExtensionType): Int = fqName.compareTo(other.fqName)

  override fun toString(): String = fqName
}

/** The result of looking up a user-supplied extension name. */
@ExperimentalMetroGraphApi
public sealed interface GraphExtensionLookup {
  public data class Found(val extension: GraphExtensionType) : GraphExtensionLookup

  /** More than one extension matches the name. [candidates] are sorted by FQ name. */
  public data class Ambiguous(val candidates: List<GraphExtensionType>) : GraphExtensionLookup

  /** No extension matches. [available] lists every known extension, sorted by FQ name. */
  public data class NotFound(val available: List<GraphExtensionType>) : GraphExtensionLookup
}

/**
 * Describes the `Dependencies` interface for one graph extension. The extension's parents implement
 * the interface, and the standalone graph takes it as an `@Includes` parameter.
 *
 * [accessors] are sorted by encoded key.
 */
@ExperimentalMetroGraphApi
public data class GraphDependenciesSpec(
  val extension: GraphExtensionType,
  /** The suggested interface name. `AppGraph.ChildGraph` gets `AppGraphChildGraphDependencies`. */
  val interfaceName: String,
  /**
   * The absolute path of the extension's source file. It's null when the extension comes from
   * another module.
   */
  val sourceFile: String?,
  /** The extension's direct parent graphs. There's more than one when several parents create it. */
  val parents: List<ParentGraphSpec>,
  val accessors: List<DependencyAccessorSpec>,
  /** Things to change by hand that no accessor covers, in display order. */
  val notes: List<String>,
)

/** A direct parent of the target extension. */
@ExperimentalMetroGraphApi
public data class ParentGraphSpec(
  /** The parent's user-declared FQ name, like `com.example.AppGraph`. */
  val graph: String,
  /** The parent's aggregation scopes as dotted FQ names. */
  val aggregationScopes: List<String>,
)

/** One member of the generated interface. */
@ExperimentalMetroGraphApi
public data class DependencyAccessorSpec(
  val key: TypeKeyIdentity,
  /** The compiler's display rendering of [key]. */
  val renderedKey: String,
  /**
   * Constructor parameter names of the key's qualifier, by positional argument. It's null when the
   * key has no qualifier.
   */
  val qualifierParameters: List<String>?,
  val name: String,
  val isProperty: Boolean,
  /**
   * Whether a parent already declares an accessor with this name, form, and key. That declaration
   * needs an `override` modifier once the parent implements the interface.
   */
  val overridesParentAccessor: Boolean,
  /**
   * User-declared FQ names of the ancestors that provide the binding, nearest first. It has one
   * entry except for multibindings with contributions from several ancestors.
   */
  val ownerGraphs: List<String>,
  /** The owner's rendered scope annotation for a scoped binding. */
  val scope: String?,
  /**
   * Whether only descendant extensions need this binding. The standalone graph re-exposes it to
   * them.
   */
  val isForDescendant: Boolean,
  /**
   * Advice for this accessor. For example, an inherited provider can depend on a binding that the
   * extension provides itself, so the parent must provide that binding too.
   */
  val notes: List<String> = emptyList(),
  /** True when the accessor needs a suspend function. */
  val isSuspend: Boolean = false,
  /** Whether the qualifier requires the property's `@get:` use-site target. */
  val qualifierOnGetter: Boolean = false,
)
